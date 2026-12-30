package pt.upca.vendanzacare

import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import pt.upca.vendanzacare.database.MedicationDao
import pt.upca.vendanzacare.database.MedicationEntity
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.CloudContact
import pt.upca.vendanzacare.models.CloudDose
import pt.upca.vendanzacare.models.CloudMedication
import pt.upca.vendanzacare.models.CloudPreferences
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.FirestoreSchema
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.repositories.CloudSyncCoordinator
import pt.upca.vendanzacare.repositories.CloudSyncGateway
import pt.upca.vendanzacare.repositories.ContactRepository
import pt.upca.vendanzacare.repositories.DefaultGuestDataImporter
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.PhotoRepository
import pt.upca.vendanzacare.repositories.PreferencesRepository
import pt.upca.vendanzacare.repositories.RoomMedicationRepository

@OptIn(ExperimentalCoroutinesApi::class)
class GuestDataImporterTest {

    @Test
    fun importsDifferentRegimensSeparatelyEvenWhenIdsCollide() = runTest {
        val harness = TestHarness(StandardTestDispatcher(testScheduler))
        val account = Medication("same", "Example", strength = "5 mg", dose = "1 tablet", times = listOf(480, 1200))
        harness.medications.save("account", account)
        harness.medications.save(GUEST_UID, account.copy(dose = "2 tablets"))
        harness.medications.save(GUEST_UID, account.copy(id = "later", times = listOf(600)))
        harness.medications.save(GUEST_UID, account.copy(id = "match", dose = " 1 TABLET ", times = listOf(1200, 480)))
        val day = "2026-12-27"
        harness.doses.mark(GUEST_UID, day, listOf("same@480", "later@600", "match@1200"), true)

        val result = harness.importer.importToAccount("account")
        assertEquals(2, result.importedMedications)
        val different = harness.medications.list("account").single { it.dose == "2 tablets" }
        assertTrue(different.id != account.id)
        assertEquals(setOf("${different.id}@480", "later@600", "same@1200"), harness.doses.takenDoses("account", day))
        assertFalse(harness.importer.inspect("account").hasData)
    }

    @Test
    fun importingGuestOptInPreservesAccountOptOutLocallyAndRemotely() = runTest {
        val harness = TestHarness(StandardTestDispatcher(testScheduler))
        harness.preferences.saveCloudAiEnabled("account", false)
        harness.preferences.saveCloudAiEnabled(GUEST_UID, true)
        harness.preferences.saveLanguage(GUEST_UID, AppLanguages.EN)
        assertTrue(harness.importer.importToAccount("account").importedSettings)
        assertFalse(harness.preferences.cloudAiEnabled("account"))
        assertEquals(false, harness.cloud.prefUpdates.single().second[FirestoreSchema.FIELD_CLOUD_AI_ENABLED])
    }

    @Test
    fun rejectsGuestTargetUser() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val harness = TestHarness(dispatcher)

        val summary = harness.importer.inspect(GUEST_UID)
        assertFalse(summary.hasData)

