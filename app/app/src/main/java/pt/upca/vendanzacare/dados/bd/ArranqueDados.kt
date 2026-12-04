package pt.upca.vendanzacare.dados.bd

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The one thing that has to happen before any screen reads the database: import the old SharedPreferences JSON.
 *
 * `MigracaoBd.migrar` is idempotent (a boolean in its own preferences file marks completion), so calling this
 * on every screen start costs one small preference read and nothing else. Doing it here rather than in each
 * ViewModel keeps the ordering in one place: no screen can read Room before the import has finished, which is
 * exactly the bug that would silently show an empty medicine list after an update.
 */
@Singleton
class ArranqueDados @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bd: VendanzaDatabase,
) {
    /** Blocks the caller (a coroutine) until the import is done. Safe to call concurrently. */
    suspend fun garantirMigracao(userId: String) {
        MigracaoBd.migrar(context, userId, bd)
    }
}
