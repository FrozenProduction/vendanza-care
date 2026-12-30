package pt.upca.vendanzacare

import com.google.gson.JsonParser
import java.io.File
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication

/** JVM tests for scheduling, ingredient matching, date formatting and contact numbers. */
class MedicationRulesTest {
    @Test
    fun tomorrowSkipsExpiredTreatmentsWithoutHidingTodaysFinalDose() {
        val last = Medication("a", "Last", times = listOf(480), endDate = "2026-12-25")
        val ongoing = Medication("b", "Ongoing", times = listOf(600))
        val tomorrow = "2026-12-26"
        assertEquals(last, MedicationRules.nextDose(listOf(last), 480, tomorrowIso = tomorrow)?.medication)
        assertNull(MedicationRules.nextDose(listOf(last), 481, tomorrowIso = tomorrow))
        val next = MedicationRules.nextDose(listOf(last, ongoing), 601, tomorrowIso = tomorrow)
        assertEquals(ongoing, next?.medication)
        assertEquals(true, next?.tomorrow)
        assertEquals(last, MedicationRules.nextDose(listOf(last), 481)?.medication)
    }

    @Test
    fun dayLabelUsesTheDeviceTimeZoneByDefault() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            assertEquals(MedicationRules.todayLabel(0L, "en-GB", "America/Los_Angeles"), MedicationRules.todayLabel(0L, "en-GB"))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun overlapsIncludeJoinedIngredientsAndMissingBrandComponents() {
        val metformin = Medication("a", "Metformina")
        val combo = Medication("b", "Janumet", activeIngredient = "sitagliptina")
        val brands = BrandDictionary(mapOf("Janumet" to listOf("sitagliptina", "metformina")))
        val manual = combo.copy(name = "Other", activeIngredient = "sitagliptina e metformina")
        for (med in listOf(manual, combo)) {
            assertEquals("metformina", MedicationRules.findOverlaps(listOf(metformin, med), brands).single().displayIngredient)
        }
        assertTrue(MedicationRules.findOverlaps(listOf(metformin, combo.copy(name = "Other")), brands).isEmpty())
    }

    private val dictionary = BrandDictionary(
        JsonParser.parseString(File("src/main/assets/medicamentos_pt.json").readText()).asJsonObject.entrySet()
            .associate { (brand, ingredients) -> brand to ingredients.asJsonArray.map { it.asString } },
    )

    @Test
    fun parsesClockFormats() {
        assertEquals(480, MedicationRules.parseTime("8"))
        assertEquals(480, MedicationRules.parseTime("08:00"))
        assertEquals(510, MedicationRules.parseTime("8h30"))
        assertEquals(870, MedicationRules.parseTime("14.30"))
        assertEquals(480, MedicationRules.parseTime("0800"))
        assertEquals(0, MedicationRules.parseTime("0:00"))
        assertNull(MedicationRules.parseTime("24:00"))
        assertNull(MedicationRules.parseTime("8:75"))
        assertNull(MedicationRules.parseTime("tomar"))
        assertNull(MedicationRules.parseTime(""))
    }

    @Test
    fun parsesTimeListsAndReportsInvalidEntries() {
        val parsed = MedicationRules.parseTimes("08:00, 14:00, 20:00")
        assertEquals(listOf(480, 840, 1200), parsed.times)
        assertTrue(parsed.allValid)

        val withError = MedicationRules.parseTimes("08:00, tomar, 20:00")
        assertEquals(listOf(480, 1200), withError.times)
        assertEquals(listOf("tomar"), withError.invalid)

        assertEquals(emptyList<Int>(), MedicationRules.parseTimes("").times)
    }

    @Test
    fun sortsUniqueTimes() {
        assertEquals(listOf(480, 1200), MedicationRules.parseTimes("20:00 08:00 08:00").times)
    }

