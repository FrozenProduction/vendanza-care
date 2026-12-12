package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.database.DoseDao
import pt.upca.vendanzacare.database.DoseEntity
import pt.upca.vendanzacare.domain.CalendarUtils

/** After each [mark] call, delete records older than the 14-day cutoff for that user. */
class RoomDoseRepository(
    private val dao: DoseDao,
    private val bootstrap: DatabaseBootstrap,
) : DoseRepository {

    override fun observe(userId: String, day: String): Flow<Set<String>> = flow {
        bootstrap.ensureMigrated(userId)
        emitAll(dao.observe(userId, day).map { it.toSet() })
    }

    override suspend fun takenDoses(userId: String, day: String): Set<String> {
        bootstrap.ensureMigrated(userId)
        return dao.takenDoses(userId, day).toSet()
    }

    override suspend fun mark(userId: String, day: String, keys: Collection<String>, taken: Boolean) {
        bootstrap.ensureMigrated(userId)
        require(day.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) { "Expected an ISO date" }
        for (key in keys) {
            val separator = key.lastIndexOf('@')
            if (separator <= 0) continue
            val time = key.substring(separator + 1).toIntOrNull() ?: continue
            if (taken) {
                dao.mark(
                    DoseEntity(
                        userId = userId,
                        day = day,
                        key = key,
                        medicationId = key.substring(0, separator),
                        time = time,
                    ),
                )
            } else {
                dao.unmark(userId, day, listOf(key))
            }
        }
        deleteOld(userId, CalendarUtils.day(-RETENTION_DAYS))
    }

    override suspend fun deleteOld(userId: String, cutoff: String) {
        bootstrap.ensureMigrated(userId)
        dao.deleteBefore(userId, cutoff)
    }

    private companion object {
        const val RETENTION_DAYS = 14
    }
}
