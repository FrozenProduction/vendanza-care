package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import pt.upca.vendanzacare.models.CloudContact
import pt.upca.vendanzacare.models.Contact

/** The person's own emergency numbers. The national ones are constants in the UI, not rows. */
interface ContactRepository {
    fun observe(userId: String): Flow<List<Contact>>

    suspend fun list(userId: String): List<Contact>

    suspend fun save(userId: String, contact: Contact)

    suspend fun delete(userId: String, id: String)

    /** Removes every local Room contact for [userId] without touching cloud records. */
    suspend fun clearAllLocal(userId: String) = Unit

    /** Reconciles the local Room contacts table with a Firestore snapshot for [userId]. */
    suspend fun syncFromCloud(
        userId: String,
        remote: List<CloudContact>,
        allowUploadWhenRemoteEmpty: Boolean = false,
    ) = Unit
}
