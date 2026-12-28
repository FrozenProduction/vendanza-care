package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import pt.upca.vendanzacare.models.CloudDose

/** Tracks doses marked as taken for each user and day. */
interface DoseRepository {
    /** Emits the keys for [day] whenever the app or a notification action changes a dose record. */
    fun observe(userId: String, day: String): Flow<Set<String>>

    /** Emits a map of ISO day -> taken dose keys for all days on or after [cutoffDay]. */
    fun observeFrom(userId: String, cutoffDay: String): Flow<Map<String, Set<String>>> = flowOf(emptyMap())

    /** Returns a one-shot map of ISO day -> taken dose keys for all days on or after [cutoffDay]. */
    suspend fun listFrom(userId: String, cutoffDay: String): Map<String, Set<String>> = emptyMap()

    suspend fun takenDoses(userId: String, day: String): Set<String>

    suspend fun mark(userId: String, day: String, keys: Collection<String>, taken: Boolean)

    suspend fun deleteOld(userId: String, cutoff: String)

    /** Removes every local Room dose record for [userId] without touching cloud records. */
    suspend fun clearAllLocal(userId: String) = Unit

    /** Reconciles the local Room dose log with a Firestore snapshot within the rolling window. */
    suspend fun syncFromCloud(
        userId: String,
        cutoffDay: String,
        remote: List<CloudDose>,
        allowUploadWhenRemoteEmpty: Boolean = false,
    ) = Unit
}
