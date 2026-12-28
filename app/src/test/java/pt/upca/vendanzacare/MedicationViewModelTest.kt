package pt.upca.vendanzacare

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.AccountDataManager
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.OfflineGuestAuthRepository
import pt.upca.vendanzacare.repositories.ReminderScheduler
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.account.AccountViewModel
import pt.upca.vendanzacare.ui.account.isoDate
import pt.upca.vendanzacare.ui.medication.MedicationViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class MedicationViewModelTest {
    @Test fun observesTheNewDayAndActiveAccount() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val auth = FakeAuth()
            val doses = FakeDoses()
            val model = MedicationViewModel(BrandDictionary(emptyMap()), FakeMedications(), doses, auth, SilentReminders)
            model.refreshDay("2026-12-09")
            runCurrent()
            assertEquals(GUEST_UID to "2026-12-09", doses.observed.last())
            model.refreshDay("2026-12-10")
            runCurrent()
            assertEquals(GUEST_UID to "2026-12-10", doses.observed.last())
            auth.account.value = Account(uid = "alice")
            runCurrent()
            val state = (model.state.value as ResultWrapper.Success).data
            assertEquals("alice", state.uid)
            assertEquals("2026-12-10", state.day)
            assertEquals("alice" to state.day, doses.observed.last())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun retryRecoversAfterMedicationReadFailure() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val expected = Medication("m1", "Paracetamol", times = listOf(480))
            val medications = FlakyMedications(expected)
            val model = MedicationViewModel(
                BrandDictionary(emptyMap()),
                medications,
                FakeDoses(),
                FakeAuth(),
                SilentReminders,
            )
            runCurrent()
            assertEquals(ResultWrapper.Error(UiError.MEDICATION_READ_FAILED), model.state.value)

            model.retry()
            runCurrent()
            val recovered = (model.state.value as ResultWrapper.Success).data
            assertEquals(listOf(expected), recovered.list)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun accountViewModelPublishesOfflineError() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val model = AccountViewModel(AppModule.provideAuthRepository(null, null), NoOpAccountDataManager)
            model.signIn("sample@example.org", "example")
            runCurrent()
            assertEquals(ResultWrapper.Error(UiError.ACCOUNTS_UNAVAILABLE), model.result.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun deleteMedicationDismissesActiveNotifications() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val med = Medication("m1", "Paracetamol", times = listOf(480, 1200))
            val dismissed = mutableListOf<Pair<String, Int>>()
            val reminders = object : ReminderScheduler {
                override fun reschedule(userId: String, medications: List<Medication>) = Unit
                override fun dismissNotification(medicationId: String, time: Int) {
                    dismissed += medicationId to time
                }
            }
            val meds = object : MedicationRepository {
                override fun observe(userId: String) = flowOf(listOf(med))
                override suspend fun list(userId: String) = listOf(med)
                override suspend fun findById(userId: String, id: String) = med.takeIf { it.id == id }
                override suspend fun save(userId: String, medication: Medication) = Unit
                override suspend fun delete(userId: String, id: String) = Unit
            }
            val model = MedicationViewModel(
                BrandDictionary(emptyMap()),
                meds,
                FakeDoses(),
                FakeAuth(),
                reminders,
                ioDispatcher = dispatcher,
            )
            model.delete("m1")
            advanceUntilIdle()
            assertEquals(listOf("m1" to 480, "m1" to 1200), dismissed)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun isoDateAcceptsNumericKeyboardSeparators() {
        assertEquals("1948-03-12", isoDate("12/03/1948"))
        assertEquals("1948-03-12", isoDate(" 12-03-1948 "))
        assertEquals("1954-06-05", isoDate("5/6/1954"))
        assertEquals("1954-03-12", isoDate("12/03/1954"))
        assertEquals("1954-03-12", isoDate("12-03-1954"))
        assertEquals("1954-03-12", isoDate("12.03.1954"))
        assertEquals("1954-03-12", isoDate("12 03 1954"))
        assertEquals("1954-06-05", isoDate("5.6.1954"))
        assertEquals("1954-06-05", isoDate(" 5  6  1954 "))
    }

    @Test fun isoDateRejectsInvalidBirthDates() {
        assertNull(isoDate("12/03/1899"))
        assertNull(isoDate("31/02/1948"))
        assertNull(isoDate("1948-03-12"))
        assertNull(isoDate("31.02.1954"))
        assertNull(isoDate("01 01 9999"))
    }

    private class FakeAuth : AuthRepository by OfflineGuestAuthRepository() {
        override val account = MutableStateFlow(Account())
    }

    private class FakeDoses : DoseRepository {
        val observed = mutableListOf<Pair<String, String>>()
        override fun observe(userId: String, day: String): Flow<Set<String>> {
            observed += userId to day
            return flowOf(emptySet())
        }
        override suspend fun takenDoses(userId: String, day: String) = emptySet<String>()
        override suspend fun mark(userId: String, day: String, keys: Collection<String>, taken: Boolean) = Unit
        override suspend fun deleteOld(userId: String, cutoff: String) = Unit
    }

    private class FakeMedications : MedicationRepository {
        override fun observe(userId: String) = flowOf(emptyList<Medication>())
        override suspend fun list(userId: String) = emptyList<Medication>()
        override suspend fun findById(userId: String, id: String): Medication? = null
        override suspend fun save(userId: String, medication: Medication) = Unit
        override suspend fun delete(userId: String, id: String) = Unit
    }

    private class FlakyMedications(private val item: Medication) : MedicationRepository {
        private var attempts = 0
        override fun observe(userId: String): Flow<List<Medication>> = flow {
            attempts += 1
            if (attempts == 1) throw IllegalStateException("storage read failed")
            emit(listOf(item))
        }
        override suspend fun list(userId: String) = listOf(item)
        override suspend fun findById(userId: String, id: String): Medication? = item.takeIf { it.id == id }
        override suspend fun save(userId: String, medication: Medication) = Unit
        override suspend fun delete(userId: String, id: String) = Unit
    }

    private object SilentReminders : ReminderScheduler {
        override fun reschedule(userId: String, medications: List<Medication>) = Unit
        override fun dismissNotification(medicationId: String, time: Int) = Unit
    }

    private object NoOpAccountDataManager : AccountDataManager {
        override val accountDeleted = MutableSharedFlow<Unit>()
        override suspend fun deleteAllAccountData(userId: String) = ResultWrapper.Error(UiError.ACCOUNTS_UNAVAILABLE)
        override suspend fun deleteAccount(password: String) = ResultWrapper.Error(UiError.ACCOUNTS_UNAVAILABLE)
    }
}
