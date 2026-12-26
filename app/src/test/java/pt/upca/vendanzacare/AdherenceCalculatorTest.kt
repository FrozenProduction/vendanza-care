package pt.upca.vendanzacare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.AdherenceCalculator
import pt.upca.vendanzacare.domain.AdherenceStatus
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication

/** JVM tests for the 7-day rolling adherence summary calculation. */
class AdherenceCalculatorTest {

    @Test
    fun computesSevenDayWindowStatusesAndWeeklyPercent() {
        // 2026-12-25 is a Friday (Sex / Fri); window is Sat 19 .. Fri 25.
        val today = "2026-12-25"
        val med = Medication(id = "m1", name = "Metformina", times = listOf(480, 1200))
        val k1 = MedicationRules.doseKey("m1", 480)
        val k2 = MedicationRules.doseKey("m1", 1200)

        val takenByDay = mapOf(
            "2026-12-19" to setOf(k1, k2), // COMPLETE (2/2)
            "2026-12-20" to setOf(k1, k2), // COMPLETE (2/2)
            "2026-12-21" to setOf(k1),     // PARTIAL  (1/2)
            "2026-12-22" to emptySet(),    // MISSED   (0/2)
            "2026-12-23" to setOf(k1, k2, "orphan@999"), // COMPLETE (2/2, orphan ignored)
            "2026-12-24" to setOf(k1, k2), // COMPLETE (2/2)
            "2026-12-25" to setOf(k1),     // PARTIAL  (1/2, today)
        )

        val pt = AdherenceCalculator.calculate(listOf(med), takenByDay, today, language = "pt")
        assertEquals(7, pt.days.size)
        assertEquals(listOf("Sáb", "Dom", "Seg", "Ter", "Qua", "Qui", "Sex"), pt.days.map { it.weekdayShort })
        assertEquals("2026-12-19", pt.days.first().dayIso)
        assertEquals("2026-12-25", pt.days.last().dayIso)
        assertTrue(pt.days.last().isToday)
        assertFalse(pt.days.first().isToday)

        assertEquals(AdherenceStatus.COMPLETE, pt.days[0].status)
        assertEquals(AdherenceStatus.PARTIAL, pt.days[2].status)
        assertEquals(AdherenceStatus.MISSED, pt.days[3].status)
        assertEquals(2, pt.days[4].takenCount) // orphan key ignored
        assertEquals(14, pt.totalExpected)
        assertEquals(10, pt.totalTaken)
        assertEquals(71, pt.weeklyPercent) // 10/14 = 71.4% -> 71%

        val en = AdherenceCalculator.calculate(listOf(med), takenByDay, today, language = "en")
        assertEquals(listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri"), en.days.map { it.weekdayShort })
    }

    @Test
    fun respectsMedicationEndDatePerDaySoExpiredDaysAreNotMiscounted() {
        val today = "2026-12-25"
        // Ended on Dec 23 -> active on Dec 19..23 (5 days * 1 dose = 5 expected), NO_DOSES on Dec 24 & Dec 25.
        val antibiotic = Medication(id = "abx", name = "Amoxicilina", times = listOf(480), endDate = "2026-12-23")
        val key = MedicationRules.doseKey("abx", 480)
        val taken = mapOf(
            "2026-12-19" to setOf(key),
            "2026-12-20" to setOf(key),
            "2026-12-21" to setOf(key),
            "2026-12-22" to setOf(key),
            "2026-12-23" to setOf(key),
        )

        val report = AdherenceCalculator.calculate(listOf(antibiotic), taken, today, language = "pt")
        assertEquals(5, report.totalExpected)
        assertEquals(5, report.totalTaken)
        assertEquals(100, report.weeklyPercent)
        assertEquals(AdherenceStatus.COMPLETE, report.days[4].status) // Dec 23
        assertEquals(AdherenceStatus.NO_DOSES, report.days[5].status) // Dec 24
        assertEquals(AdherenceStatus.NO_DOSES, report.days[6].status) // Dec 25
    }

    @Test
    fun handlesEmptyScheduleAndInvalidDateSafely() {
        val noTimes = listOf(Medication("m1", "Paracetamol", times = emptyList()))
        val empty = AdherenceCalculator.calculate(noTimes, emptyMap(), "2026-12-25")
        assertFalse(empty.hasScheduledDoses)
        assertEquals(0, empty.weeklyPercent)
        assertTrue(empty.days.all { it.status == AdherenceStatus.NO_DOSES })

        val invalid = AdherenceCalculator.calculate(noTimes, emptyMap(), "not-a-date")
        assertTrue(invalid.days.isEmpty())
        assertEquals(0, invalid.weeklyPercent)
    }
}