        try {
            harness.importer.importToAccount(GUEST_UID)
            fail("Expected IllegalArgumentException when importing into GUEST_UID")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun importsMedicationsPhotosDosesContactsAndSettingsIdempotentlyWithoutDeletingGuest() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val harness = TestHarness(dispatcher, cutoffDay = "2026-12-13")
        val targetUid = "uid-maria"

        // Seed local guest data (medications with photo, recent + stale doses, contacts, custom settings).
        val guestMed1 = Medication(
            id = "g-med-1",
            name = "Metformina",
            strength = "500 mg",
            dose = "1 comprimido",
            times = listOf(480, 1200),
            photo = "content://pt.upca.vendanzacare.fotos/local_guest/foto-1.jpg",
        )
        val guestMed2 = Medication(
            id = "g-med-2",
            name = "Paracetamol",
            strength = "1000 mg",
            dose = "1 comprimido",
            times = listOf(480),
            endDate = "2026-12-30",
        )
        harness.medications.save(GUEST_UID, guestMed1)
        harness.medications.save(GUEST_UID, guestMed2)

        harness.doses.mark(GUEST_UID, "2026-12-27", listOf("g-med-1@480", "g-med-2@480"), taken = true)
        harness.doses.mark(GUEST_UID, "2026-12-26", listOf("g-med-1@1200"), taken = true)
        // Dose older than 14-day cutoff should be ignored.
        harness.doses.mark(GUEST_UID, "2026-12-01", listOf("g-med-1@480"), taken = true)
        // Orphan dose for a deleted med should be ignored.
        harness.doses.mark(GUEST_UID, "2026-12-27", listOf("deleted-med@480"), taken = true)

        harness.contacts.save(GUEST_UID, Contact("c-1", "Filha Ana", "+351 912 345 678"))
        harness.contacts.save(GUEST_UID, Contact("c-2", "Farmácia Central", "253 000 111"))

        harness.preferences.saveLanguage(GUEST_UID, AppLanguages.EN)
        harness.preferences.saveTextScale(GUEST_UID, LARGE_TEXT_SCALE)
        harness.preferences.saveCloudAiEnabled(GUEST_UID, false)
        harness.preferences.saveSelectedQuestions(GUEST_UID, (1..40).map { "q-%02d".format(it) }.toSet())
        // Pre-populate 20 questions on target so the union exceeds 50 and must be capped at 50 for firestore.rules.
        harness.preferences.saveSelectedQuestions(targetUid, (31..60).map { "q-%02d".format(it) }.toSet())

        // 1. Inspect before import.
        val before = harness.importer.inspect(targetUid)
        assertTrue(before.hasData)
        assertEquals(2, before.medicationCount)
        assertEquals(3, before.doseCount)
        assertEquals(2, before.contactCount)
        assertTrue(before.hasSettings)

        // 2. Run explicit import and collect preferencesSynced event.
        val syncedEvents = mutableListOf<String>()
        val collectJob = launch(dispatcher) { harness.sync.preferencesSynced.collect { syncedEvents += it } }

        val result = harness.importer.importToAccount(targetUid)
        advanceUntilIdle()
        collectJob.cancel()

        assertEquals(2, result.importedMedications)
        assertEquals(0, result.skippedMedications)
        assertEquals(3, result.importedDoses)
        assertEquals(2, result.importedContacts)
        assertTrue(result.importedSettings)

        // Verify copied photo belongs to target user and was Base64-synced to Firestore.
        val importedMed1 = harness.medications.findById(targetUid, "g-med-1")!!
        assertEquals("content://copied/$targetUid/foto-1.jpg", importedMed1.photo)
        assertEquals(1, harness.photoCopyCalls)
        assertTrue(harness.cloud.upsertedMeds.any { it.id == "g-med-1" && it.photoBase64 == "BASE64_foto-1" })
        assertTrue(harness.cloud.upsertedMeds.any { it.id == "g-med-2" && it.endDate == "2026-12-30" })

        // Verify doses and contacts imported.
        assertEquals(setOf("g-med-1@480", "g-med-2@480"), harness.doses.takenDoses(targetUid, "2026-12-27"))
        assertEquals(setOf("g-med-1@1200"), harness.doses.takenDoses(targetUid, "2026-12-26"))
        assertEquals(2, harness.contacts.list(targetUid).size)

        // Verify preferences merged, capped at 50, pushed to Firestore, and live UI notified.
        assertEquals(AppLanguages.EN, harness.preferences.language(targetUid))
        assertEquals(LARGE_TEXT_SCALE, harness.preferences.textScale(targetUid), 0.001f)
        assertFalse(harness.preferences.cloudAiEnabled(targetUid))
        assertEquals(50, harness.preferences.selectedQuestions(targetUid).size)
        assertTrue(harness.preferences.hasGuestSettingsImported(targetUid))
        assertEquals(listOf(targetUid), syncedEvents)

        val prefPush = harness.cloud.prefUpdates.single()
        assertEquals(targetUid, prefPush.first)
        assertEquals(AppLanguages.EN, prefPush.second[FirestoreSchema.FIELD_LANGUAGE])
        assertEquals(LARGE_TEXT_SCALE.toDouble(), prefPush.second[FirestoreSchema.FIELD_TEXT_SCALE])
        assertEquals(false, prefPush.second[FirestoreSchema.FIELD_CLOUD_AI_ENABLED])
        assertEquals(50, (prefPush.second[FirestoreSchema.FIELD_SELECTED_QUESTIONS] as List<*>).size)

        // 3. Local guest data remains completely intact (non-destructive).
        assertEquals(2, harness.medications.list(GUEST_UID).size)
        assertEquals(guestMed1.photo, harness.medications.findById(GUEST_UID, "g-med-1")?.photo)
        assertEquals(2, harness.contacts.list(GUEST_UID).size)
        assertEquals(AppLanguages.EN, harness.preferences.language(GUEST_UID))

        // 4. Idempotent repeat inspect & import.
        val after = harness.importer.inspect(targetUid)
        assertFalse(after.hasData)
        assertEquals(0, after.medicationCount)
        assertEquals(0, after.doseCount)
        assertEquals(0, after.contactCount)
        assertFalse(after.hasSettings)

        val repeat = harness.importer.importToAccount(targetUid)
        assertEquals(0, repeat.importedMedications)
        assertEquals(2, repeat.skippedMedications)
        assertEquals(0, repeat.importedDoses)
        assertEquals(0, repeat.importedContacts)
        assertFalse(repeat.importedSettings)
    }

