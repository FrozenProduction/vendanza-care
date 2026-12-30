package pt.upca.vendanzacare

import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.database.ContactDao
import pt.upca.vendanzacare.database.ContactEntity
import pt.upca.vendanzacare.database.DoseDao
import pt.upca.vendanzacare.database.DoseEntity
import pt.upca.vendanzacare.database.MedicationDao
import pt.upca.vendanzacare.database.MedicationEntity
import pt.upca.vendanzacare.database.VendanzaDatabase
import pt.upca.vendanzacare.models.CloudContact
import pt.upca.vendanzacare.models.CloudDose
import pt.upca.vendanzacare.models.CloudMedication
import pt.upca.vendanzacare.models.CloudPreferences
import pt.upca.vendanzacare.models.CloudSyncIds
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.repositories.CloudSyncCoordinator
import pt.upca.vendanzacare.repositories.CloudSyncGateway
import pt.upca.vendanzacare.repositories.ContactRepository
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.PhotoRepository
import pt.upca.vendanzacare.repositories.PreferencesRepository
import pt.upca.vendanzacare.repositories.RoomContactRepository
import pt.upca.vendanzacare.repositories.RoomDoseRepository
import pt.upca.vendanzacare.repositories.RoomMedicationRepository
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.domain.MAX_TEXT_SCALE
import pt.upca.vendanzacare.services.reminders.markFromNotification

class CloudSyncTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun notificationDismissesAfterLocalMarkWhileTheCloudWaitIsBounded() = runTest {
        val cloud = SuspendingCloudGateway(CompletableDeferred(Unit), CompletableDeferred(Unit), CompletableDeferred())
        val repo = RoomDoseRepository(InMemoryDoseDao(), {}, cloud)
        val day = "2099-01-01"
        var dismissed = false
        val action = launch {
            markFromNotification(repo, "account", day, "m@480") { dismissed = true }
        }
        runCurrent()
        assertEquals(setOf("m@480"), repo.takenDoses("account", day))
        assertTrue(dismissed)
        assertFalse(action.isCompleted)
        advanceUntilIdle()
        assertTrue(action.isCompleted)
        assertEquals(3_000L, testScheduler.currentTime)
    }

    @Test
    fun failedLocalDoseWriteKeepsTheNotificationVisible() = runTest {
        val repo = RoomDoseRepository(InMemoryDoseDao(), { error("Unavailable") })
        var dismissed = false
        val result = runCatching {
            markFromNotification(repo, "account", "2099-01-01", "m@480") { dismissed = true }
        }
        assertTrue(result.isFailure)
        assertFalse(dismissed)
    }

    @Test
    fun receivedSchedulesDiscardInvalidMinutesBeforeReachingReminders() = runTest {
        val repo = RoomMedicationRepository(InMemoryMedicationDao(), {})
        val med = CloudMedication("m", "Example", times = listOf(1440, 0, 1439, -1, 0))
        repo.syncFromCloud("account", listOf(med))
        assertEquals(listOf(0, 1439), repo.list("account").single().times)
    }

    @Test
    fun cloudAiDefaultsToLocalForGuestsAndCanBeEnabledExplicitly() {
        val prefs = InMemoryPreferencesRepository()
        assertFalse(prefs.cloudAiEnabled(GUEST_UID))
        assertFalse(prefs.hasCustomPreferences(GUEST_UID))
        assertTrue(prefs.cloudAiEnabled("account"))
        prefs.saveCloudAiEnabled(GUEST_UID, true)
        assertTrue(prefs.cloudAiEnabled(GUEST_UID))
        assertTrue(prefs.hasCustomPreferences(GUEST_UID))
    }

    @Test
    fun emptySnapshotsOnlySeedTheCloudOncePerAccountAcrossRestarts() = runTest {
        val cloud = RecordingCloudGateway()
        val prefs = InMemoryPreferencesRepository()
        val dao = InMemoryMedicationDao()
        val contacts = InMemoryContactDao()
        val doses = InMemoryDoseDao()
        val uid = "account"
        val day = "2099-01-01"
        fun coordinator() = CloudSyncCoordinator(
            cloud, RoomMedicationRepository(dao, {}, cloud), RoomDoseRepository(doses, {}, cloud),
            RoomContactRepository(contacts, {}, cloud), prefs,
        )
        dao.save(MedicationEntity(uid, "m", "Medicine", times = "480"))
        contacts.save(ContactEntity(uid, "c", "Contact", "123", 0L))
        doses.mark(DoseEntity(uid, day, "m@480", "m", 480, taken = true))
        coordinator().syncUser(uid)
        assertTrue(prefs.hasSyncedWithCloud(uid))
        assertEquals(1, dao.list(uid).size)
        assertEquals(1, contacts.list(uid).size)
        assertEquals(1, doses.takenDoses(uid, day).size)

        coordinator().syncUser(uid)
        assertEquals(1, cloud.upsertedMeds.size)
        assertTrue(dao.list(uid).isEmpty())
        assertTrue(contacts.list(uid).isEmpty())
        assertTrue(doses.takenDoses(uid, day).isEmpty())
        dao.save(MedicationEntity("other", "m", "Other", times = "480"))
        coordinator().syncUser("other")
        assertEquals(2, cloud.upsertedMeds.size)
        assertTrue(prefs.clearAll(uid))
        assertFalse(prefs.hasSyncedWithCloud(uid))
        assertTrue(prefs.hasSyncedWithCloud("other"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun saveCompletingDuringThumbnailRestoreSurvivesAStaleSnapshot() = runTest {
        val gate = CompletableDeferred<Unit>()
        val cloud = SuspendingCloudGateway(gate, CompletableDeferred(Unit))
        val photos = RecordingPhotoRepository { gate.complete(Unit) }
        val repo = RoomMedicationRepository(InMemoryMedicationDao(), {}, cloud, PhotoRepository.Factory { photos })
        val current = Medication("m", "New", photo = "content://local/new.jpg")
        val save = launch(UnconfinedTestDispatcher(testScheduler)) { repo.save("account", current) }
        assertFalse(save.isCompleted)
        val snapshot = listOf(CloudMedication("m", "Old"), CloudMedication("other", "Other", photoBase64 = "photo"))
        repo.syncFromCloud("account", snapshot)
        assertTrue(save.isCompleted)
        assertEquals(current, repo.findById("account", "m"))
        assertEquals(1, photos.restoreCalls)
    }

    @Test
    fun guestModeNeverCallsCloudGateway() = runTest {
        val dao = InMemoryMedicationDao()
        val cloud = RecordingCloudGateway()
        val photos = RecordingPhotoRepository()
        val repo = RoomMedicationRepository(dao, {}, cloud, PhotoRepository.Factory { photos })
        val prefs = InMemoryPreferencesRepository()
        val coordinator = CloudSyncCoordinator(cloud, repo, NoOpDoseRepo, NoOpContactRepo, prefs)

        repo.save(GUEST_UID, Medication("m1", "Paracetamol", photo = "content://local/foto-1.jpg"))
        repo.delete(GUEST_UID, "m1")
        coordinator.pushPreferences(GUEST_UID, mapOf("language" to "en"))
        coordinator.syncUser(GUEST_UID)

        assertTrue(cloud.upsertedMeds.isEmpty())
        assertTrue(cloud.deletedMeds.isEmpty())
        assertTrue(cloud.prefUpdates.isEmpty())
        assertEquals(0, cloud.observedUsers.size)
        assertEquals(0, photos.encodeCalls)
    }

    @Test
    fun encodesPhotoThumbnailOnlyWhenPhotoChanges() = runTest {
        val dao = InMemoryMedicationDao()
        val cloud = RecordingCloudGateway()
        val photos = RecordingPhotoRepository()
        val repo = RoomMedicationRepository(dao, {}, cloud, PhotoRepository.Factory { photos })
        val uid = "uid-alice"

        // 1. Create medication with a photo -> encodes Base64 once and writes photoBase64.
        val initial = Medication("m1", "Ben-u-ron", times = listOf(480), photo = "content://local/foto-1.jpg")
        repo.save(uid, initial)
        assertEquals(1, photos.encodeCalls)
        assertEquals(1, cloud.upsertedMeds.size)
        assertTrue(cloud.upsertedMeds.last().second) // includePhotoField == true
        assertEquals("BASE64_foto-1", cloud.upsertedMeds.last().first.photoBase64)

        // 2. Edit schedule/note with the same photo URI -> zero Base64 re-encoding, photoBase64 omitted on merge.
        repo.save(uid, initial.copy(times = listOf(480, 1200), note = "After meals"))
        assertEquals(1, photos.encodeCalls)
        assertEquals(2, cloud.upsertedMeds.size)
        assertFalse(cloud.upsertedMeds.last().second) // includePhotoField == false

        // 3. Replace with a new photo -> encodes new Base64 and writes photoBase64.
        repo.save(uid, initial.copy(photo = "content://local/foto-2.jpg"))
        assertEquals(2, photos.encodeCalls)
        assertTrue(cloud.upsertedMeds.last().second)
        assertEquals("BASE64_foto-2", cloud.upsertedMeds.last().first.photoBase64)

        // 4. Remove photo -> zero encoding, writes explicit null photoBase64.
        repo.save(uid, initial.copy(photo = null))
        assertEquals(2, photos.encodeCalls)
        assertTrue(cloud.upsertedMeds.last().second)
        assertNull(cloud.upsertedMeds.last().first.photoBase64)
    }

    @Test
    fun restoresMedicationAndSkipsRedundantThumbnailDecode() = runTest {
        val dao = InMemoryMedicationDao()
        val cloud = RecordingCloudGateway()
        val photos = RecordingPhotoRepository()
        val repo = RoomMedicationRepository(dao, {}, cloud, PhotoRepository.Factory { photos })
        val uid = "uid-bob"
        val remote = listOf(
            CloudMedication(
                id = "m1",
                name = "Omeprazol",
                dose = "1 capsule",
                times = listOf(480),
                photoBase64 = "REMOTE_B64_V1",
                updatedAt = 100L,
            ),
        )

        // Lost-phone restore: decodes thumbnail once.
        repo.syncFromCloud(uid, remote, allowUploadWhenRemoteEmpty = true)
        assertEquals(1, photos.restoreCalls)
        val restored = dao.findById(uid, "m1")!!
        assertEquals("Omeprazol", restored.name)
        assertTrue(restored.photo!!.contains(CloudSyncIds.shortHash("REMOTE_B64_V1")))

        // Second snapshot with updated note but identical photoBase64 -> zero redundant decode!
        repo.syncFromCloud(uid, listOf(remote.single().copy(note = "Before breakfast")), allowUploadWhenRemoteEmpty = false)
        assertEquals(1, photos.restoreCalls)
        assertEquals("Before breakfast", dao.findById(uid, "m1")!!.note)

        // Remote deletion propagates on subsequent snapshot.
        repo.syncFromCloud(uid, emptyList(), allowUploadWhenRemoteEmpty = false)
        assertNull(dao.findById(uid, "m1"))
    }

    @Test
    fun initialEmptyRemoteUploadsExistingLocalMedications() = runTest {
        val dao = InMemoryMedicationDao()
        val cloud = RecordingCloudGateway()
        val photos = RecordingPhotoRepository()
        val repo = RoomMedicationRepository(dao, {}, cloud, PhotoRepository.Factory { photos })
        val uid = "uid-existing"
        dao.save(MedicationEntity(uid, "m-old", "Aspirina", times = "480"))

        repo.syncFromCloud(uid, emptyList(), allowUploadWhenRemoteEmpty = true)

        assertEquals(1, dao.list(uid).size)
        assertEquals("m-old", cloud.upsertedMeds.single().first.id)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun coordinatorRestoresNormalizedPreferencesAndStreamsSubcollections() = runTest {
        val dao = InMemoryMedicationDao()
        val cloud = RecordingCloudGateway(
            remotePrefs = CloudPreferences(
                language = "en",
                textScale = 1.3f, // legacy value should normalize to 1.5f
                selectedQuestions = setOf("dia-1", "alta-2"),
                cloudAiEnabled = false,
            ),
            remoteMeds = listOf(CloudMedication("m1", "Metformina", times = listOf(480, 1200))),
        )
        val photos = RecordingPhotoRepository()
        val repo = RoomMedicationRepository(dao, {}, cloud, PhotoRepository.Factory { photos })
        val prefs = InMemoryPreferencesRepository()
        val coordinator = CloudSyncCoordinator(cloud, repo, NoOpDoseRepo, NoOpContactRepo, prefs)

        val syncedUids = mutableListOf<String>()
        val collectJob = launch { coordinator.preferencesSynced.collect { syncedUids += it } }
        coordinator.syncUser("uid-carol")
        advanceUntilIdle()
        collectJob.cancel()

        assertEquals("en", prefs.language("uid-carol"))
        assertEquals(LARGE_TEXT_SCALE, prefs.textScale("uid-carol"), 0.001f)
        assertEquals(setOf("dia-1", "alta-2"), prefs.selectedQuestions("uid-carol"))
        assertFalse(prefs.cloudAiEnabled("uid-carol"))
        assertEquals(listOf("uid-carol"), syncedUids)
        assertEquals("Metformina", dao.findById("uid-carol", "m1")?.name)
    }

    @Test
    fun cloudSyncIdsAreDeterministicAndSafe() {
        assertEquals("2026-12-23_med1@480", CloudSyncIds.doseDocId("2026-12-23", "med1@480"))
        assertEquals("med_1_a", CloudSyncIds.sanitizeId("med/1:a"))
        val h1 = CloudSyncIds.shortHash("abc")
        val h2 = CloudSyncIds.shortHash("abc")
        val h3 = CloudSyncIds.shortHash("abcd")
        assertEquals(8, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }

    @Test
    fun firestoreRulesKeepOriginalFourRequiredFieldsAndAllowOptionalPrefsAndSubcollections() {
        val candidates = listOf(File("../docs/firestore.rules"), File("docs/firestore.rules"))
        val rules = candidates.first { it.exists() }.readText()

        // Backward-compatible users/{uid}: hasAll strictly on the 4 original profile fields.
        assertTrue(rules.contains("let requiredKeys = ['nomeUtilizador', 'dataNascimento', 'email', 'createdAt'];"))
        assertTrue(rules.contains("d.keys().hasAll(requiredKeys)"))
        assertTrue(rules.contains("d.keys().hasOnly(allowedKeys)"))
        // 4 optional preference fields.
        for (pref in listOf("'language'", "'textScale'", "'selectedQuestions'", "'cloudAiEnabled'")) {
            assertTrue("Missing optional preference key $pref in firestore.rules", rules.contains(pref))
        }
        // Owner-only subcollections + Base64 size cap + optional backward-compatible endDate.
        assertTrue(rules.contains("match /medications/{medId}"))
        assertTrue(rules.contains("match /doses/{doseDocId}"))
        assertTrue(rules.contains("match /contacts/{contactId}"))
        assertTrue(rules.contains("d.photoBase64.size() <= 150000"))
        assertTrue(rules.contains("'endDate'"))
        assertTrue(rules.contains("!('endDate' in d)"))
        // requiredKeys on medications must NOT require endDate so existing documents stay valid.
        assertTrue(rules.contains("let requiredKeys = ['id', 'name', 'dose', 'times', 'note', 'activeIngredient', 'strength', 'form', 'updatedAt'];"))
        assertEquals(1, VendanzaDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, VendanzaDatabase.MIGRATION_1_2.endVersion)
    }

    @Test
    fun syncsMedicationEndDateBidirectionally() = runTest {
        val dao = InMemoryMedicationDao()
        val cloud = RecordingCloudGateway()
        val repo = RoomMedicationRepository(dao, {}, cloud, null)
        val uid = "uid-enddate"

        val antibiotic = Medication("abx1", "Amoxicilina", times = listOf(480, 1200), endDate = "2026-12-31")
        repo.save(uid, antibiotic)
        assertEquals("2026-12-31", dao.findById(uid, "abx1")?.endDate)
        assertEquals("2026-12-31", cloud.upsertedMeds.single().first.endDate)

        // Remote update with cleared endDate syncs back to Room cleanly.
        repo.syncFromCloud(
            uid,
            listOf(CloudMedication(id = "abx1", name = "Amoxicilina", times = listOf(480, 1200), endDate = "")),
            allowUploadWhenRemoteEmpty = false,
        )
        assertEquals("", repo.findById(uid, "abx1")?.endDate)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun inFlightMedicationAndContactSavesSurviveConcurrentSnapshotsWithoutBlockingRoom() = runTest {
        val medDao = InMemoryMedicationDao()
        val contactDao = InMemoryContactDao()
        val photos = RecordingPhotoRepository()
        val medGate = CompletableDeferred<Unit>()
        val contactGate = CompletableDeferred<Unit>()
        val cloud = SuspendingCloudGateway(medGate, contactGate)
        val medRepo = RoomMedicationRepository(medDao, {}, cloud, PhotoRepository.Factory { photos })
        val contactRepo = RoomContactRepository(contactDao, {}, cloud)
        val uid = "uid-concurrent"

        // Start a medication save whose cloud write stays suspended (simulating slow network / offline).
        val pendingMed = Medication("m2", "Sertralina", times = listOf(480), photo = "content://local/foto-2.jpg")
        val medSaveJob = launch { medRepo.save(uid, pendingMed) }
        runCurrent()

        // Local Room already contains m2 and photoBase64 was encoded before the cloud write.
        assertEquals("Sertralina", medDao.findById(uid, "m2")?.name)
        assertEquals(1, photos.encodeCalls)

        // A concurrent snapshot lacking m2 must NOT delete m2 or deadlock Room.
        medRepo.syncFromCloud(
            uid,
            listOf(CloudMedication(id = "m1", name = "Eliquis", times = listOf(480))),
            allowUploadWhenRemoteEmpty = false,
        )
        assertEquals("Sertralina", medDao.findById(uid, "m2")?.name)
        assertEquals("content://local/foto-2.jpg", medDao.findById(uid, "m2")?.photo)
        assertEquals("Eliquis", medDao.findById(uid, "m1")?.name)

        // Same check for contacts: an in-flight contact save survives a snapshot lacking it.
        val contactSaveJob = launch { contactRepo.save(uid, Contact("c2", "Farmácia", "253000111")) }
        runCurrent()
        assertEquals(1, contactDao.list(uid).size)
        contactRepo.syncFromCloud(uid, emptyList(), allowUploadWhenRemoteEmpty = false)
        assertEquals("Farmácia", contactDao.list(uid).single().name)

        // Complete both cloud writes; subsequent remote deletion now works normally.
        medGate.complete(Unit)
        contactGate.complete(Unit)
        medSaveJob.join()
        contactSaveJob.join()

        medRepo.syncFromCloud(uid, emptyList(), allowUploadWhenRemoteEmpty = false)
        contactRepo.syncFromCloud(uid, emptyList(), allowUploadWhenRemoteEmpty = false)
        assertTrue(medDao.list(uid).isEmpty())
        assertTrue(contactDao.list(uid).isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun roomDoseRepositoryProtectsInFlightMarksAndReconcilesRemoteDeletions() = runTest {
        val doseDao = InMemoryDoseDao()
        val doseGate = CompletableDeferred<Unit>()
        val cloud = SuspendingCloudGateway(
            medGate = CompletableDeferred(Unit),
            contactGate = CompletableDeferred(Unit),
            doseGate = doseGate,
        )
        val doseRepo = RoomDoseRepository(doseDao, {}, cloud)
        val uid = "uid-doses"
        val day = "2026-12-28"
        val cutoff = "2026-12-14"

        // Seed an existing local dose from an earlier sync.
        doseDao.mark(DoseEntity(uid, day, "m1@480", "m1", 480, taken = true))
        doseDao.mark(DoseEntity(GUEST_UID, day, "g1@480", "g1", 480, taken = true))

        // Start an in-flight mark whose cloud write stays suspended.
        val markJob = launch { doseRepo.mark(uid, day, listOf("m2@1200"), taken = true) }
        runCurrent()
        assertTrue("m2@1200" in doseRepo.takenDoses(uid, day))

        // Concurrent snapshot lacking m2@1200 and m1@480 removes stale m1@480 but preserves in-flight m2@1200.
        doseRepo.syncFromCloud(uid, cutoff, emptyList(), allowUploadWhenRemoteEmpty = false)
        assertEquals(setOf("m2@1200"), doseRepo.takenDoses(uid, day))

        // Finish cloud write; next empty remote snapshot reconciles deletion of m2@1200 too.
        doseGate.complete(Unit)
        markJob.join()
        doseRepo.syncFromCloud(uid, cutoff, emptyList(), allowUploadWhenRemoteEmpty = false)
        assertTrue(doseRepo.takenDoses(uid, day).isEmpty())

        // Guest dose stays completely untouched.
        assertEquals(setOf("g1@480"), doseRepo.takenDoses(GUEST_UID, day))
    }

    private class InMemoryMedicationDao : MedicationDao {
        private val items = MutableStateFlow<List<MedicationEntity>>(emptyList())
        override fun observe(userId: String): Flow<List<MedicationEntity>> =
            items.map { list -> list.filter { it.userId == userId } }
        override suspend fun list(userId: String) = items.value.filter { it.userId == userId }
        override suspend fun findById(userId: String, id: String) =
            items.value.firstOrNull { it.userId == userId && it.id == id }
        override suspend fun save(medication: MedicationEntity) {
            items.value = items.value.filterNot { it.userId == medication.userId && it.id == medication.id } + medication
        }
        override suspend fun delete(userId: String, id: String) {
            items.value = items.value.filterNot { it.userId == userId && it.id == id }
        }
        override suspend fun clearAll(userId: String) {
            items.value = items.value.filterNot { it.userId == userId }
        }
        override suspend fun count(userId: String) = list(userId).size
    }

    private class RecordingPhotoRepository(private val onRestore: () -> Unit = {}) : PhotoRepository {
        var encodeCalls = 0
        var restoreCalls = 0
        override fun newCapture(): Uri = error("unused")
        override fun importPhoto(source: Uri): String? = null
        override fun confirm(photo: String): String? = photo
        override fun deleteOwned(photo: String?) = Unit
        override fun clear(inUse: Collection<String?>) = Unit
        override fun thumbnail(photo: String?, side: Int): Bitmap? = null
        override fun encodeThumbnailBase64(photo: String?): String? {
            if (photo.isNullOrBlank()) return null
            encodeCalls++
            val name = photo.substringAfterLast('/').substringBefore('.')
            return "BASE64_$name"
        }
        override fun saveRestoredThumbnail(medicationId: String, photoBase64: String): String {
            restoreCalls++
            onRestore()
            val hash = CloudSyncIds.shortHash(photoBase64)
            return "content://local/sync-$medicationId-$hash.jpg"
        }
        override fun matchesPhotoHash(photo: String?, expectedHash: String): Boolean =
            photo != null && photo.endsWith("-$expectedHash.jpg")
    }

    private class RecordingCloudGateway(
        private val remotePrefs: CloudPreferences? = null,
        private val remoteMeds: List<CloudMedication> = emptyList(),
        private val remoteDoses: List<CloudDose> = emptyList(),
        private val remoteContacts: List<CloudContact> = emptyList(),
    ) : CloudSyncGateway {
        override val enabled = true
        val observedUsers = mutableListOf<String>()
        val prefUpdates = mutableListOf<Pair<String, Map<String, Any>>>()
        val upsertedMeds = mutableListOf<Pair<CloudMedication, Boolean>>()
        val deletedMeds = mutableListOf<String>()

        override fun observePreferences(userId: String): Flow<CloudPreferences> {
            observedUsers += userId
            return if (remotePrefs != null) flowOf(remotePrefs) else flowOf()
        }
        override suspend fun updatePreferences(userId: String, fields: Map<String, Any>) {
            prefUpdates += userId to fields
        }
        override fun observeMedications(userId: String) = flowOf(remoteMeds)
        override suspend fun upsertMedication(userId: String, medication: CloudMedication, includePhotoField: Boolean) {
            upsertedMeds += medication to includePhotoField
        }
        override suspend fun deleteMedication(userId: String, medicationId: String) {
            deletedMeds += medicationId
        }
        override fun observeDoses(userId: String, cutoffDay: String) = flowOf(remoteDoses)
        override suspend fun upsertDose(userId: String, dose: CloudDose) = Unit
        override suspend fun deleteDose(userId: String, day: String, doseKey: String) = Unit
        override fun observeContacts(userId: String) = flowOf(remoteContacts)
        override suspend fun upsertContact(userId: String, contact: CloudContact) = Unit
        override suspend fun deleteContact(userId: String, contactId: String) = Unit
    }

    private class InMemoryPreferencesRepository : PreferencesRepository {
        private val synced = mutableSetOf<String>()
        override fun hasSyncedWithCloud(userId: String) = userId in synced
        override fun markSyncedWithCloud(userId: String) { synced += userId }
        override fun clearAll(userId: String) = synced.remove(userId)

        private val scales = mutableMapOf<String, Float>()
        private val langs = mutableMapOf<String, String>()
        private val names = mutableMapOf<String, String>()
        private val dobs = mutableMapOf<String, String>()
        private val questions = mutableMapOf<String, Set<String>>()
        private val cloudAi = mutableMapOf<String, Boolean>()

        override fun textScale(userId: String) = scales[userId] ?: 1.0f
        override fun saveTextScale(userId: String, value: Float) { scales[userId] = value.coerceAtMost(MAX_TEXT_SCALE) }
        override fun language(userId: String) = langs[userId] ?: "pt"
        override fun saveLanguage(userId: String, value: String) { langs[userId] = value }
        override fun name(userId: String) = names[userId].orEmpty()
        override fun saveName(userId: String, value: String) { names[userId] = value }
        override fun dateOfBirth(userId: String) = dobs[userId].orEmpty()
        override fun saveBirthDate(userId: String, value: String) { dobs[userId] = value }
        override fun selectedQuestions(userId: String) = questions[userId].orEmpty()
        override fun saveSelectedQuestions(userId: String, ids: Set<String>) { questions[userId] = ids }
        override fun cloudAiEnabled(userId: String) = cloudAi[userId] ?: super.cloudAiEnabled(userId)
        override fun saveCloudAiEnabled(userId: String, enabled: Boolean) { cloudAi[userId] = enabled }
    }

    private object NoOpDoseRepo : DoseRepository {
        override fun observe(userId: String, day: String) = flowOf(emptySet<String>())
        override suspend fun takenDoses(userId: String, day: String) = emptySet<String>()
        override suspend fun mark(userId: String, day: String, keys: Collection<String>, taken: Boolean) = Unit
        override suspend fun deleteOld(userId: String, cutoff: String) = Unit
    }

    private object NoOpContactRepo : ContactRepository {
        override fun observe(userId: String) = flowOf(emptyList<Contact>())
        override suspend fun list(userId: String) = emptyList<Contact>()
        override suspend fun save(userId: String, contact: Contact) = Unit
        override suspend fun delete(userId: String, id: String) = Unit
    }

    private class InMemoryContactDao : ContactDao {
        private val items = MutableStateFlow<List<ContactEntity>>(emptyList())
        override fun observe(userId: String): Flow<List<ContactEntity>> =
            items.map { list -> list.filter { it.userId == userId } }
        override suspend fun list(userId: String) = items.value.filter { it.userId == userId }
        override suspend fun lastPosition(userId: String) =
            items.value.filter { it.userId == userId }.maxOfOrNull { it.position } ?: 0L
        override suspend fun save(contact: ContactEntity) {
            items.value = items.value.filterNot { it.userId == contact.userId && it.id == contact.id } + contact
        }
        override suspend fun delete(userId: String, id: String) {
            items.value = items.value.filterNot { it.userId == userId && it.id == id }
        }
        override suspend fun clearAll(userId: String) {
            items.value = items.value.filterNot { it.userId == userId }
        }
    }

    private class InMemoryDoseDao : DoseDao {
        private val items = MutableStateFlow<List<DoseEntity>>(emptyList())
        override fun observe(userId: String, day: String): Flow<List<String>> =
            items.map { list -> list.filter { it.userId == userId && it.day == day && it.taken }.map { it.key } }
        override suspend fun takenDoses(userId: String, day: String): List<String> =
            items.value.filter { it.userId == userId && it.day == day && it.taken }.map { it.key }
        override fun observeFrom(userId: String, cutoff: String): Flow<List<DoseEntity>> =
            items.map { list -> list.filter { it.userId == userId && it.day >= cutoff && it.taken } }
        override suspend fun listFrom(userId: String, cutoff: String): List<DoseEntity> =
            items.value.filter { it.userId == userId && it.day >= cutoff && it.taken }
        override suspend fun mark(scheduledDose: DoseEntity) {
            items.value = items.value.filterNot {
                it.userId == scheduledDose.userId && it.day == scheduledDose.day && it.key == scheduledDose.key
            } + scheduledDose
        }
        override suspend fun unmark(userId: String, day: String, keys: List<String>) {
            val remove = keys.toSet()
            items.value = items.value.filterNot { it.userId == userId && it.day == day && it.key in remove }
        }
        override suspend fun deleteBefore(userId: String, cutoff: String) {
            items.value = items.value.filterNot { it.userId == userId && it.day < cutoff }
        }
        override suspend fun clearAll(userId: String) {
            items.value = items.value.filterNot { it.userId == userId }
        }
    }

    private class SuspendingCloudGateway(
        private val medGate: CompletableDeferred<Unit>,
        private val contactGate: CompletableDeferred<Unit>,
        private val doseGate: CompletableDeferred<Unit> = CompletableDeferred(Unit),
    ) : CloudSyncGateway {
        override val enabled = true
        override fun observePreferences(userId: String) = flowOf<CloudPreferences>()
        override suspend fun updatePreferences(userId: String, fields: Map<String, Any>) = Unit
        override fun observeMedications(userId: String) = flowOf(emptyList<CloudMedication>())
        override suspend fun upsertMedication(userId: String, medication: CloudMedication, includePhotoField: Boolean) {
            medGate.await()
        }
        override suspend fun deleteMedication(userId: String, medicationId: String) = Unit
        override fun observeDoses(userId: String, cutoffDay: String) = flowOf(emptyList<CloudDose>())
        override suspend fun upsertDose(userId: String, dose: CloudDose) {
            doseGate.await()
        }
        override suspend fun deleteDose(userId: String, day: String, doseKey: String) = Unit
        override fun observeContacts(userId: String) = flowOf(emptyList<CloudContact>())
        override suspend fun upsertContact(userId: String, contact: CloudContact) {
            contactGate.await()
        }
        override suspend fun deleteContact(userId: String, contactId: String) = Unit
    }
}
