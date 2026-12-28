package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import pt.upca.vendanzacare.models.CloudMedication
import pt.upca.vendanzacare.models.Medication

interface MedicationRepository {
    /** Live list for [userId]; emits again after every write. */
    fun observe(userId: String): Flow<List<Medication>>

    suspend fun list(userId: String): List<Medication>

    suspend fun findById(userId: String, id: String): Medication?

    suspend fun save(userId: String, medication: Medication)

    suspend fun delete(userId: String, id: String)

    /** Removes every local Room medication for [userId] without touching cloud records. */
    suspend fun clearAllLocal(userId: String) = Unit

    /** Reconciles the local Room cache with a Firestore snapshot for [userId]. */
    suspend fun syncFromCloud(
        userId: String,
        remote: List<CloudMedication>,
        allowUploadWhenRemoteEmpty: Boolean = false,
    ) = Unit
}