    @Test
    fun deduplicatesByNormalizedSignatureAndRemapsDoseIds() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val harness = TestHarness(dispatcher, cutoffDay = "2026-12-13")
        val targetUid = "uid-joao"

        // Target already has Metformina 500 mg under a different ID and an existing contact with different formatting.
        harness.medications.save(targetUid, Medication(id = "target-met", name = "metformina", strength = "500 mg", times = listOf(480)))
        harness.contacts.save(targetUid, Contact(id = "target-c1", name = "Filha Ana", number = "912345678"))

        // Guest has same medication (different casing/ID) + a new dose on it, plus a brand-new med, plus duplicate contact.
        harness.medications.save(GUEST_UID, Medication(id = "guest-met", name = "Metformina", strength = "500 MG", times = listOf(480)))
        harness.medications.save(GUEST_UID, Medication(id = "guest-new", name = "Venopress", strength = "500 mg", times = listOf(480)))
        harness.doses.mark(GUEST_UID, "2026-12-27", listOf("guest-met@480", "guest-new@480"), taken = true)
        harness.contacts.save(GUEST_UID, Contact(id = "guest-c1", name = "filha ana", number = "912 345 678"))

        val summary = harness.importer.inspect(targetUid)
        assertEquals(1, summary.medicationCount)
        assertEquals(2, summary.doseCount)
        assertEquals(0, summary.contactCount)
        assertFalse(summary.hasSettings) // default guest prefs -> no settings to import

        val result = harness.importer.importToAccount(targetUid)
        assertEquals(1, result.importedMedications)
        assertEquals(1, result.skippedMedications)
        assertEquals(2, result.importedDoses)
        assertEquals(0, result.importedContacts)
        assertFalse(result.importedSettings)

