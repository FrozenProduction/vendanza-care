package pt.upca.vendanzacare

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.domain.CompatibilitySanitizer
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.CompatibilityMedicationInput
import pt.upca.vendanzacare.models.CompatibilityNote
import pt.upca.vendanzacare.models.CompatibilitySeverity
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.ReadingSource
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.CompatibilityChecker
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.OfflineGuestAuthRepository
import pt.upca.vendanzacare.repositories.ReminderScheduler
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.medication.MedicationViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class CompatibilityCheckerTest {

    @Test
    fun malformedNotesInvalidateTheWholeResponseEvenBeyondTheLimit() {
        val valid = """{"severity":"info","title":"Title","detail":"Detail"}"""
        val ten = List(10) { valid }.joinToString(",")
        val invalidNotes = listOf(
            "null", "42", "{}",
            """{"severity":"info","title":" ","detail":"D"}""",
            """{"severity":"info","title":"T","detail":""}""",
        )
        for (bad in invalidNotes) {
            assertNull(CompatibilitySanitizer.parseResponseJson("""{"notes":[$bad]}"""))
            assertNull(CompatibilitySanitizer.parseResponseJson("""{"notes":[$ten,$bad]}"""))
        }
    }

    @Test
    fun attentionInEleventhPlaceSurvivesTheNoteLimit() {
        val info = (1..10).joinToString(",") { """{"severity":"info","title":"$it","detail":"Info"}""" }
        val warning = """{"severity":"attention","title":"Warning","detail":"Review"}"""
        val notes = requireNotNull(CompatibilitySanitizer.parseResponseJson("""{"notes":[$info,$warning]}"""))
        assertEquals(10, notes.size)
        assertEquals("Warning", notes.first().title)
        assertEquals("9", notes.last().title)
    }

    @Test
    fun successfulCloudCheckRetainsLocalWarningsMissingFromTheResponse() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val meds = listOf(Medication("a", "Brufen"), Medication("b", "Ibuprofeno"))
            val info = CompatibilityNote(CompatibilitySeverity.INFO, "Timing", "Check timing", listOf("ibuprofeno"))
            var response = listOf(info)
            val model = MedicationViewModel(
                dictionary, StaticMeds(meds), EmptyDoses, StaticAuth(), SilentReminders,
                CompatibilityChecker { _, _ -> response }, dispatcher,
            )
            advanceUntilIdle()
            model.checkCompatibility("en", true)
            advanceUntilIdle()
            val report = (model.compatibilityState.value as ResultWrapper.Success).data
            assertEquals(ReadingSource.CLOUD_AI, report.source)
            assertEquals(CompatibilitySeverity.ATTENTION, report.notes.first().severity)
            assertEquals(listOf("Brufen", "Ibuprofeno"), report.notes.first().medications)
            assertEquals(info, report.notes.last())
            response = emptyList()
            model.checkCompatibility("en", true)
            advanceUntilIdle()
            assertEquals(report.notes.first(), (model.compatibilityState.value as ResultWrapper.Success).data.notes.single())
            val interaction = info.copy(severity = CompatibilitySeverity.ATTENTION, title = "Other interaction")
            response = listOf(interaction)
            model.checkCompatibility("en", true)
            advanceUntilIdle()
            val merged = (model.compatibilityState.value as ResultWrapper.Success).data.notes
            assertEquals(listOf(interaction, report.notes.first()), merged)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private val dictionary = BrandDictionary(
        mapOf(
            "Ben-u-ron" to listOf("paracetamol"),
            "Brufen" to listOf("ibuprofeno"),
        ),
    )

    @Test
    fun parsesCloudCompatibilityJsonCleanlyAndRejectsMalformedJson() {
        val raw = """
            {
              "notes": [
                {
                  "severity": "attention",
                  "title": "Poss\u00edvel sobreposi\u00e7\u00e3o de AINE",
                  "detail": "Ibuprofeno e \u00c1cido Acetilsalic\u00edlico pertencem ao mesmo grupo. Confirme com o m\u00e9dico.",
                  "medications": ["Ibuprofeno", "\u00c1cido Acetilsalic\u00edlico"]
                },
                {
                  "severity": "info",
                  "title": "Hor\u00e1rio da Levotiroxina",
                  "detail": "Costuma ser tomada em jejum e separada de suplementos de c\u00e1lcio ou ferro.",
                  "medications": ["Levotiroxina", "C\u00e1lcio"]
                }
              ]
            }
        """.trimIndent()

        val notes = CompatibilitySanitizer.parseResponseJson(raw)
        assertNotNull(notes)
        assertEquals(2, notes!!.size)
        assertEquals(CompatibilitySeverity.ATTENTION, notes[0].severity)
        assertEquals("Possível sobreposição de AINE", notes[0].title)
        assertEquals(listOf("Ibuprofeno", "Ácido Acetilsalicílico"), notes[0].medications)
        assertEquals(CompatibilitySeverity.INFO, notes[1].severity)

        assertEquals(emptyList<CompatibilityNote>(), CompatibilitySanitizer.parseResponseJson("""{"notes": []}"""))
        assertNull(CompatibilitySanitizer.parseResponseJson("not json"))
        assertNull(CompatibilitySanitizer.parseResponseJson("""{"other": []}"""))
    }

    @Test
    fun sanitizerExcludesExpiredMedicationsPersonalNotesAndAllPii() {
        val meds = listOf(
            Medication(
                id = "uid-secret-123",
                name = "Eutirox",
                activeIngredient = "levotiroxina sódica",
                strength = "50 mcg",
                form = "comprimidos",
                times = listOf(480),
                note = "Maria Silva 1948-03-12 NIF 123456789 maria@example.com",
                photo = "content://local/fotos/uid-secret-123/box.jpg",
            ),
            Medication(
                id = "med-2",
                name = "Calcichew",
                activeIngredient = "carbonato de cálcio",
                strength = "500 mg",
                form = "comprimidos",
                times = listOf(480),
                note = "Tomar em casa da filha Ana",
            ),
            Medication(
                id = "expired-3",
                name = "Amoxicilina",
                activeIngredient = "amoxicilina",
                endDate = "2026-12-20",
            ),
        )

        val safeInputs = CompatibilitySanitizer.toSafeInputs(meds, today = "2026-12-25")
        assertEquals(2, safeInputs.size)
        assertEquals("levotiroxina sódica", safeInputs[0].label)
        assertEquals("carbonato de cálcio", safeInputs[1].label)

        val prompt = CompatibilitySanitizer.buildSafeUserPrompt(safeInputs, language = "pt")
        assertTrue(prompt.contains("levotiroxina sódica"))
        assertTrue(prompt.contains("50 mcg"))
        assertTrue(prompt.contains("08:00"))
        assertFalse(prompt.contains("Maria Silva"))
        assertFalse(prompt.contains("1948-03-12"))
        assertFalse(prompt.contains("maria@example.com"))
        assertFalse(prompt.contains("123456789"))
        assertFalse(prompt.contains("uid-secret-123"))
        assertFalse(prompt.contains("box.jpg"))
        assertFalse(prompt.contains("filha Ana"))
        assertFalse(prompt.contains("amoxicilina"))
    }

    @Test
    fun viewModelUsesCloudCheckerWhenEnabledAndFallsBackOfflineWhenDisabledOrFailing() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val meds = listOf(
                Medication("m1", "Ben-u-ron 500 mg", activeIngredient = "paracetamol", times = listOf(480)),
                Medication("m2", "Paracetamol Generis 1 g", activeIngredient = "paracetamol", times = listOf(1200)),
            )
            var capturedInputs: List<CompatibilityMedicationInput>? = null
            val cloudNote = CompatibilityNote(
                severity = CompatibilitySeverity.ATTENTION,
                title = "Princípio ativo repetido",
                detail = "Confirme com o farmacêutico.",
                medications = listOf("paracetamol"),
            )

            // 1. Cloud AI enabled & succeeding -> returns CLOUD_AI report.
            val cloudModel = MedicationViewModel(
                dictionary = dictionary,
                medications = StaticMeds(meds),
                doses = EmptyDoses,
                auth = StaticAuth(),
                reminders = SilentReminders,
                compatibilityChecker = CompatibilityChecker { inputs, _ ->
                    capturedInputs = inputs
                    listOf(cloudNote)
                },
                ioDispatcher = dispatcher,
            )
            cloudModel.refreshDay("2026-12-25")
            advanceUntilIdle()
            cloudModel.checkCompatibility(language = "pt", allowCloudAi = true)
            advanceUntilIdle()

            val cloudResult = cloudModel.compatibilityState.value as ResultWrapper.Success
            assertEquals(ReadingSource.CLOUD_AI, cloudResult.data.source)
            assertEquals(listOf(cloudNote), cloudResult.data.notes)
            assertEquals(2, capturedInputs?.size)

            // 2. Cloud AI disabled -> zero cloud calls, falls back to local overlaps (ON_DEVICE_OCR).
            var cloudCalls = 0
            val offlineModel = MedicationViewModel(
                dictionary = dictionary,
                medications = StaticMeds(meds),
                doses = EmptyDoses,
                auth = StaticAuth(),
                reminders = SilentReminders,
                compatibilityChecker = CompatibilityChecker { _, _ ->
                    cloudCalls++
                    emptyList()
                },
                ioDispatcher = dispatcher,
            )
            offlineModel.refreshDay("2026-12-25")
            advanceUntilIdle()
            offlineModel.checkCompatibility(language = "pt", allowCloudAi = false)
            advanceUntilIdle()

            assertEquals(0, cloudCalls)
            val offlineResult = offlineModel.compatibilityState.value as ResultWrapper.Success
            assertEquals(ReadingSource.ON_DEVICE_OCR, offlineResult.data.source)
            assertEquals(1, offlineResult.data.notes.size)
            assertEquals(CompatibilitySeverity.ATTENTION, offlineResult.data.notes.single().severity)

            // 3. Cloud AI fails -> falls back cleanly to local overlaps.
            val errorModel = MedicationViewModel(
                dictionary = dictionary,
                medications = StaticMeds(meds),
                doses = EmptyDoses,
                auth = StaticAuth(),
                reminders = SilentReminders,
                compatibilityChecker = CompatibilityChecker { _, _ -> throw RuntimeException("Offline") },
                ioDispatcher = dispatcher,
            )
            errorModel.refreshDay("2026-12-25")
            advanceUntilIdle()
            errorModel.checkCompatibility(language = "en", allowCloudAi = true)
            advanceUntilIdle()

            val fallbackResult = errorModel.compatibilityState.value as ResultWrapper.Success
            assertEquals(ReadingSource.ON_DEVICE_OCR, fallbackResult.data.source)
            assertEquals(1, fallbackResult.data.notes.size)
            assertTrue(fallbackResult.data.notes.single().title.contains("duplicate", ignoreCase = true))
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class StaticAuth : AuthRepository by OfflineGuestAuthRepository() {
        override val account = MutableStateFlow(Account())
    }

    private class StaticMeds(private val list: List<Medication>) : MedicationRepository {
        override fun observe(userId: String) = flowOf(list)
        override suspend fun list(userId: String) = list
        override suspend fun findById(userId: String, id: String) = list.firstOrNull { it.id == id }
        override suspend fun save(userId: String, medication: Medication) = Unit
        override suspend fun delete(userId: String, id: String) = Unit
    }

    private object EmptyDoses : DoseRepository {
        override fun observe(userId: String, day: String) = flowOf(emptySet<String>())
        override suspend fun takenDoses(userId: String, day: String) = emptySet<String>()
        override suspend fun mark(userId: String, day: String, keys: Collection<String>, taken: Boolean) = Unit
        override suspend fun deleteOld(userId: String, cutoff: String) = Unit
    }

    private object SilentReminders : ReminderScheduler {
        override fun reschedule(userId: String, medications: List<Medication>) = Unit
        override fun dismissNotification(medicationId: String, time: Int) = Unit
    }
}
