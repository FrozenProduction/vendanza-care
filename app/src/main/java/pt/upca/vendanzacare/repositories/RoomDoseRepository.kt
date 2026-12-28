package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.database.DoseDao
import pt.upca.vendanzacare.database.DoseEntity
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.models.CloudDose
import pt.upca.vendanzacare.models.GUEST_UID

/** After each [mark] call, delete records older than the 14-day cutoff for that user. */
class RoomDoseRepository internal constructor(
    private val dao: DoseDao,
    private val ensureMigrated: suspend (String) -> Unit,
    private val cloud: CloudSyncGateway = NoOpCloudSyncGateway,
) : DoseRepository {

    /** Guards local Room reconciliation and pending mark counts; never held across cloud calls. */
    private val localMutex = Mutex()
    private val pendingMarks = mutableMapOf<Triple<String, String, String>, Int>()

    constructor(
        dao: DoseDao,
        bootstrap: DatabaseBootstrap,
        cloud: CloudSyncGateway = NoOpCloudSyncGateway,
    ) : this(dao, bootstrap::ensureMigrated, cloud)

    override fun observe(userId: String, day: String): Flow<Set<String>> = flow {
        ensureMigrated(userId)
        emitAll(dao.observe(userId, day).map { it.toSet() })
    }

    override fun observeFrom(userId: String, cutoffDay: String): Flow<Map<String, Set<String>>> = flow {
        ensureMigrated(userId)
        emitAll(
            dao.observeFrom(userId, cutoffDay).map { list ->
                list.groupBy({ it.day }, { it.key }).mapValues { (_, keys) -> keys.toSet() }
            },
        )
    }

    override suspend fun listFrom(userId: String, cutoffDay: String): Map<String, Set<String>> {
        ensureMigrated(userId)
        return dao.listFrom(userId, cutoffDay)
            .groupBy({ it.day }, { it.key })
            .mapValues { (_, keys) -> keys.toSet() }
    }

    override suspend fun takenDoses(userId: String, day: String): Set<String> {
        ensureMigrated(userId)
        return dao.takenDoses(userId, day).toSet()
    }

    override suspend fun mark(userId: String, day: String, keys: Collection<String>, taken: Boolean) {
        ensureMigrated(userId)
        require(day.matches(ISO_DAY)) { "Expected an ISO date" }
        val now = System.currentTimeMillis()
        val shouldSync = userId != GUEST_UID && cloud.enabled
        val validEntries = keys.mapNotNull { key -> parseDoseKey(key)?.let { key to it } }
        if (validEntries.isEmpty()) {
            deleteOld(userId, CalendarUtils.day(-RETENTION_DAYS))
            return
        }

        localMutex.withLock {
            for ((key, parsed) in validEntries) {
                if (shouldSync) markPendingLocked(userId, day, key)
                if (taken) {
                    dao.mark(
                        DoseEntity(
                            userId = userId,
                            day = day,
                            key = key,
                            medicationId = parsed.first,
                            time = parsed.second,
                        ),
                    )
                } else {
                    dao.unmark(userId, day, listOf(key))
                }
            }
        }

        if (shouldSync) {
            try {
                for ((key, _) in validEntries) {
                    try {
                        cloud.upsertDose(userId, CloudDose(day, key, taken, now))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Throwable) {
                        // Keep local Room dose when offline or cloud write fails.
                    }
                }
            } finally {
                withContext(NonCancellable) {
                    localMutex.withLock {
                        for ((key, _) in validEntries) clearPendingLocked(userId, day, key)
                    }
                }
            }
        }
        deleteOld(userId, CalendarUtils.day(-RETENTION_DAYS))
    }

    override suspend fun deleteOld(userId: String, cutoff: String) {
        ensureMigrated(userId)
        localMutex.withLock { dao.deleteBefore(userId, cutoff) }
    }

    override suspend fun clearAllLocal(userId: String) {
        ensureMigrated(userId)
        localMutex.withLock { dao.clearAll(userId) }
    }

    override suspend fun syncFromCloud(
        userId: String,
        cutoffDay: String,
        remote: List<CloudDose>,
        allowUploadWhenRemoteEmpty: Boolean,
    ) {
        if (userId == GUEST_UID) return
        ensureMigrated(userId)

        val initialUploads = localMutex.withLock {
            dao.deleteBefore(userId, cutoffDay)
            if (allowUploadWhenRemoteEmpty && remote.isEmpty()) {
                val local = dao.listFrom(userId, cutoffDay)
                    .filterNot { isPendingLocked(userId, it.day, it.key) }
                if (local.isNotEmpty()) return@withLock local
                return@withLock emptyList<DoseEntity>()
            }

            val remoteTaken = mutableSetOf<Pair<String, String>>()
            for (dose in remote) {
                if (!dose.day.matches(ISO_DAY) || dose.day < cutoffDay) continue
                val parsed = parseDoseKey(dose.doseKey) ?: continue
                if (dose.taken) remoteTaken += dose.day to dose.doseKey
                if (isPendingLocked(userId, dose.day, dose.doseKey)) continue
                if (dose.taken) {
                    dao.mark(
                        DoseEntity(
                            userId = userId,
                            day = dose.day,
                            key = dose.doseKey,
                            medicationId = parsed.first,
                            time = parsed.second,
                            taken = true,
                        ),
                    )
                } else {
                    dao.unmark(userId, dose.day, listOf(dose.doseKey))
                }
            }

            // Reconcile remote deletions so wiped/unmarked cloud doses are removed locally too.
            val staleByDay = dao.listFrom(userId, cutoffDay)
                .filter { (it.day to it.key) !in remoteTaken && !isPendingLocked(userId, it.day, it.key) }
                .groupBy({ it.day }, { it.key })
            for ((staleDay, staleKeys) in staleByDay) {
                dao.unmark(userId, staleDay, staleKeys)
            }
            null
        }

        if (initialUploads != null && initialUploads.isNotEmpty() && cloud.enabled) {
            val now = System.currentTimeMillis()
            for (entry in initialUploads) {
                runCatching { cloud.upsertDose(userId, CloudDose(entry.day, entry.key, entry.taken, now)) }
            }
        }
    }

    private fun markPendingLocked(userId: String, day: String, doseKey: String) {
        val key = Triple(userId, day, doseKey)
        pendingMarks[key] = (pendingMarks[key] ?: 0) + 1
    }

    private fun clearPendingLocked(userId: String, day: String, doseKey: String) {
        val key = Triple(userId, day, doseKey)
        val remaining = (pendingMarks[key] ?: 0) - 1
        if (remaining > 0) pendingMarks[key] = remaining else pendingMarks.remove(key)
    }

    private fun isPendingLocked(userId: String, day: String, doseKey: String): Boolean =
        (pendingMarks[Triple(userId, day, doseKey)] ?: 0) > 0

    private fun parseDoseKey(key: String): Pair<String, Int>? {
        val separator = key.lastIndexOf('@')
        if (separator <= 0) return null
        val time = key.substring(separator + 1).toIntOrNull() ?: return null
        return key.substring(0, separator) to time
    }

    companion object {
        const val RETENTION_DAYS = 14
        private val ISO_DAY = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
    }
}