    @Test
    fun keepsAtMostTwentyFourDistinctValidTimesInChronologicalOrder() {
        val minutes = listOf(-1, 1440, 0, 0) + (25 downTo 0)
        val expected = (0 until 24).toList()
        assertEquals(expected, MedicationRules.validMinutes(minutes))
        val input = (25 downTo 0).joinToString(" ") { MedicationRules.formatTime(it) }
        assertEquals(expected, MedicationRules.parseTimes(input).times)
    }

    @Test
    fun nextDoseFollowsClock() {
        val medications = listOf(
            Medication(id = "a", name = "Paracetamol", dose = "1 comprimido", times = listOf(480, 1200)),
        )

        val before = MedicationRules.nextDose(medications, 7 * 60)
        assertEquals(480, before?.time)
        assertEquals(false, before?.tomorrow)

        val onTime = MedicationRules.nextDose(medications, 8 * 60)
        assertEquals(480, onTime?.time)

        val after = MedicationRules.nextDose(medications, 9 * 60)
        assertEquals(1200, after?.time)

        val tomorrow = MedicationRules.nextDose(medications, 21 * 60)
        assertEquals(480, tomorrow?.time)
        assertEquals(true, tomorrow?.tomorrow)
    }

    @Test
    fun emptyListHasNoNextDose() {
        assertNull(MedicationRules.nextDose(emptyList(), 600))
        assertNull(MedicationRules.nextDose(listOf(Medication(id = "a", name = "X")), 600))
    }

    @Test
    fun wrapsMinutesUntilTomorrow() {
        assertEquals(60, MedicationRules.minutesUntil(7 * 60, 8 * 60))
        assertEquals(0, MedicationRules.minutesUntil(8 * 60, 8 * 60))
        assertEquals(11 * 60, MedicationRules.minutesUntil(21 * 60, 8 * 60))
    }

    @Test
    fun detectsSharedIngredient() {
        val equalIngredients = listOf(
            Medication(id = "a", name = "Metformina 500 mg", times = listOf(480)),
            Medication(id = "b", name = "metformina", times = listOf(1200)),
        )
        assertEquals(1, MedicationRules.findOverlaps(equalIngredients, dictionary).size)

        val differentIngredients = listOf(
            Medication(id = "a", name = "Paracetamol"),
            Medication(id = "b", name = "Ibuprofeno"),
        )
        assertEquals(0, MedicationRules.findOverlaps(differentIngredients, dictionary).size)

        val combination = listOf(
            Medication(id = "a", name = "Metformina + Sitagliptina"),
            Medication(id = "b", name = "Sitagliptina 100 mg"),
        )
        assertEquals(1, MedicationRules.findOverlaps(combination, dictionary).size)
    }

    @Test
    fun detectsDuplicateMedication() {
        val repeated = listOf(
            Medication(id = "a", name = "Paracetamol"),
            Medication(id = "b", name = "Paracetamol"),
        )
        assertEquals(1, MedicationRules.findOverlaps(repeated, dictionary).size)
    }

    @Test
    fun matchesBrandToIngredient() {
        // A brand and its generic ingredient can describe the same medication.
        val list = listOf(
            Medication(id = "a", name = "Paracetamol 1g", times = listOf(480)),
            Medication(id = "b", name = "Ben-u-ron 500 mg", times = listOf(480)),
        )
        val warnings = MedicationRules.findOverlaps(list, dictionary)
        assertEquals(1, warnings.size)
        assertEquals("paracetamol", warnings.single().ingredient)

        // Brand matching ignores case and punctuation.
        assertEquals(listOf("paracetamol"), MedicationRules.activeIngredients("ben u ron", dictionary))
        assertEquals(listOf("paracetamol"), MedicationRules.activeIngredients("BENURON 1 g", dictionary))
    }

    @Test
    fun checksEachCombinationIngredient() {
        val list = listOf(
            Medication(id = "a", name = "Janumet"),
            Medication(id = "b", name = "Metformina 850 mg"),
        )
        assertEquals("metformina", MedicationRules.findOverlaps(list, dictionary).single().ingredient)
    }

