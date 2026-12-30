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
import pt.upca.vendanzacare.database.MedicationDao
import pt.upca.vendanzacare.database.MedicationEntity
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.CloudMedication
import pt.upca.vendanzacare.models.CloudSyncIds
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.Medication

class RoomMedicationRepository internal constructor(
    private val dao: MedicationDao,
    private val ensureMigrated: suspend (String) -> Unit,
    private val cloud: CloudSyncGateway = NoOpCloudSyncGateway,
    private val photos: PhotoRepository.Factory? = null,
) : MedicationRepository {

    /** Guards local Room reconciliation and pending save counts; never held across cloud calls. */
    private val localMutex = Mutex()
    private val pendingSaves = mutableMapOf<Pair<String, String>, Int>()

    constructor(
        dao: MedicationDao,
        bootstrap: DatabaseBootstrap,
        cloud: CloudSyncGateway = NoOpCloudSyncGateway,
        photos: PhotoRepository.Factory? = null,
    ) : this(dao, bootstrap::ensureMigrated, cloud, photos)

    override fun observe(userId: String): Flow<List<Medication>> = flow {
        ensureMigrated(userId)
        emitAll(dao.observe(userId).map { list -> list.map(::toModel) })
    }

    override suspend fun list(userId: String): List<Medication> {
        ensureMigrated(userId)
        return dao.list(userId).map(::toModel)
    }

    override suspend fun findById(userId: String, id: String): Medication? {
        ensureMigrated(userId)
        return dao.findById(userId, id)?.let(::toModel)
    }

    override suspend fun save(userId: String, medication: Medication) {
        ensureMigrated(userId)
        val existing = localMutex.withLock { dao.findById(userId, medication.id) }
        val shouldSync = userId != GUEST_UID && cloud.enabled
        val photoChanged = existing == null || existing.photo != medication.photo
        val includePhotoField = photoChanged && (medication.photo != null || existing?.photo != null)
        // Encode the thumbnail before saving to Room so a snapshot cannot race ahead of cloud upload.
        val encodedPhoto = if (shouldSync && photoChanged && !medication.photo.isNullOrBlank()) {
            photos?.forUser(userId)?.encodeThumbnailBase64(medication.photo)
        } else {
            null
        }

        if (!shouldSync) {
            localMutex.withLock { dao.save(toEntity(userId, medication)) }
            return
        }

        localMutex.withLock {
            markPendingLocked(userId, medication.id)
            dao.save(toEntity(userId, medication))
        }
        try {
            cloud.upsertMedication(
                userId = userId,
                medication = toCloud(medication, encodedPhoto),
                includePhotoField = includePhotoField,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // Keep the local Room save when offline or cloud write fails.
        } finally {
            withContext(NonCancellable) {
                localMutex.withLock { clearPendingLocked(userId, medication.id) }
            }
        }
    }

    override suspend fun delete(userId: String, id: String) {
        ensureMigrated(userId)
        localMutex.withLock { dao.delete(userId, id) }
        if (userId != GUEST_UID && cloud.enabled) {
            runCatching { cloud.deleteMedication(userId, id) }
        }
    }

    override suspend fun clearAllLocal(userId: String) {
        ensureMigrated(userId)
        localMutex.withLock { dao.clearAll(userId) }
    }

    override suspend fun syncFromCloud(
        userId: String,
        remote: List<CloudMedication>,
        allowUploadWhenRemoteEmpty: Boolean,
    ) {
        if (userId == GUEST_UID) return
        ensureMigrated(userId)
        val userPhotos = photos?.forUser(userId)

        val (existingById, pendingIds, initialUploads) = localMutex.withLock {
            val localById = dao.list(userId).associateBy { it.id }
            val inFlight = pendingIdsLocked(userId)
            val uploads = if (allowUploadWhenRemoteEmpty && remote.isEmpty() && localById.isNotEmpty()) {
                localById.values.filterNot { it.id in inFlight }.map(::toModel)
            } else {
                null
            }
            Triple(localById, inFlight, uploads)
        }

        if (initialUploads != null) {
            if (cloud.enabled) {
                for (med in initialUploads) {
                    val encoded = if (!med.photo.isNullOrBlank()) userPhotos?.encodeThumbnailBase64(med.photo) else null
                    runCatching {
                        cloud.upsertMedication(userId, toCloud(med, encoded), includePhotoField = encoded != null)
                    }
                }
            }
            return
        }

        val resolvedPhotos = mutableMapOf<String, String?>()
        for (item in remote) {
            if (item.id in pendingIds) continue
            val existing = existingById[item.id]
            resolvedPhotos[item.id] = when {
                item.photoBase64.isNullOrBlank() -> null
                existing?.photo != null && userPhotos?.matchesPhotoHash(
                    existing.photo,
                    CloudSyncIds.shortHash(item.photoBase64),
                ) == true -> existing.photo
                else -> userPhotos?.saveRestoredThumbnail(item.id, item.photoBase64) ?: existing?.photo
            }
        }

        localMutex.withLock {
            val localById = dao.list(userId).associateBy { it.id }
            val remoteIds = remote.map { it.id }.toSet()
            // A save may finish while another medication's thumbnail is being restored.
            fun locallyChanged(id: String) = id in pendingIds || isPendingLocked(userId, id) ||
                localById[id] != existingById[id]
            for (item in remote) {
                if (locallyChanged(item.id)) continue
                val existing = localById[item.id]
                val updated = MedicationEntity(
                    userId = userId,
                    id = item.id,
                    name = item.name,
                    dose = item.dose,
                    times = MedicationRules.validMinutes(item.times).joinToString(","),
                    note = item.note,
                    photo = resolvedPhotos[item.id],
                    activeIngredient = item.activeIngredient,
                    strength = item.strength,
                    form = item.form,
                    endDate = item.endDate,
                )
                if (existing != updated) {
                    dao.save(updated)
                }
            }
            for (localId in localById.keys) {
                if (localId !in remoteIds && !locallyChanged(localId)) {
                    dao.delete(userId, localId)
                }
            }
        }
    }

    private fun markPendingLocked(userId: String, id: String) {
        val key = userId to id
        pendingSaves[key] = (pendingSaves[key] ?: 0) + 1
    }

    private fun clearPendingLocked(userId: String, id: String) {
        val key = userId to id
        val remaining = (pendingSaves[key] ?: 0) - 1
        if (remaining > 0) pendingSaves[key] = remaining else pendingSaves.remove(key)
    }

    private fun isPendingLocked(userId: String, id: String): Boolean =
        (pendingSaves[userId to id] ?: 0) > 0

    private fun pendingIdsLocked(userId: String): Set<String> =
        pendingSaves.entries
            .asSequence()
            .filter { (key, count) -> key.first == userId && count > 0 }
            .map { it.key.second }
            .toSet()

    private fun toModel(e: MedicationEntity) = Medication(
        id = e.id,
        name = e.name,
        dose = e.dose,
        times = MedicationRules.validMinutes(e.times.split(',').mapNotNull { it.trim().toIntOrNull() }),
        note = e.note,
        photo = e.photo,
        activeIngredient = e.activeIngredient,
        strength = e.strength,
        form = e.form,
        endDate = e.endDate,
    )

    private fun toEntity(userId: String, m: Medication) = MedicationEntity(
        userId = userId,
        id = m.id,
        name = m.name,
        dose = m.dose,
        times = MedicationRules.validMinutes(m.times).joinToString(","),
        note = m.note,
        photo = m.photo,
        activeIngredient = m.activeIngredient,
        strength = m.strength,
        form = m.form,
        endDate = m.endDate,
    )

    private fun toCloud(m: Medication, photoBase64: String?) = CloudMedication(
        id = m.id,
        name = m.name,
        dose = m.dose,
        times = MedicationRules.validMinutes(m.times),
        note = m.note,
        activeIngredient = m.activeIngredient,
        strength = m.strength,
        form = m.form,
        photoBase64 = photoBase64,
        endDate = m.endDate,
        updatedAt = System.currentTimeMillis(),
    )
}
