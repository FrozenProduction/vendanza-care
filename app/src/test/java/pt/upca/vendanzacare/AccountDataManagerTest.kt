package pt.upca.vendanzacare

import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.EmergencyCardData
import pt.upca.vendanzacare.domain.EmergencyCardLabels
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.CloudContact
import pt.upca.vendanzacare.models.CloudDose
import pt.upca.vendanzacare.models.CloudMedication
import pt.upca.vendanzacare.models.CloudPreferences
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.CloudSyncCoordinator
import pt.upca.vendanzacare.repositories.CloudSyncGateway
import pt.upca.vendanzacare.repositories.CloudUnavailableException
import pt.upca.vendanzacare.repositories.ContactRepository
import pt.upca.vendanzacare.repositories.DefaultAccountDataManager
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.EmergencyPdfExporter
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.PhotoRepository
import pt.upca.vendanzacare.repositories.PreferencesRepository
import pt.upca.vendanzacare.repositories.ReminderScheduler
import pt.upca.vendanzacare.repositories.ResultWrapper

@OptIn(ExperimentalCoroutinesApi::class)
class AccountDataManagerTest {

    @Test
    fun incompletePhotoCleanupReportsFailureAndStillCancelsReminders() = runTest {
        val harness = TestHarness(StandardTestDispatcher(testScheduler))
        harness.seedAccountAndGuest("account")
        harness.photosDeleted = false
        assertEquals(ResultWrapper.Error(UiError.DELETE_DATA_FAILED), harness.manager.deleteAllAccountData("account"))
        assertEquals(listOf("account"), harness.reminders.cancelledUsers)
        assertEquals(ResultWrapper.Error(UiError.DELETE_ACCOUNT_FAILED), harness.manager.deleteAccount("correct-pass"))
        assertEquals("account", harness.auth.account.value.uid)
    }

    @Test
    fun failedPdfCleanupReportsDataErasureFailureAndStillCancelsReminders() = runTest {
        val harness = TestHarness(StandardTestDispatcher(testScheduler))
        harness.seedAccountAndGuest("account")
        harness.pdfExporter.clearSucceeds = false

        assertEquals(ResultWrapper.Error(UiError.DELETE_DATA_FAILED), harness.manager.deleteAllAccountData("account"))
        assertEquals(listOf("account"), harness.pdfExporter.clearedUsers)
        assertEquals(listOf("account"), harness.reminders.cancelledUsers)
    }

    @Test
    fun failedPdfCleanupPreventsAuthDeletionAndStillCancelsReminders() = runTest {
        val harness = TestHarness(StandardTestDispatcher(testScheduler))
        harness.seedAccountAndGuest("account")
        harness.pdfExporter.clearSucceeds = false

        assertEquals(ResultWrapper.Error(UiError.DELETE_ACCOUNT_FAILED), harness.manager.deleteAccount("correct-pass"))
        assertEquals(listOf("account"), harness.pdfExporter.clearedUsers)
        assertEquals(listOf("account"), harness.reminders.cancelledUsers)
        assertEquals("account", harness.auth.account.value.uid)
    }

    @Test
    fun failedChecklistCommitPreventsReportingDataErasureAndStillCancelsReminders() = runTest {
        val harness = TestHarness(StandardTestDispatcher(testScheduler))
        harness.seedAccountAndGuest("account")
        harness.preferences.commitSucceeds = false

        assertEquals(ResultWrapper.Error(UiError.DELETE_DATA_FAILED), harness.manager.deleteAllAccountData("account"))
        assertEquals(listOf("account"), harness.reminders.cancelledUsers)
        assertEquals(listOf("account"), harness.pdfExporter.clearedUsers)
        assertEquals(setOf(1), harness.preferences.checkedGuideItems(GUEST_UID, "quedas"))
    }

    @Test
    fun failedPreferenceCommitPreventsReportingAccountDeletion() = runTest {
        val harness = TestHarness(StandardTestDispatcher(testScheduler))
        harness.seedAccountAndGuest("account")
        harness.preferences.commitSucceeds = false
        assertEquals(ResultWrapper.Error(UiError.DELETE_ACCOUNT_FAILED), harness.manager.deleteAccount("correct-pass"))
        assertEquals("account", harness.auth.account.value.uid)
        assertEquals(listOf("account"), harness.reminders.cancelledUsers)
    }

    @Test
    fun deleteAllAccountDataErasesCloudAndLocalWhileKeepingAccountAndGuestIntact() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val harness = TestHarness(dispatcher)
        val uid = "uid-joana"
        harness.seedAccountAndGuest(uid)

