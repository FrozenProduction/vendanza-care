package pt.upca.vendanzacare.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {

    @Query("SELECT * FROM medicamentos WHERE userId = :userId ORDER BY nome COLLATE NOCASE")
    fun observe(userId: String): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medicamentos WHERE userId = :userId ORDER BY nome COLLATE NOCASE")
    suspend fun list(userId: String): List<MedicationEntity>

    @Query("SELECT * FROM medicamentos WHERE userId = :userId AND id = :id")
    suspend fun findById(userId: String, id: String): MedicationEntity?

    @Upsert
    suspend fun save(medication: MedicationEntity)

    @Query("DELETE FROM medicamentos WHERE userId = :userId AND id = :id")
    suspend fun delete(userId: String, id: String)

    @Query("DELETE FROM medicamentos WHERE userId = :userId")
    suspend fun clearAll(userId: String)

    @Query("SELECT COUNT(*) FROM medicamentos WHERE userId = :userId")
    suspend fun count(userId: String): Int

}
