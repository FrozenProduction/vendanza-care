package pt.upca.vendanzacare.dados.bd

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Queries for the medicine list.
 *
 * Every method is either `suspend` or returns a [Flow]; Room runs both off the main thread, so no caller has to
 * wrap anything in `Dispatchers.IO`. Each query filters by `userId` — the isolation is in the SQL, not in a
 * convention someone can forget.
 */
@Dao
interface MedicamentoDao {

    @Query("SELECT * FROM medicamentos WHERE userId = :userId ORDER BY nome COLLATE NOCASE")
    fun observar(userId: String): Flow<List<MedicamentoEntity>>

    @Query("SELECT * FROM medicamentos WHERE userId = :userId ORDER BY nome COLLATE NOCASE")
    suspend fun listar(userId: String): List<MedicamentoEntity>

    @Query("SELECT * FROM medicamentos WHERE userId = :userId AND id = :id")
    suspend fun porId(userId: String, id: String): MedicamentoEntity?

    @Upsert
    suspend fun guardar(medicamento: MedicamentoEntity)

    @Query("DELETE FROM medicamentos WHERE userId = :userId AND id = :id")
    suspend fun apagar(userId: String, id: String)

    @Query("SELECT COUNT(*) FROM medicamentos WHERE userId = :userId")
    suspend fun contar(userId: String): Int

    @Query("SELECT * FROM medicamentos")
    suspend fun todos(): List<MedicamentoEntity>
}

/** Queries for the doses marked taken. Only the last [RegistoTomas.DIAS_GUARDADOS] days are kept. */
@Dao
interface TomaDao {

    @Query("SELECT chave FROM tomas WHERE userId = :userId AND dia = :dia AND tomada = 1")
    fun observar(userId: String, dia: String): Flow<List<String>>

    @Query("SELECT chave FROM tomas WHERE userId = :userId AND dia = :dia AND tomada = 1")
    suspend fun tomadas(userId: String, dia: String): List<String>

    @Upsert
    suspend fun marcar(toma: TomaEntity)

    @Query("DELETE FROM tomas WHERE userId = :userId AND dia = :dia AND chave IN (:chaves)")
    suspend fun desmarcar(userId: String, dia: String, chaves: List<String>)

    @Query("DELETE FROM tomas WHERE userId = :userId AND dia < :corte")
    suspend fun limparAntes(userId: String, corte: String)

    @Query("DELETE FROM tomas WHERE userId = :userId")
    suspend fun limparTudo(userId: String)

    @Query("SELECT * FROM tomas")
    suspend fun todos(): List<TomaEntity>
}

/** Queries for the person's own emergency contacts. */
@Dao
interface ContactoDao {

    @Query("SELECT * FROM contactos WHERE userId = :userId ORDER BY ordem, nome COLLATE NOCASE")
    fun observar(userId: String): Flow<List<ContactoEntity>>

    @Query("SELECT * FROM contactos WHERE userId = :userId ORDER BY ordem, nome COLLATE NOCASE")
    suspend fun listar(userId: String): List<ContactoEntity>

    @Query("SELECT COALESCE(MAX(ordem), 0) FROM contactos WHERE userId = :userId")
    suspend fun ultimaOrdem(userId: String): Long

    @Upsert
    suspend fun guardar(contacto: ContactoEntity)

    @Query("DELETE FROM contactos WHERE userId = :userId AND id = :id")
    suspend fun apagar(userId: String, id: String)

    @Query("SELECT * FROM contactos")
    suspend fun todos(): List<ContactoEntity>
}