        // Dose for deduplicated guest-met was remapped to existing target-met@480!
        assertEquals(setOf("target-met@480", "guest-new@480"), harness.doses.takenDoses(targetUid, "2026-12-27"))
        assertEquals(2, harness.medications.list(targetUid).size)
        assertEquals(1, harness.contacts.list(targetUid).size)
        assertFalse(harness.importer.inspect(targetUid).hasData)
    }

    private class TestHarness(
        dispatcher: kotlinx.coroutines.CoroutineDispatcher,
        cutoffDay: String = "2026-12-13",
    ) {
        var photoCopyCalls = 0
        val dao = InMemoryMedicationDao()
        val cloud = RecordingCloudGateway()
        val photoFactory = PhotoRepository.Factory { uid ->
            object : PhotoRepository {
                override fun newCapture(): Uri = error("unused")
                override fun importPhoto(source: Uri): String? = null
                override fun confirm(photo: String): String? = photo
                override fun copyPhotoFromGuest(sourcePhoto: String): String? {
                    if (uid == GUEST_UID || !sourcePhoto.contains("/local_guest/")) return null
                    photoCopyCalls++
                    val fileName = sourcePhoto.substringAfterLast('/')
                    return "content://copied/$uid/$fileName"
                }
                override fun deleteOwned(photo: String?) = Unit
                override fun clear(inUse: Collection<String?>) = Unit
                override fun thumbnail(photo: String?, side: Int): Bitmap? = null
                override fun encodeThumbnailBase64(photo: String?): String? {
                    if (photo.isNullOrBlank()) return null
                    val base = photo.substringAfterLast('/').substringBefore('.')
                    return "BASE64_$base"
                }
            }
        }
        val medications = RoomMedicationRepository(dao, {}, cloud, photoFactory)
        val doses = InMemoryDoseRepository()
        val contacts = InMemoryContactRepository()
        val preferences = InMemoryPreferencesRepository()
        val sync = CloudSyncCoordinator(cloud, medications, doses, contacts, preferences)
        val importer = DefaultGuestDataImporter(
            medications = medications,
            doses = doses,
            contacts = contacts,
            preferences = preferences,
            photos = photoFactory,
            sync = sync,
            ioDispatcher = dispatcher,
            cutoffDayProvider = { cutoffDay },
        )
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

    private class InMemoryDoseRepository : DoseRepository {
        private val data = mutableMapOf<Pair<String, String>, MutableSet<String>>()
        override fun observe(userId: String, day: String) = flowOf(data[userId to day]?.toSet().orEmpty())
        override suspend fun listFrom(userId: String, cutoffDay: String): Map<String, Set<String>> =
            data.filterKeys { (uid, day) -> uid == userId && day >= cutoffDay }
                .mapKeys { it.key.second }
                .mapValues { it.value.toSet() }
        override suspend fun takenDoses(userId: String, day: String) = data[userId to day]?.toSet().orEmpty()
        override suspend fun mark(userId: String, day: String, keys: Collection<String>, taken: Boolean) {
            val bucket = data.getOrPut(userId to day) { linkedSetOf() }
            if (taken) bucket.addAll(keys) else bucket.removeAll(keys.toSet())
        }
        override suspend fun deleteOld(userId: String, cutoff: String) {
            data.keys.removeAll { (uid, day) -> uid == userId && day < cutoff }
        }
    }

    private class InMemoryContactRepository : ContactRepository {
        private val items = mutableMapOf<String, MutableList<Contact>>()
        override fun observe(userId: String) = flowOf(items[userId]?.toList().orEmpty())
        override suspend fun list(userId: String) = items[userId]?.toList().orEmpty()
        override suspend fun save(userId: String, contact: Contact) {
            val list = items.getOrPut(userId) { mutableListOf() }
            list.removeAll { it.id == contact.id }
            list.add(contact)
        }
        override suspend fun delete(userId: String, id: String) {
            items[userId]?.removeAll { it.id == id }
        }
    }

    private class InMemoryPreferencesRepository : PreferencesRepository {
        private val scales = mutableMapOf<String, Float>()
        private val langs = mutableMapOf<String, String>()
        private val names = mutableMapOf<String, String>()
        private val dobs = mutableMapOf<String, String>()
        private val questions = mutableMapOf<String, Set<String>>()
        private val cloudAi = mutableMapOf<String, Boolean>()
        private val guestImported = mutableSetOf<String>()

        override fun textScale(userId: String) = scales[userId] ?: NORMAL_TEXT_SCALE
        override fun saveTextScale(userId: String, value: Float) { scales[userId] = value }
        override fun language(userId: String) = langs[userId] ?: AppLanguages.PT
        override fun saveLanguage(userId: String, value: String) { langs[userId] = value }
        override fun name(userId: String) = names[userId].orEmpty()
        override fun saveName(userId: String, value: String) { names[userId] = value }
        override fun dateOfBirth(userId: String) = dobs[userId].orEmpty()
        override fun saveBirthDate(userId: String, value: String) { dobs[userId] = value }
        override fun selectedQuestions(userId: String) = questions[userId].orEmpty()
        override fun saveSelectedQuestions(userId: String, ids: Set<String>) { questions[userId] = ids }
        override fun cloudAiEnabled(userId: String) = cloudAi[userId] ?: super.cloudAiEnabled(userId)
        override fun saveCloudAiEnabled(userId: String, enabled: Boolean) { cloudAi[userId] = enabled }
        override fun hasGuestSettingsImported(userId: String) = userId in guestImported
        override fun markGuestSettingsImported(userId: String) { guestImported += userId }
    }

    private class RecordingCloudGateway : CloudSyncGateway {
        override val enabled = true
        val prefUpdates = mutableListOf<Pair<String, Map<String, Any>>>()
        val upsertedMeds = mutableListOf<CloudMedication>()

        override fun observePreferences(userId: String): Flow<CloudPreferences> = flowOf()
        override suspend fun updatePreferences(userId: String, fields: Map<String, Any>) {
            prefUpdates += userId to fields
        }
        override fun observeMedications(userId: String) = flowOf(emptyList<CloudMedication>())
        override suspend fun upsertMedication(userId: String, medication: CloudMedication, includePhotoField: Boolean) {
            upsertedMeds += medication
        }
        override suspend fun deleteMedication(userId: String, medicationId: String) = Unit
        override fun observeDoses(userId: String, cutoffDay: String) = flowOf(emptyList<CloudDose>())
        override suspend fun upsertDose(userId: String, dose: CloudDose) = Unit
        override suspend fun deleteDose(userId: String, day: String, doseKey: String) = Unit
        override fun observeContacts(userId: String) = flowOf(emptyList<CloudContact>())
        override suspend fun upsertContact(userId: String, contact: CloudContact) = Unit
        override suspend fun deleteContact(userId: String, contactId: String) = Unit
    }
}
