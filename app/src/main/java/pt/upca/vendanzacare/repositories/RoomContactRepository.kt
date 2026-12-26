package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import pt.upca.vendanzacare.database.ContactDao
import pt.upca.vendanzacare.database.ContactEntity
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.models.CloudContact
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.GUEST_UID

/** Room-backed [ContactRepository] with optional Firestore sync for signed-in accounts. */
class RoomContactRepository(
    private val dao: ContactDao,
    private val bootstrap: DatabaseBootstrap,
    private val cloud: CloudSyncGateway = NoOpCloudSyncGateway,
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
        if (userId != GUEST_UID && cloud.enabled) {
            runCatching {
                cloud.upsertContact(
                    userId,
                    CloudContact(contact.id, contact.name, contact.number, System.currentTimeMillis()),
                )
            }
        }
    }

    override suspend fun delete(userId: String, id: String) {
        bootstrap.ensureMigrated(userId)
        dao.delete(userId, id)
        if (userId != GUEST_UID && cloud.enabled) {
            runCatching { cloud.deleteContact(userId, id) }
        }
    }

    override suspend fun syncFromCloud(
        userId: String,
        remote: List<CloudContact>,
        allowUploadWhenRemoteEmpty: Boolean,
    ) {
        if (userId == GUEST_UID) return
        bootstrap.ensureMigrated(userId)
        val localById = dao.list(userId).associateBy { it.id }

        if (allowUploadWhenRemoteEmpty && remote.isEmpty() && localById.isNotEmpty()) {
            if (cloud.enabled) {
                val now = System.currentTimeMillis()
                for (entity in localById.values) {
                    runCatching { cloud.upsertContact(userId, CloudContact(entity.id, entity.name, entity.number, now)) }
                }
            }
            return
        }

        var nextPosition = dao.lastPosition(userId)
        val remoteIds = remote.map { it.id }.toSet()
        for (item in remote.sortedBy { it.updatedAt }) {
            val existing = localById[item.id]
            val position = existing?.position ?: (++nextPosition)
            val updated = ContactEntity(
                userId = userId,
                id = item.id,
                name = item.name,
                number = item.phone,
                position = position,
            )
            if (existing != updated) {
                dao.save(updated)
            }
        }
        for (localId in localById.keys) {
            if (localId !in remoteIds) {
                dao.delete(userId, localId)
            }
        }
    }

    private fun toModel(e: ContactEntity) = Contact(id = e.id, name = e.name, number = e.number)
}
