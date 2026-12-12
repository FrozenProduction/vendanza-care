package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import pt.upca.vendanzacare.database.ContactDao
import pt.upca.vendanzacare.database.ContactEntity
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.models.Contact

/** Room-backed [ContactRepository]. New contacts get the next [ContactEntity.position]. */
class RoomContactRepository(
    private val dao: ContactDao,
    private val bootstrap: DatabaseBootstrap,
) : ContactRepository {

    override fun observe(userId: String): Flow<List<Contact>> = flow {
        bootstrap.ensureMigrated(userId)
        emitAll(dao.observe(userId).map { list -> list.map(::toModel) })
    }

    override suspend fun list(userId: String): List<Contact> {
        bootstrap.ensureMigrated(userId)
        return dao.list(userId).map(::toModel)
    }

    override suspend fun save(userId: String, contact: Contact) {
        bootstrap.ensureMigrated(userId)
        val existing = dao.list(userId).firstOrNull { it.id == contact.id }
        dao.save(
            ContactEntity(
                userId = userId,
                id = contact.id,
                name = contact.name,
                number = contact.number,
                // an edit keeps its place; a new contact goes to the end
                position = existing?.position ?: (dao.lastPosition(userId) + 1),
            ),
        )
    }

    override suspend fun delete(userId: String, id: String) {
        bootstrap.ensureMigrated(userId)
        dao.delete(userId, id)
    }

    private fun toModel(e: ContactEntity) = Contact(id = e.id, name = e.name, number = e.number)
}