    @Test
    fun distinguishesSimilarNames() {
        val acids = listOf(
            Medication(id = "a", name = "Ácido fólico 5 mg"),
            Medication(id = "b", name = "Ácido acetilsalicílico 100 mg"),
        )
        assertEquals(0, MedicationRules.findOverlaps(acids, dictionary).size)

        val vitamins = listOf(
            Medication(id = "a", name = "Vitamina D"),
            Medication(id = "b", name = "Vitamina B12"),
        )
        assertEquals(0, MedicationRules.findOverlaps(vitamins, dictionary).size)
    }

    @Test
    fun recognizesAspirinAlias() {
        val list = listOf(
            Medication(id = "a", name = "Aspirina"),
            Medication(id = "b", name = "Ácido acetilsalicílico 100 mg"),
        )
        val notice = MedicationRules.findOverlaps(list, dictionary).single()
        assertEquals("acido acetilsalicilico", notice.ingredient)
        assertEquals("ácido acetilsalicílico", notice.displayIngredient)
    }

    @Test
    fun ignoresLaboratoryAndSalt() {
        val list = listOf(
            Medication(id = "a", name = "Metformina Generis 1000 mg"),
            Medication(id = "b", name = "Cloridrato de metformina 850 mg"),
        )
        assertEquals("metformina", MedicationRules.findOverlaps(list, dictionary).single().ingredient)

        val twoGenericLabs = listOf(
            Medication(id = "g1", name = "Atorvastatina Zentiva 20 mg"),
            Medication(id = "g2", name = "Atorvastatina Generis 20 mg"),
        )
        assertEquals("atorvastatina", MedicationRules.findOverlaps(twoGenericLabs, dictionary).single().ingredient)

        val viaActiveIngredientField = listOf(
            Medication(id = "f1", name = "Comprimido manhã", activeIngredient = "paracetamol"),
            Medication(id = "f2", name = "Comprimido noite", activeIngredient = "paracetamol"),
        )
        assertEquals("paracetamol", MedicationRules.findOverlaps(viaActiveIngredientField, dictionary).single().ingredient)
    }

    @Test
    fun includesNameDoseAndTime() {
        val text = MedicationRules.listText(
            listOf(Medication(id = "a", name = "Paracetamol", dose = "1 comprimido", times = listOf(480, 1200))),
        )
        assertTrue(text.contains("Paracetamol"))
        assertTrue(text.contains("1 comprimido"))
        assertTrue(text.contains("08:00"))
        assertTrue(text.contains("20:00"))
        assertEquals("", MedicationRules.listText(emptyList()))
    }

    @Test
    fun formatsTwoDigitTimes() {
        assertEquals("00:00", MedicationRules.formatTime(0))
        assertEquals("08:05", MedicationRules.formatTime(485))
        assertEquals("23:59", MedicationRules.formatTime(1439))
    }

    @Test
    fun formatsIsoDate() {
        assertEquals("12/03/1948", MedicationRules.formatDate("1948-03-12"))
        assertEquals("01/01/2026", MedicationRules.formatDate("2026-01-01"))
        // Single-digit months are accepted.
        assertEquals("12/03/1948", MedicationRules.formatDate("1948-3-12"))
        // Impossible dates must remain unchanged.
        assertEquals("1948-13-45", MedicationRules.formatDate("1948-13-45"))
        assertEquals("", MedicationRules.formatDate(""))
    }

    @Test
    fun includesAvailableIdentifiers() {
        val meds = listOf(Medication(id = "a", name = "Paracetamol", times = listOf(480)))
        val text = MedicationRules.listText(meds, heading = "A minha medicação\nMaria · 12/03/1948")
        assertTrue(text.startsWith("A minha medicação"))
        assertTrue(text.contains("Maria · 12/03/1948"))
        assertTrue(text.contains("Paracetamol"))
    }

    private val morningAndEvening = listOf(
        Medication(id = "a", name = "Paracetamol", times = listOf(480, 1200)),
        Medication(id = "b", name = "Metformina", times = listOf(480)),
    )

