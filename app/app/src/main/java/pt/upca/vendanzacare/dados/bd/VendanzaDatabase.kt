package pt.upca.vendanzacare.dados.bd

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The on-device database: three tables, one per kind of clinical row, and no network transport of any kind.
 *
 * Room is the offline cache and the source of truth for the person's own data. Firebase never sees any of it —
 * the only remote document in the product is `users/{uid}`, written by `dados/auth/`.
 *
 * `exportSchema` is false on purpose: the schema lives in the code and there is one installation per phone, so
 * a schema JSON in the repository would be a file nobody reads.
 */
@Database(
    entities = [MedicamentoEntity::class, TomaEntity::class, ContactoEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class VendanzaDatabase : RoomDatabase() {

    abstract fun medicamentos(): MedicamentoDao
    abstract fun tomas(): TomaDao
    abstract fun contactos(): ContactoDao

    companion object {
        const val NOME = "vendanzacare.db"

        /**
         * The single instance for the process. A second `Room.databaseBuilder` call on the same file would
         * open a second connection and break the in-memory invalidation Room uses to refresh `Flow`s.
         */
        @Volatile
        private var instancia: VendanzaDatabase? = null

        fun obter(context: Context): VendanzaDatabase = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(
                context.applicationContext,
                VendanzaDatabase::class.java,
                NOME,
            )
                // The clinical rows are written by the app only; no destructive migration is ever acceptable
                // here, so a version bump needs a real Migration. Version 1 is the first release.
                .build()
                .also { instancia = it }
        }
    }
}