        val prefSynced = mutableListOf<String>()
        val job = launch(dispatcher) { harness.sync.preferencesSynced.collect { prefSynced += it } }

        val result = harness.manager.deleteAllAccountData(uid)
        advanceUntilIdle()
        job.cancel()

        assertEquals(ResultWrapper.Success(Unit), result)
        assertEquals(listOf(uid to false), harness.cloud.deletedAllCalls)

        // Signed-in user's local records, photos, questions, import flag and reminders were wiped.
        assertTrue(harness.medications.list(uid).isEmpty())
        assertTrue(harness.doses.listFrom(uid, "2026-01-01").isEmpty())
        assertTrue(harness.contacts.list(uid).isEmpty())
        assertEquals(listOf(uid), harness.deletedPhotosFor)
        assertEquals(listOf(uid), harness.pdfExporter.clearedUsers)
        assertTrue(harness.preferences.selectedQuestions(uid).isEmpty())
        assertTrue(harness.preferences.checkedGuideItems(uid, "cirurgia").isEmpty())
        assertTrue(harness.preferences.checkedGuideItems(uid, "quedas").isEmpty())
        assertEquals(setOf(1), harness.preferences.checkedGuideItems(GUEST_UID, "quedas"))
        assertFalse(harness.preferences.hasGuestSettingsImported(uid))
        assertEquals(listOf(uid), harness.reminders.cancelledUsers)
        assertEquals(listOf(uid), prefSynced)

        // Login session stays active and account settings (e.g. language) stay intact.
        assertEquals(uid, harness.auth.account.value.uid)
        assertEquals(AppLanguages.EN, harness.preferences.language(uid))

