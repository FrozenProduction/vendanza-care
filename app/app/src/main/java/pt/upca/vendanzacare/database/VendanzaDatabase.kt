package pt.upca.vendanzacare.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MedicationEntity::class, DoseEntity::class, ContactEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class VendanzaDatabase : RoomDatabase() {

    abstract fun medications(): MedicationDao
    abstract fun doses(): DoseDao
    abstract fun contacts(): ContactDao

    companion object {
        const val NAME = "vendanzacare.db"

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
                .build()
                .also { instance = it }
        }
    }
}
