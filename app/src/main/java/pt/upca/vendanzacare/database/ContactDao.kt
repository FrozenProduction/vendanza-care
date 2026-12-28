package pt.upca.vendanzacare.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Queries for the person's own emergency contacts. */
@Dao
interface ContactDao {

    @Query("SELECT * FROM contactos WHERE userId = :userId ORDER BY ordem, nome COLLATE NOCASE")
    fun observe(userId: String): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contactos WHERE userId = :userId ORDER BY ordem, nome COLLATE NOCASE")
    suspend fun list(userId: String): List<ContactEntity>

    @Query("SELECT COALESCE(MAX(ordem), 0) FROM contactos WHERE userId = :userId")
    suspend fun lastPosition(userId: String): Long

    @Upsert
    suspend fun save(contact: ContactEntity)

    @Query("DELETE FROM contactos WHERE userId = :userId AND id = :id")
    suspend fun delete(userId: String, id: String)

    @Query("DELETE FROM contactos WHERE userId = :userId")
    suspend fun clearAll(userId: String)

}
