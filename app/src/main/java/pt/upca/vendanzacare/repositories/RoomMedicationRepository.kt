package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.database.MedicationDao
import pt.upca.vendanzacare.database.MedicationEntity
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
        val existing = dao.findById(userId, medication.id)
        dao.save(toEntity(userId, medication))
        if (userId != GUEST_UID && cloud.enabled) {
            val photoChanged = existing == null || existing.photo != medication.photo
            val includePhotoField = photoChanged && (medication.photo != null || existing?.photo != null)
            val encodedPhoto = if (photoChanged && !medication.photo.isNullOrBlank()) {
                photos?.forUser(userId)?.encodeThumbnailBase64(medication.photo)
            } else {
                null
            }
            runCatching {
                cloud.upsertMedication(
                    userId = userId,
                    medication = toCloud(medication, encodedPhoto),
                    includePhotoField = includePhotoField,
                )
            }
        }
    }

    override suspend fun delete(userId: String, id: String) {
        ensureMigrated(userId)
        dao.delete(userId, id)
        if (userId != GUEST_UID && cloud.enabled) {
            runCatching { cloud.deleteMedication(userId, id) }
        }
    }

    override suspend fun syncFromCloud(
        userId: String,
        remote: List<CloudMedication>,
        allowUploadWhenRemoteEmpty: Boolean,
    ) {
        if (userId == GUEST_UID) return
        ensureMigrated(userId)
        val localById = dao.list(userId).associateBy { it.id }
        val userPhotos = photos?.forUser(userId)

        if (allowUploadWhenRemoteEmpty && remote.isEmpty() && localById.isNotEmpty()) {
            if (cloud.enabled) {
                for (entity in localById.values) {
                    val med = toModel(entity)
                    val encoded = if (!med.photo.isNullOrBlank()) userPhotos?.encodeThumbnailBase64(med.photo) else null
                    runCatching {
                        cloud.upsertMedication(userId, toCloud(med, encoded), includePhotoField = encoded != null)
                    }
                }
            }
            return
        }

        val remoteIds = remote.map { it.id }.toSet()
        for (item in remote) {
            val existing = localById[item.id]
            val localPhoto = when {
                item.photoBase64.isNullOrBlank() -> null
                existing?.photo != null && userPhotos?.matchesPhotoHash(
                    existing.photo,
                    CloudSyncIds.shortHash(item.photoBase64),
                ) == true -> existing.photo
                else -> userPhotos?.saveRestoredThumbnail(item.id, item.photoBase64) ?: existing?.photo
            }
            val updated = MedicationEntity(
                userId = userId,
                id = item.id,
                name = item.name,
                dose = item.dose,
                times = item.times.distinct().sorted().joinToString(","),
                note = item.note,
                photo = localPhoto,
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
            if (localId !in remoteIds) {
                dao.delete(userId, localId)
            }
        }
    }

    private fun toModel(e: MedicationEntity) = Medication(
        id = e.id,
        name = e.name,
        dose = e.dose,
        times = e.times.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct().sorted(),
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
        times = m.times.distinct().sorted().joinToString(","),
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
        times = m.times.distinct().sorted(),
        note = m.note,
        activeIngredient = m.activeIngredient,
        strength = m.strength,
        form = m.form,
        photoBase64 = photoBase64,
        endDate = m.endDate,
        updatedAt = System.currentTimeMillis(),
    )
}
