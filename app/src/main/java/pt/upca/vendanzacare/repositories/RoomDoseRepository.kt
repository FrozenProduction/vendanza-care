package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.database.DoseDao
import pt.upca.vendanzacare.database.DoseEntity
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.models.CloudDose
import pt.upca.vendanzacare.models.GUEST_UID

/** After each [mark] call, delete records older than the 14-day cutoff for that user. */
class RoomDoseRepository(
    private val dao: DoseDao,
    private val bootstrap: DatabaseBootstrap,
    private val cloud: CloudSyncGateway = NoOpCloudSyncGateway,
) : DoseRepository {

    override fun observe(userId: String, day: String): Flow<Set<String>> = flow {
        bootstrap.ensureMigrated(userId)
        emitAll(dao.observe(userId, day).map { it.toSet() })
    }

    override fun observeFrom(userId: String, cutoffDay: String): Flow<Map<String, Set<String>>> = flow {
        bootstrap.ensureMigrated(userId)
        emitAll(
            dao.observeFrom(userId, cutoffDay).map { list ->
                list.groupBy({ it.day }, { it.key }).mapValues { (_, keys) -> keys.toSet() }
            },
        )
    }

    override suspend fun listFrom(userId: String, cutoffDay: String): Map<String, Set<String>> {
        bootstrap.ensureMigrated(userId)
        return dao.listFrom(userId, cutoffDay)
            .groupBy({ it.day }, { it.key })
            .mapValues { (_, keys) -> keys.toSet() }
    }

    override suspend fun takenDoses(userId: String, day: String): Set<String> {
        bootstrap.ensureMigrated(userId)
        return dao.takenDoses(userId, day).toSet()
    }

    override suspend fun mark(userId: String, day: String, keys: Collection<String>, taken: Boolean) {
        bootstrap.ensureMigrated(userId)
        require(day.matches(ISO_DAY)) { "Expected an ISO date" }
        val now = System.currentTimeMillis()
        for (key in keys) {
            val parsed = parseDoseKey(key) ?: continue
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
            if (userId != GUEST_UID && cloud.enabled) {
                runCatching { cloud.upsertDose(userId, CloudDose(day, key, taken, now)) }
            }
        }
        deleteOld(userId, CalendarUtils.day(-RETENTION_DAYS))
    }

    override suspend fun deleteOld(userId: String, cutoff: String) {
        bootstrap.ensureMigrated(userId)
        dao.deleteBefore(userId, cutoff)
    }

    override suspend fun syncFromCloud(
        userId: String,
        cutoffDay: String,
        remote: List<CloudDose>,
        allowUploadWhenRemoteEmpty: Boolean,
    ) {
        if (userId == GUEST_UID) return
        bootstrap.ensureMigrated(userId)
        dao.deleteBefore(userId, cutoffDay)

        if (allowUploadWhenRemoteEmpty && remote.isEmpty()) {
            val local = dao.listFrom(userId, cutoffDay)
            if (local.isNotEmpty() && cloud.enabled) {
                val now = System.currentTimeMillis()
                for (entry in local) {
                    runCatching { cloud.upsertDose(userId, CloudDose(entry.day, entry.key, entry.taken, now)) }
                }
            }
            return
        }

        for (dose in remote) {
            if (!dose.day.matches(ISO_DAY) || dose.day < cutoffDay) continue
            val parsed = parseDoseKey(dose.doseKey) ?: continue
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
    }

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