        // Guest mode data is completely untouched.
        assertEquals(1, harness.medications.list(GUEST_UID).size)
        assertEquals(1, harness.doses.listFrom(GUEST_UID, "2026-01-01").size)
        assertEquals(1, harness.contacts.list(GUEST_UID).size)
        assertEquals(setOf("g-q1"), harness.preferences.selectedQuestions(GUEST_UID))
    }

    @Test
    fun deleteAllAccountDataRejectsGuestAndOfflineFailureLeavesLocalDataIntact() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val harness = TestHarness(dispatcher)
        val uid = "uid-offline"
        harness.seedAccountAndGuest(uid)

        assertEquals(
            ResultWrapper.Error(UiError.DELETE_DATA_FAILED),
            harness.manager.deleteAllAccountData(GUEST_UID),
        )

        harness.cloud.failDeleteAllWith = CloudUnavailableException()
        val offlineResult = harness.manager.deleteAllAccountData(uid)
        assertEquals(ResultWrapper.Error(UiError.OFFLINE), offlineResult)

        // Nothing local was wiped when server deletion could not run.
        assertEquals(1, harness.medications.list(uid).size)
        assertEquals(1, harness.doses.listFrom(uid, "2026-01-01").size)
        assertEquals(1, harness.contacts.list(uid).size)
        assertTrue(harness.deletedPhotosFor.isEmpty())
        assertTrue(harness.pdfExporter.clearedUsers.isEmpty())
        assertTrue(harness.reminders.cancelledUsers.isEmpty())
        assertEquals(setOf("u-q1"), harness.preferences.selectedQuestions(uid))
        assertEquals(setOf(0, 3), harness.preferences.checkedGuideItems(uid, "quedas"))
    }

    @Test
    fun deleteAccountReauthenticatesFirstAndWrongPasswordLeavesEverythingIntact() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val harness = TestHarness(dispatcher)
        val uid = "uid-secure"
        harness.seedAccountAndGuest(uid)

        val deletedEvents = mutableListOf<Unit>()
        val job = launch(dispatcher) { harness.manager.accountDeleted.collect { deletedEvents += it } }

        val wrong = harness.manager.deleteAccount("wrong-pass")
        advanceUntilIdle()
        job.cancel()

        assertEquals(ResultWrapper.Error(UiError.WRONG_PASSWORD), wrong)
        assertTrue(deletedEvents.isEmpty())
        assertTrue(harness.cloud.deletedAllCalls.isEmpty())
        assertEquals(1, harness.medications.list(uid).size)
        assertEquals(1, harness.contacts.list(uid).size)
        assertTrue(harness.deletedPhotosFor.isEmpty())
        assertTrue(harness.pdfExporter.clearedUsers.isEmpty())
        assertEquals(uid, harness.auth.account.value.uid)
    }

    @Test
    fun deleteAccountOfflineFailureLeavesAuthAndLocalDataIntact() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val harness = TestHarness(dispatcher)
        val uid = "uid-netfail"
        harness.seedAccountAndGuest(uid)
        harness.cloud.failDeleteAllWith = CloudUnavailableException()

        val result = harness.manager.deleteAccount("correct-pass")

        assertEquals(ResultWrapper.Error(UiError.OFFLINE), result)
        assertEquals(uid, harness.auth.account.value.uid)
        assertEquals(1, harness.medications.list(uid).size)
        assertTrue(harness.deletedPhotosFor.isEmpty())
        assertTrue(harness.pdfExporter.clearedUsers.isEmpty())
    }

    @Test
    fun deleteAccountErasesCloudAndLocalEmitsEventAndPreservesGuest() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val harness = TestHarness(dispatcher)
        val uid = "uid-erase"
        harness.seedAccountAndGuest(uid)

        val deletedEvents = mutableListOf<Unit>()
        val job = launch(dispatcher) { harness.manager.accountDeleted.collect { deletedEvents += it } }

        val result = harness.manager.deleteAccount("correct-pass")
        advanceUntilIdle()
        job.cancel()

        assertEquals(ResultWrapper.Success(Unit), result)
        assertEquals(1, deletedEvents.size)
        assertEquals(listOf("reauth", "cloud-delete:$uid:true", "auth-delete:$uid"), harness.events)
        assertEquals(GUEST_UID, harness.auth.account.value.uid)

        // Signed-in user's local records, photos, preferences and reminders were cleared.
        assertTrue(harness.medications.list(uid).isEmpty())
        assertTrue(harness.doses.listFrom(uid, "2026-01-01").isEmpty())
        assertTrue(harness.contacts.list(uid).isEmpty())
        assertEquals(listOf(uid), harness.deletedPhotosFor)
        assertEquals(listOf(uid), harness.pdfExporter.clearedUsers)
        assertEquals(listOf(uid), harness.preferences.clearedAllUsers)
        assertTrue(harness.preferences.checkedGuideItems(uid, "quedas").isEmpty())
        assertEquals(setOf(1), harness.preferences.checkedGuideItems(GUEST_UID, "quedas"))
        assertEquals(listOf(uid), harness.reminders.cancelledUsers)

        // Guest mode data remains 100% untouched.
        assertEquals(1, harness.medications.list(GUEST_UID).size)
        assertEquals(1, harness.doses.listFrom(GUEST_UID, "2026-01-01").size)
        assertEquals(1, harness.contacts.list(GUEST_UID).size)
        assertEquals(setOf("g-q1"), harness.preferences.selectedQuestions(GUEST_UID))
    }

    private class TestHarness(dispatcher: kotlinx.coroutines.CoroutineDispatcher) {
        val events = mutableListOf<String>()
        val deletedPhotosFor = mutableListOf<String>()
        var photosDeleted = true
        val auth = FakeAuthRepository(events)
        val cloud = FakeCloudGateway(events)
        val medications = InMemoryMedicationRepo()
        val doses = InMemoryDoseRepo()
        val contacts = InMemoryContactRepo()
        val preferences = InMemoryPrefsRepo()
        val pdfExporter = FakePdfExporter()
        val reminders = RecordingReminders()
        val photos = PhotoRepository.Factory { uid ->
            object : PhotoRepository {
                override fun newCapture(): Uri = error("unused")
                override fun importPhoto(source: Uri): String? = null
                override fun confirm(photo: String): String? = photo
                override fun deleteOwned(photo: String?) = Unit
                override fun deleteAll(): Boolean {
                    deletedPhotosFor += uid
                    return photosDeleted
                }
                override fun clear(inUse: Collection<String?>) = Unit
                override fun thumbnail(photo: String?, side: Int): Bitmap? = null
            }
        }
        val sync = CloudSyncCoordinator(cloud, medications, doses, contacts, preferences)
        val manager = DefaultAccountDataManager(
            auth = auth,
            cloud = cloud,
            medications = medications,
            doses = doses,
            contacts = contacts,
            preferences = preferences,
            photos = photos,
            pdfExporter = pdfExporter,
            reminders = reminders,
            sync = sync,
            ioDispatcher = dispatcher,
        )

        suspend fun seedAccountAndGuest(uid: String) {
            auth.account.value = Account(uid = uid, email = "qa.user@example.com", displayName = "QA User")
            medications.save(uid, Medication("u-m1", "Paracetamol", times = listOf(480)))
            doses.mark(uid, "2026-12-28", listOf("u-m1@480"), taken = true)
            contacts.save(uid, Contact("u-c1", "Farmácia", "253000111"))
            preferences.saveLanguage(uid, AppLanguages.EN)
            preferences.saveTextScale(uid, LARGE_TEXT_SCALE)
            preferences.saveSelectedQuestions(uid, setOf("u-q1"))
            preferences.saveCheckedGuideItems(uid, "cirurgia", setOf(2))
            preferences.saveCheckedGuideItems(uid, "quedas", setOf(0, 3))
            preferences.saveCheckedGuideItems(GUEST_UID, "quedas", setOf(1))
            preferences.markGuestSettingsImported(uid)

            medications.save(GUEST_UID, Medication("g-m1", "Ibuprofeno", times = listOf(480)))
            doses.mark(GUEST_UID, "2026-12-28", listOf("g-m1@480"), taken = true)
            contacts.save(GUEST_UID, Contact("g-c1", "Bombeiros", "253000222"))
            preferences.saveSelectedQuestions(GUEST_UID, setOf("g-q1"))
        }
    }

    private class FakeAuthRepository(private val events: MutableList<String>) : AuthRepository {
        override val account = MutableStateFlow(Account())
        override val loginEnabled = true
        override fun signIn(email: String, password: String) = flowOf(ResultWrapper.Success(Unit))
        override fun register(email: String, password: String, name: String, dateOfBirth: String) =
            flowOf(ResultWrapper.Success(Unit))
        override fun saveProfile(name: String, dateOfBirth: String) = flowOf(ResultWrapper.Success(Unit))
        override fun signOut() { account.value = Account() }

        override suspend fun deleteAccount(
            password: String,
            onDeleteData: suspend (uid: String) -> Unit,
        ): ResultWrapper<Unit> {
            val current = account.value
            if (current.uid == GUEST_UID) return ResultWrapper.Error(UiError.SIGN_IN_AGAIN)
            if (password != "correct-pass") return ResultWrapper.Error(UiError.WRONG_PASSWORD)
            events += "reauth"
            return try {
                onDeleteData(current.uid)
                events += "auth-delete:${current.uid}"
                account.value = Account()
                ResultWrapper.Success(Unit)
            } catch (_: CloudUnavailableException) {
                ResultWrapper.Error(UiError.OFFLINE)
            } catch (_: Exception) {
                ResultWrapper.Error(UiError.DELETE_ACCOUNT_FAILED)
            }
        }
    }

    private class FakeCloudGateway(private val events: MutableList<String>) : CloudSyncGateway {
        override val enabled = true
        val deletedAllCalls = mutableListOf<Pair<String, Boolean>>()
        var failDeleteAllWith: Throwable? = null

        override fun observePreferences(userId: String): Flow<CloudPreferences> = flowOf()
        override suspend fun updatePreferences(userId: String, fields: Map<String, Any>) = Unit
        override fun observeMedications(userId: String) = flowOf(emptyList<CloudMedication>())
        override suspend fun upsertMedication(userId: String, medication: CloudMedication, includePhotoField: Boolean) = Unit
        override suspend fun deleteMedication(userId: String, medicationId: String) = Unit
        override fun observeDoses(userId: String, cutoffDay: String) = flowOf(emptyList<CloudDose>())
        override suspend fun upsertDose(userId: String, dose: CloudDose) = Unit
        override suspend fun deleteDose(userId: String, day: String, doseKey: String) = Unit
        override fun observeContacts(userId: String) = flowOf(emptyList<CloudContact>())
        override suspend fun upsertContact(userId: String, contact: CloudContact) = Unit
        override suspend fun deleteContact(userId: String, contactId: String) = Unit
        override suspend fun deleteAllUserData(userId: String, includeProfile: Boolean) {
            failDeleteAllWith?.let { throw it }
            events += "cloud-delete:$userId:$includeProfile"
            deletedAllCalls += userId to includeProfile
        }
    }

    private class InMemoryMedicationRepo : MedicationRepository {
        private val items = mutableMapOf<String, MutableList<Medication>>()
        override fun observe(userId: String) = flowOf(items[userId]?.toList().orEmpty())
        override suspend fun list(userId: String) = items[userId]?.toList().orEmpty()
        override suspend fun findById(userId: String, id: String) = items[userId]?.firstOrNull { it.id == id }
        override suspend fun save(userId: String, medication: Medication) {
            val list = items.getOrPut(userId) { mutableListOf() }
            list.removeAll { it.id == medication.id }
            list += medication
        }
        override suspend fun delete(userId: String, id: String) { items[userId]?.removeAll { it.id == id } }
        override suspend fun clearAllLocal(userId: String) { items.remove(userId) }
    }

    private class InMemoryDoseRepo : DoseRepository {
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
        override suspend fun clearAllLocal(userId: String) {
            data.keys.removeAll { (uid, _) -> uid == userId }
        }
    }

    private class InMemoryContactRepo : ContactRepository {
        private val items = mutableMapOf<String, MutableList<Contact>>()
        override fun observe(userId: String) = flowOf(items[userId]?.toList().orEmpty())
        override suspend fun list(userId: String) = items[userId]?.toList().orEmpty()
        override suspend fun save(userId: String, contact: Contact) {
            val list = items.getOrPut(userId) { mutableListOf() }
            list.removeAll { it.id == contact.id }
            list += contact
        }
        override suspend fun delete(userId: String, id: String) { items[userId]?.removeAll { it.id == id } }
        override suspend fun clearAllLocal(userId: String) { items.remove(userId) }
    }

    private class InMemoryPrefsRepo : PreferencesRepository {
        private val scales = mutableMapOf<String, Float>()
        private val langs = mutableMapOf<String, String>()
        private val names = mutableMapOf<String, String>()
        private val dobs = mutableMapOf<String, String>()
        private val questions = mutableMapOf<String, Set<String>>()
        private val checklists = mutableMapOf<Pair<String, String>, Set<Int>>()
        private val cloudAi = mutableMapOf<String, Boolean>()
        private val guestImported = mutableSetOf<String>()
        val clearedAllUsers = mutableListOf<String>()

        override fun textScale(userId: String) = scales[userId] ?: NORMAL_TEXT_SCALE
        override fun saveTextScale(userId: String, value: Float) { scales[userId] = value }
        override fun language(userId: String) = langs[userId] ?: AppLanguages.PT
        override fun saveLanguage(userId: String, value: String) { langs[userId] = value }
        override fun name(userId: String) = names[userId].orEmpty()
        override fun saveName(userId: String, value: String) { names[userId] = value }
        override fun dateOfBirth(userId: String) = dobs[userId].orEmpty()
        override fun saveBirthDate(userId: String, value: String) { dobs[userId] = value }
        override fun selectedQuestions(userId: String) = questions[userId].orEmpty()
        override fun checkedGuideItems(userId: String, guideId: String) = checklists[userId to guideId].orEmpty()
        override fun saveCheckedGuideItems(userId: String, guideId: String, indices: Set<Int>) {
            checklists[userId to guideId] = indices
        }
        override fun clearGuideChecklists(userId: String): Boolean {
            checklists.keys.removeAll { it.first == userId }
            return commitSucceeds
        }
        override fun saveSelectedQuestions(userId: String, ids: Set<String>) { questions[userId] = ids }
        override fun cloudAiEnabled(userId: String) = cloudAi[userId] ?: super.cloudAiEnabled(userId)
        override fun saveCloudAiEnabled(userId: String, enabled: Boolean) { cloudAi[userId] = enabled }
        override fun hasGuestSettingsImported(userId: String) = userId in guestImported
        override fun markGuestSettingsImported(userId: String) { guestImported += userId }
        override fun clearGuestSettingsImported(userId: String) { guestImported -= userId }
        var commitSucceeds = true
        override fun clearAll(userId: String): Boolean {
            clearedAllUsers += userId
            scales.remove(userId)
            langs.remove(userId)
            names.remove(userId)
            dobs.remove(userId)
            questions.remove(userId)
            clearGuideChecklists(userId)
            cloudAi.remove(userId)
            guestImported.remove(userId)
            return commitSucceeds
        }
    }

    private class FakePdfExporter : EmergencyPdfExporter {
        val clearedUsers = mutableListOf<String>()
        var clearSucceeds = true

        override suspend fun exportPdf(
            userId: String,
            data: EmergencyCardData,
            labels: EmergencyCardLabels,
            qrPayload: String,
        ): String? = error("Unexpected PDF export during erasure")

        override suspend fun clearForUser(userId: String): Boolean {
            clearedUsers += userId
            return clearSucceeds
        }
    }

    private class RecordingReminders : ReminderScheduler {
        val cancelledUsers = mutableListOf<String>()
        override fun reschedule(userId: String, medications: List<Medication>) = Unit
        override fun dismissNotification(medicationId: String, time: Int) = Unit
        override fun cancelAll(userId: String) { cancelledUsers += userId }
    }
}
