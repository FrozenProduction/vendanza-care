package pt.upca.vendanzacare

import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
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
import pt.upca.vendanzacare.repositories.RoomMedicationRepository
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.domain.MAX_TEXT_SCALE

class CloudSyncTest {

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
    fun initialEmptyRemoteUploadsExistingLocalSprint2Medications() = runTest {
        val dao = InMemoryMedicationDao()
        val cloud = RecordingCloudGateway()
        val photos = RecordingPhotoRepository()
        val repo = RoomMedicationRepository(dao, {}, cloud, PhotoRepository.Factory { photos })
        val uid = "uid-sprint2"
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
        val candidates = listOf(File("../../docs/firestore.rules"), File("../docs/firestore.rules"), File("docs/firestore.rules"))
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
        override suspend fun count(userId: String) = list(userId).size
    }

    private class RecordingPhotoRepository : PhotoRepository {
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
        override fun cloudAiEnabled(userId: String) = cloudAi[userId] ?: true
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
}
