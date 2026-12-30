package pt.upca.vendanzacare

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.models.ExtractedField
import pt.upca.vendanzacare.models.OcrExtraction
import pt.upca.vendanzacare.models.OcrLine
import pt.upca.vendanzacare.models.ReadingSource
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.CloudMedicationReader
import pt.upca.vendanzacare.repositories.OcrReader
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.services.ocr.FirebaseGeminiBoxReader
import pt.upca.vendanzacare.ui.medication.detail.MedicationDraft
import pt.upca.vendanzacare.ui.medication.detail.OcrReaderViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class OcrReaderViewModelTest {

    private val dictionary = BrandDictionary(
        mapOf(
            "Ben-u-ron" to listOf("paracetamol"),
            "Brufen" to listOf("ibuprofeno"),
        ),
    )

    @Test
    fun cloudAiSuccessSkipsOnDeviceOcr() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var localCalls = 0
            val expected = OcrExtraction(
                brand = ExtractedField("Ben-u-ron", 0.95),
                ingredient = ExtractedField("paracetamol", 0.95),
                strength = ExtractedField("500 mg", 0.95),
                form = ExtractedField("comprimidos", 0.95),
                dose = ExtractedField("1 comprimido", 0.95),
                suggestedTimes = listOf(480, 1200),
                note = ExtractedField("após as refeições", 0.95),
            )
            val model = OcrReaderViewModel(
                reader = OcrReader {
                    localCalls += 1
                    emptyList()
                },
                cloudReader = CloudMedicationReader { expected },
                dictionary = dictionary,
                ioDispatcher = dispatcher,
            )

            model.read("content://test/foto-1.jpg", allowCloudAi = true)
            advanceUntilIdle()

            val result = model.state.value as ResultWrapper.Success
            assertEquals(ReadingSource.CLOUD_AI, result.data.source)
            assertFalse(result.data.empty)
            assertEquals(expected, result.data.extraction)
            assertEquals(0, localCalls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun cloudAiFailureOrTimeoutFallsBackToMlKit() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var localCalls = 0
            val model = OcrReaderViewModel(
                reader = OcrReader {
                    localCalls += 1
                    listOf(
                        OcrLine("Brufen 400 mg comprimidos", 0.98),
                        OcrLine("Tomar 1 comprimido ao jantar", 0.95),
                    )
                },
                cloudReader = CloudMedicationReader { throw RuntimeException("HTTP 429 / offline") },
                dictionary = dictionary,
                ioDispatcher = dispatcher,
            )

            model.read("content://test/foto-2.jpg", allowCloudAi = true)
            advanceUntilIdle()

            val result = model.state.value as ResultWrapper.Success
            assertEquals(ReadingSource.ON_DEVICE_OCR, result.data.source)
            assertFalse(result.data.empty)
            assertEquals("Brufen", result.data.extraction.brand.text)
            assertEquals("ibuprofeno", result.data.extraction.ingredient.text)
            assertEquals("400 mg", result.data.extraction.strength.text)
            assertEquals("1 comprimido", result.data.extraction.dose.text)
            assertEquals(listOf(20 * 60), result.data.extraction.suggestedTimes)
            assertEquals(1, localCalls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun cloudAiTimeoutFallsBackToMlKit() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val model = OcrReaderViewModel(
                reader = OcrReader { listOf(OcrLine("Ben-u-ron 500 mg comprimidos", 0.99)) },
                cloudReader = CloudMedicationReader {
                    withTimeout(100L) {
                        delay(5_000L)
                        OcrExtraction()
                    }
                },
                dictionary = dictionary,
                ioDispatcher = dispatcher,
            )

            model.read("content://test/foto-timeout.jpg", allowCloudAi = true)
            advanceUntilIdle()

            val result = model.state.value as ResultWrapper.Success
            assertEquals(ReadingSource.ON_DEVICE_OCR, result.data.source)
            assertEquals("Ben-u-ron", result.data.extraction.brand.text)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun cloudAiEmptyResultFallsBackToMlKit() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val model = OcrReaderViewModel(
                reader = OcrReader { listOf(OcrLine("Ben-u-ron 500 mg comprimidos", 0.99)) },
                cloudReader = CloudMedicationReader { null },
                dictionary = dictionary,
                ioDispatcher = dispatcher,
            )

            model.read("content://test/foto-3.jpg", allowCloudAi = true)
            advanceUntilIdle()

            val result = model.state.value as ResultWrapper.Success
            assertEquals(ReadingSource.ON_DEVICE_OCR, result.data.source)
            assertFalse(result.data.empty)
            assertEquals("Ben-u-ron", result.data.extraction.brand.text)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun cloudAiDisabledUsesOnDeviceOcrOnly() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var cloudCalls = 0
            val model = OcrReaderViewModel(
                reader = OcrReader { listOf(OcrLine("Ben-u-ron 500 mg comprimidos", 0.99)) },
                cloudReader = CloudMedicationReader {
                    cloudCalls += 1
                    OcrExtraction(brand = ExtractedField("ShouldNotBeCalled", 1.0))
                },
                dictionary = dictionary,
                ioDispatcher = dispatcher,
            )

            model.read("content://test/foto-4.jpg", allowCloudAi = false)
            advanceUntilIdle()

            val result = model.state.value as ResultWrapper.Success
            assertEquals(ReadingSource.ON_DEVICE_OCR, result.data.source)
            assertEquals("Ben-u-ron", result.data.extraction.brand.text)
            assertEquals(0, cloudCalls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun bothCloudAndLocalFailureEmitsOcrFailed() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val model = OcrReaderViewModel(
                reader = OcrReader { throw IllegalStateException("ML Kit failed") },
                cloudReader = CloudMedicationReader { throw RuntimeException("Network unavailable") },
                dictionary = dictionary,
                ioDispatcher = dispatcher,
            )

            model.read("content://test/foto-5.jpg", allowCloudAi = true)
            advanceUntilIdle()

            assertEquals(ResultWrapper.Error(UiError.OCR_FAILED), model.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun emptyScanPreservesManuallyTypedFields() {
        val typed = MedicationDraft(
            name = "Aspirina",
            ingredient = "ácido acetilsalicílico",
            strength = "100 mg",
            form = "comprimidos",
            dose = "1 comprimido",
            times = listOf(13 * 60),
            note = "após o almoço",
            suggestedTimesApplied = false,
        )

        val merged = typed.applyExtraction(OcrExtraction())
        assertEquals(typed, merged)
    }

    @Test
    fun suggestedScheduleAppliesOnlyWhenUserHasNoTimesAndFiltersInvalidMinutes() {
        val initial = MedicationDraft(note = "manual note")
        val extraction = OcrExtraction(
            brand = ExtractedField("Ben-u-ron", 0.95),
            ingredient = ExtractedField("paracetamol", 0.95),
            strength = ExtractedField("500 mg", 0.95),
            suggestedTimes = listOf(1200, -5, 480, 1440, 480),
        )

        val firstMerge = initial.applyExtraction(extraction)
        assertEquals("Ben-u-ron", firstMerge.name)
        assertEquals("paracetamol", firstMerge.ingredient)
        assertEquals("500 mg", firstMerge.strength)
        assertEquals("manual note", firstMerge.note)
        assertEquals(listOf(480, 1200), firstMerge.times)
        assertTrue(firstMerge.suggestedTimesApplied)

        // A new scan of the same medicine keeps the user's schedule.
        val existingSchedule = MedicationDraft(name = "BEN-U-RON", times = listOf(13 * 60))
        val secondMerge = existingSchedule.applyExtraction(extraction)
        assertEquals(listOf(13 * 60), secondMerge.times)
        assertFalse(secondMerge.suggestedTimesApplied)
    }

    @Test
    fun rejectsPortugueseGenericManufacturerLogoAloneAsBrand() {
        for (lab in listOf("Zentiva", "Generis", "Ciclum MG", "Mylan", "Ratiopharm", "Teva", "Bluepharma", "Sandoz", "KRKA", "Alter", "Farmoz", "Labesfal", "Tolife", "Basi", "Aurovitas")) {
            assertEquals("Expected empty brand for lab-only '$lab'", "", FirebaseGeminiBoxReader.sanitizeGenericBrand(lab))
        }
        // Combined ingredient + lab names and commercial brands stay intact.
        assertEquals("Paracetamol Zentiva", FirebaseGeminiBoxReader.sanitizeGenericBrand("Paracetamol Zentiva"))
        assertEquals("Ben-u-ron", FirebaseGeminiBoxReader.sanitizeGenericBrand("Ben-u-ron"))
        assertEquals("", FirebaseGeminiBoxReader.sanitizeGenericBrand(""))
    }

    @Test
    fun appliesPrintedDurationDaysWithoutOverwritingExistingEndDate() {
        assertEquals(7, FirebaseGeminiBoxReader.normalizeDurationDays(7))
        assertEquals(null, FirebaseGeminiBoxReader.normalizeDurationDays(0))
        assertEquals(null, FirebaseGeminiBoxReader.normalizeDurationDays(-3))
        assertEquals(null, FirebaseGeminiBoxReader.normalizeDurationDays(400))

        val extraction = OcrExtraction(
            ingredient = ExtractedField("amoxicilina", 0.95),
            durationDays = 7,
        )
        val merged = MedicationDraft().applyExtraction(extraction, today = "2026-12-24")
        assertEquals("amoxicilina", merged.name)
        assertEquals("2026-12-30", merged.endDate)
        assertTrue(merged.suggestedEndDateApplied)

        val kept = MedicationDraft(endDate = "2027-01-15").applyExtraction(extraction, today = "2026-12-24")
        assertEquals("2027-01-15", kept.endDate)
        assertFalse(kept.suggestedEndDateApplied)
    }

    @Test
    fun singleDayTreatmentEndsToday() {
        val scan = OcrExtraction(brand = ExtractedField("Brufen", 1.0), durationDays = 1)
        assertEquals("2026-12-24", MedicationDraft().applyExtraction(scan, "2026-12-24").endDate)
    }

    @Test
    fun brandOnlyScanDoesNotInheritAnUnrelatedIngredientOnlyDraft() {
        val draft = MedicationDraft(ingredient = "ibuprofeno", dose = "1 tablet", times = listOf(480))
        val scan = OcrExtraction(brand = ExtractedField("Ben-u-ron", 1.0))
        assertEquals(MedicationDraft(name = "Ben-u-ron"), draft.applyExtraction(scan))
    }

    @Test
    fun differentBrandOrIngredientClearsThePreviousRegimenBeforeMerging() {
        val draft = MedicationDraft(
            name = "Brufen", ingredient = "ibuprofeno", strength = "400 mg", form = "tablet",
            dose = "1", times = listOf(480), endDate = "2026-12-31", note = "old note",
            suggestedTimesApplied = true, suggestedEndDateApplied = true,
        )
        val brand = OcrExtraction(brand = ExtractedField("Ben-u-ron", 1.0))
        assertEquals(MedicationDraft(name = "Ben-u-ron"), draft.applyExtraction(brand))
        val ingredient = OcrExtraction(
            ingredient = ExtractedField("paracetamol", 1.0), suggestedTimes = listOf(540), durationDays = 1,
        )
        assertEquals(
            MedicationDraft(
                name = "paracetamol", ingredient = "paracetamol", times = listOf(540), endDate = "2026-12-25",
                suggestedTimesApplied = true, suggestedEndDateApplied = true,
            ),
            draft.applyExtraction(ingredient, "2026-12-25"),
        )
        val same = OcrExtraction(ingredient = ExtractedField(" IBUPROFENO ", 1.0))
        assertEquals(draft.times, draft.applyExtraction(same).times)
    }
}
