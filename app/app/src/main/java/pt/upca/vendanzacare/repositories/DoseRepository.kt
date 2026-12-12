package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow

/** Tracks doses marked as taken for each user and day. */
interface DoseRepository {
    /** Emits the keys for [day] whenever the app or a notification action changes a dose record. */
    fun observe(userId: String, day: String): Flow<Set<String>>

    suspend fun takenDoses(userId: String, day: String): Set<String>

    suspend fun mark(userId: String, day: String, keys: Collection<String>, taken: Boolean)

    suspend fun deleteOld(userId: String, cutoff: String)
}
