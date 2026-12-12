package pt.upca.vendanzacare.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DoseDao {

    @Query("SELECT chave FROM tomas WHERE userId = :userId AND dia = :day AND tomada = 1")
    fun observe(userId: String, day: String): Flow<List<String>>

    @Query("SELECT chave FROM tomas WHERE userId = :userId AND dia = :day AND tomada = 1")
    suspend fun takenDoses(userId: String, day: String): List<String>

    @Upsert
    suspend fun mark(scheduledDose: DoseEntity)

    @Query("DELETE FROM tomas WHERE userId = :userId AND dia = :day AND chave IN (:keys)")
    suspend fun unmark(userId: String, day: String, keys: List<String>)

    @Query("DELETE FROM tomas WHERE userId = :userId AND dia < :cutoff")
    suspend fun deleteBefore(userId: String, cutoff: String)

    @Query("DELETE FROM tomas WHERE userId = :userId")
    suspend fun clearAll(userId: String)

}
