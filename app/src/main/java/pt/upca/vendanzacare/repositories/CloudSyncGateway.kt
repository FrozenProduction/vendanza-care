package pt.upca.vendanzacare.repositories

import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import pt.upca.vendanzacare.models.CloudContact
import pt.upca.vendanzacare.models.CloudDose
import pt.upca.vendanzacare.models.CloudMedication
import pt.upca.vendanzacare.models.CloudPreferences

/** Thrown when a server-verified cloud operation cannot reach Firestore (e.g. offline). */
class CloudUnavailableException(cause: Throwable? = null) : IOException("Cloud service unavailable", cause)

/** Cloud persistence contract for signed-in users. Guest sessions never call this gateway. */
interface CloudSyncGateway {
    val enabled: Boolean

    fun observePreferences(userId: String): Flow<CloudPreferences>
    suspend fun updatePreferences(userId: String, fields: Map<String, Any>)

    fun observeMedications(userId: String): Flow<List<CloudMedication>>
    suspend fun upsertMedication(userId: String, medication: CloudMedication, includePhotoField: Boolean)
    suspend fun deleteMedication(userId: String, medicationId: String)

    fun observeDoses(userId: String, cutoffDay: String): Flow<List<CloudDose>>
    suspend fun upsertDose(userId: String, dose: CloudDose)
    suspend fun deleteDose(userId: String, day: String, doseKey: String)

    fun observeContacts(userId: String): Flow<List<CloudContact>>
    suspend fun upsertContact(userId: String, contact: CloudContact)
    suspend fun deleteContact(userId: String, contactId: String)

    /** Deletes all synced user collections on the server, and optionally the `users/{uid}` profile doc. */
    suspend fun deleteAllUserData(userId: String, includeProfile: Boolean) = Unit
}

/** Offline fallback when Firebase is unavailable (e.g. missing `google-services.json` or JVM tests). */
object NoOpCloudSyncGateway : CloudSyncGateway {
    override val enabled: Boolean = false
    override fun observePreferences(userId: String): Flow<CloudPreferences> = emptyFlow()
    override suspend fun updatePreferences(userId: String, fields: Map<String, Any>) = Unit
    override fun observeMedications(userId: String): Flow<List<CloudMedication>> = emptyFlow()
    override suspend fun upsertMedication(userId: String, medication: CloudMedication, includePhotoField: Boolean) = Unit
    override suspend fun deleteMedication(userId: String, medicationId: String) = Unit
    override fun observeDoses(userId: String, cutoffDay: String): Flow<List<CloudDose>> = emptyFlow()
    override suspend fun upsertDose(userId: String, dose: CloudDose) = Unit
    override suspend fun deleteDose(userId: String, day: String, doseKey: String) = Unit
    override fun observeContacts(userId: String): Flow<List<CloudContact>> = emptyFlow()
    override suspend fun upsertContact(userId: String, contact: CloudContact) = Unit
    override suspend fun deleteContact(userId: String, contactId: String) = Unit
}
