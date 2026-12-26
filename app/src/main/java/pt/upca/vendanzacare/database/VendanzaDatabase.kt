package pt.upca.vendanzacare.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MedicationEntity::class, DoseEntity::class, ContactEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class VendanzaDatabase : RoomDatabase() {

    abstract fun medications(): MedicationDao
    abstract fun doses(): DoseDao
    abstract fun contacts(): ContactDao

    companion object {
        const val NAME = "vendanzacare.db"

        /** Adds the optional treatment end date column without losing any existing medication records. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicamentos ADD COLUMN fimTratamento TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Share one Room instance so all observers receive invalidations for the same database. */
        @Volatile
        private var instance: VendanzaDatabase? = null

        fun getInstance(context: Context): VendanzaDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                VendanzaDatabase::class.java,
                NAME,
            )
                // Future schema versions must migrate existing records without discarding them.
                .addMigrations(MIGRATION_1_2)
                .build()
                .also { instance = it }
        }
    }
}
