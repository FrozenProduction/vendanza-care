package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.database.ContactDao
import pt.upca.vendanzacare.database.ContactEntity
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.models.CloudContact
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.GUEST_UID

/** Room-backed [ContactRepository] with optional Firestore sync for signed-in accounts. */
class RoomContactRepository internal constructor(
    private val dao: ContactDao,
    private val ensureMigrated: suspend (String) -> Unit,
    private val cloud: CloudSyncGateway = NoOpCloudSyncGateway,
) : ContactRepository {

    /** Guards local Room reconciliation and pending save counts; never held across cloud calls. */
    private val localMutex = Mutex()
    private val pendingSaves = mutableMapOf<Pair<String, String>, Int>()

    constructor(
        dao: ContactDao,
        bootstrap: DatabaseBootstrap,
        cloud: CloudSyncGateway = NoOpCloudSyncGateway,
    ) : this(dao, bootstrap::ensureMigrated, cloud)

    override fun observe(userId: String): Flow<List<Contact>> = flow {
        ensureMigrated(userId)
        emitAll(dao.observe(userId).map { list -> list.map(::toModel) })
    }

    override suspend fun list(userId: String): List<Contact> {
        ensureMigrated(userId)
        return dao.list(userId).map(::toModel)
    }

    override suspend fun save(userId: String, contact: Contact) {
        ensureMigrated(userId)
        val shouldSync = userId != GUEST_UID && cloud.enabled
        localMutex.withLock {
            if (shouldSync) markPendingLocked(userId, contact.id)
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
        if (!shouldSync) return
        try {
            cloud.upsertContact(
                userId,
                CloudContact(contact.id, contact.name, contact.number, System.currentTimeMillis()),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // Keep the local Room save when offline or cloud write fails.
        } finally {
            withContext(NonCancellable) {
                localMutex.withLock { clearPendingLocked(userId, contact.id) }
            }
        }
    }

    override suspend fun delete(userId: String, id: String) {
        ensureMigrated(userId)
        localMutex.withLock { dao.delete(userId, id) }
        if (userId != GUEST_UID && cloud.enabled) {
            runCatching { cloud.deleteContact(userId, id) }
        }
    }

    override suspend fun clearAllLocal(userId: String) {
        ensureMigrated(userId)
        localMutex.withLock { dao.clearAll(userId) }
    }

    override suspend fun syncFromCloud(
        userId: String,
        remote: List<CloudContact>,
        allowUploadWhenRemoteEmpty: Boolean,
    ) {
        if (userId == GUEST_UID) return
        ensureMigrated(userId)
        val initialUploads = localMutex.withLock {
            val localById = dao.list(userId).associateBy { it.id }
            if (allowUploadWhenRemoteEmpty && remote.isEmpty() && localById.isNotEmpty()) {
                return@withLock localById.values.filterNot { isPendingLocked(userId, it.id) }
            }

            var nextPosition = dao.lastPosition(userId)
            val remoteIds = remote.map { it.id }.toSet()
            for (item in remote.sortedBy { it.updatedAt }) {
                if (isPendingLocked(userId, item.id)) continue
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
                if (localId !in remoteIds && !isPendingLocked(userId, localId)) {
                    dao.delete(userId, localId)
                }
            }
            null
        }

        if (initialUploads != null && cloud.enabled) {
            val now = System.currentTimeMillis()
            for (entity in initialUploads) {
                runCatching { cloud.upsertContact(userId, CloudContact(entity.id, entity.name, entity.number, now)) }
            }
        }
    }

    private fun markPendingLocked(userId: String, id: String) {
        val key = userId to id
        pendingSaves[key] = (pendingSaves[key] ?: 0) + 1
    }

    private fun clearPendingLocked(userId: String, id: String) {
        val key = userId to id
        val remaining = (pendingSaves[key] ?: 0) - 1
        if (remaining > 0) pendingSaves[key] = remaining else pendingSaves.remove(key)
    }

    private fun isPendingLocked(userId: String, id: String): Boolean =
        (pendingSaves[userId to id] ?: 0) > 0

    private fun toModel(e: ContactEntity) = Contact(id = e.id, name = e.name, number = e.number)
}
