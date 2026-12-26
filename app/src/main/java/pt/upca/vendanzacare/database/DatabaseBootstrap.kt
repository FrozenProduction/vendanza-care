package pt.upca.vendanzacare.database

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class DatabaseBootstrap @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: VendanzaDatabase,
) {
    private val mutex = Mutex()
    private val migrated = mutableSetOf<String>()

    /** Publishes a UID as ready only after its legacy import succeeds. */
    suspend fun ensureMigrated(userId: String) {
        mutex.withLock {
            if (userId in migrated) return
            LegacyPrefsMigration.migrate(context, userId, database)
            migrated += userId
        }
    }
}