    @Test
    fun skipsTakenDoses() {
        val takenDoses = setOf(MedicationRules.doseKey("a", 480), MedicationRules.doseKey("b", 480))
        assertEquals(1200, MedicationRules.nextDose(morningAndEvening, 7 * 60, takenDoses)?.time)
        // Today's marks do not apply to tomorrow's schedule.
        val tomorrow = MedicationRules.nextDose(morningAndEvening, 21 * 60, takenDoses)
        assertEquals(480, tomorrow?.time)
        assertEquals(true, tomorrow?.tomorrow)
    }

    @Test
    fun findsRecentUnmarkedDoses() {
        val noneTaken = MedicationRules.missedDose(morningAndEvening, 8 * 60 + 20, emptySet())
        assertEquals(480, noneTaken?.first)
        assertEquals(listOf("a", "b"), noneTaken?.second?.map { it.id })

        // Only the unmarked dose should remain.
        val oneTaken = MedicationRules.missedDose(morningAndEvening, 8 * 60 + 20, setOf(MedicationRules.doseKey("a", 480)))
        assertEquals(listOf("b"), oneTaken?.second?.map { it.id })

        val both = setOf(MedicationRules.doseKey("a", 480), MedicationRules.doseKey("b", 480))
        assertNull(MedicationRules.missedDose(morningAndEvening, 8 * 60 + 20, both))

        // Ignore future doses and doses outside the lookback window.
        assertNull(MedicationRules.missedDose(morningAndEvening, 7 * 60 + 59, emptySet()))
        assertNull(MedicationRules.missedDose(morningAndEvening, 8 * 60 + MedicationRules.MISSED_DOSE_WINDOW + 1, emptySet()))
    }

    @Test
    fun assignsLateAlarmToPreviousDay() {
        assertEquals(0, MedicationRules.alarmDayOffset(8 * 60 + 3, 8 * 60))
        assertEquals(0, MedicationRules.alarmDayOffset(8 * 60, 8 * 60))
        assertEquals(-1, MedicationRules.alarmDayOffset(5, 23 * 60 + 55))
    }

    @Test
    fun validatesPhoneNumbers() {
        assertEquals("253000000", MedicationRules.dialableNumber(" 253 000 000 "))
        assertEquals("+351253000000", MedicationRules.dialableNumber("+351 253-000-000"))
        assertEquals("112", MedicationRules.dialableNumber("1+12"))
        assertTrue(MedicationRules.isValidNumber("112"))
        assertTrue(!MedicationRules.isValidNumber("12"))
        assertTrue(!MedicationRules.isValidNumber("bombeiros"))
    }

    @Test
    fun formatsTodayLabelForPortugueseAndEnglish() {
        val millis = 1798045200000L // 2026-12-23 UTC
        val pt = MedicationRules.todayLabel(millis, locale = "pt-PT")
        val en = MedicationRules.todayLabel(millis, locale = "en-GB")
        assertTrue("Expected Portuguese date connector in: $pt", pt.contains(" de "))
        assertTrue("Expected no Portuguese connector in English date: $en", !en.contains(" de "))
        assertTrue("Expected December in English date: $en", en.contains("December"))
    }

    @Test
    fun generatesIntervalTimesFromFirstDose() {
        assertEquals(listOf(0, 480, 960), MedicationRules.generateIntervalTimes(480, 8))
        assertEquals(listOf(480, 1200), MedicationRules.generateIntervalTimes(480, 12))
        assertEquals(listOf(120, 480, 840, 1200), MedicationRules.generateIntervalTimes(480, 6))
        assertEquals(listOf(480), MedicationRules.generateIntervalTimes(480, 24))
        // Half-hour start wraps cleanly across midnight.
        assertEquals(listOf(30, 510, 990), MedicationRules.generateIntervalTimes(510, 8))
        // Unsupported intervals and out-of-range starts return empty.
        assertEquals(emptyList<Int>(), MedicationRules.generateIntervalTimes(480, 0))
        assertEquals(emptyList<Int>(), MedicationRules.generateIntervalTimes(480, 5))
        assertEquals(emptyList<Int>(), MedicationRules.generateIntervalTimes(480, 25))
        assertEquals(emptyList<Int>(), MedicationRules.generateIntervalTimes(-1, 8))
        assertEquals(emptyList<Int>(), MedicationRules.generateIntervalTimes(1440, 8))
    }

    @Test
    fun addsDaysAndValidatesIsoDates() {
        assertTrue(MedicationRules.isValidIsoDate("2026-12-24"))
        assertTrue(MedicationRules.isValidIsoDate("2028-02-29")) // leap year
        assertFalse(MedicationRules.isValidIsoDate("2026-02-29")) // non-leap year
        assertFalse(MedicationRules.isValidIsoDate("2026-13-01"))
        assertFalse(MedicationRules.isValidIsoDate("24/12/2026"))
        assertFalse(MedicationRules.isValidIsoDate(""))

        assertEquals("2026-12-31", MedicationRules.addDays("2026-12-24", 7))
        assertEquals("2027-01-03", MedicationRules.addDays("2026-12-24", 10))
        assertEquals("2026-12-10", MedicationRules.addDays("2026-12-24", -14))
        assertEquals("2028-03-01", MedicationRules.addDays("2028-02-28", 2))
        assertEquals("", MedicationRules.addDays("invalid", 7))
    }

    @Test
    fun evaluatesTreatmentEndDateActiveExpiredAndRecentlyFinished() {
        val continuous = Medication(id = "c", name = "Metformina")
        val endsToday = Medication(id = "t", name = "Amoxicilina", endDate = "2026-12-24")
        val endedYesterday = Medication(id = "y", name = "Azitromicina", endDate = "2026-12-23")
        val ended14DaysAgo = Medication(id = "d14", name = "Cefuroxima", endDate = "2026-12-10")
        val ended15DaysAgo = Medication(id = "d15", name = "Doxiciclina", endDate = "2026-12-09")

        val today = "2026-12-24"
        assertTrue(MedicationRules.isActive(continuous, today))
        assertFalse(MedicationRules.isExpired(continuous, today))
        assertFalse(MedicationRules.isRecentlyFinished(continuous, today))

        // Inclusive endDate: active on the end date itself.
        assertTrue(MedicationRules.isActive(endsToday, today))
        assertFalse(MedicationRules.isExpired(endsToday, today))
        assertFalse(MedicationRules.isRecentlyFinished(endsToday, today))

        // Expired starting the day after endDate.
        assertFalse(MedicationRules.isActive(endedYesterday, today))
        assertTrue(MedicationRules.isExpired(endedYesterday, today))
        assertTrue(MedicationRules.isRecentlyFinished(endedYesterday, today))

        // Boundary of 14-day recently finished window.
        assertTrue(MedicationRules.isExpired(ended14DaysAgo, today))
        assertTrue(MedicationRules.isRecentlyFinished(ended14DaysAgo, today, withinDays = 14))
        assertTrue(MedicationRules.isExpired(ended15DaysAgo, today))
        assertFalse(MedicationRules.isRecentlyFinished(ended15DaysAgo, today, withinDays = 14))
    }

    @Test
    fun formatsStylizedAllLowercaseBrandLogosWithoutAlteringMixedCaseBrands() {
        assertEquals("Venopress", MedicationRules.formatBrandCasing("venopress"))
        assertEquals("Ben-u-ron", MedicationRules.formatBrandCasing("  ben-u-ron  "))
        assertEquals("Ácido fólico", MedicationRules.formatBrandCasing("ácido fólico"))
        assertEquals("Adalgur N", MedicationRules.formatBrandCasing("Adalgur N"))
        assertEquals("Progeffik", MedicationRules.formatBrandCasing("Progeffik"))
        assertEquals("Sertralina Generis", MedicationRules.formatBrandCasing("Sertralina Generis"))
        assertEquals("AAS", MedicationRules.formatBrandCasing("AAS"))
        assertEquals("", MedicationRules.formatBrandCasing(""))
        assertEquals("", MedicationRules.formatBrandCasing("   "))
    }
}
