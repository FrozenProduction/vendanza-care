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

    @Test
    fun startsTrackingOnDayOneSoPriorEmptyDaysDoNotDilutePercentage() {
        val today = "2026-12-27"
        val meds = listOf(
            Medication("m1", "A", times = listOf(480, 780, 1200)),
            Medication("m2", "B", times = listOf(480, 1200)),
            Medication("m3", "C", times = listOf(480, 1200)),
            Medication("m4", "D", times = listOf(480, 1200)),
            Medication("m5", "E", times = listOf(480, 1320)),
        ) // 11 expected doses per day
        val takenToday = setOf(
            MedicationRules.doseKey("m1", 480),
            MedicationRules.doseKey("m1", 780),
            MedicationRules.doseKey("m2", 480),
            MedicationRules.doseKey("m3", 480),
            MedicationRules.doseKey("m4", 480),
            MedicationRules.doseKey("m5", 480),
        )
        // Orphan key on an earlier day must not push tracking start backward.
        val takenByDay = mapOf(
            "2026-12-22" to setOf("deleted-med@480"),
            today to takenToday,
        )

        val report = AdherenceCalculator.calculate(meds, takenByDay, today, language = "pt")
        assertEquals(7, report.days.size)
        for (i in 0..5) {
            assertEquals(AdherenceStatus.NO_DOSES, report.days[i].status)
            assertEquals(0, report.days[i].expectedCount)
            assertEquals(0, report.days[i].takenCount)
        }
        assertEquals(AdherenceStatus.PARTIAL, report.days[6].status)
        assertEquals(11, report.totalExpected)
        assertEquals(6, report.totalTaken)
        assertEquals(55, report.weeklyPercent) // 6/11 = 54.5% -> 55%
    }

    @Test
    fun countsOnlyDaysFromEarliestRecordedDoseAcrossMultiDayHistoryAndZeroDosesToday() {
        val today = "2026-12-27"
        val med = Medication("m1", "Metformina", times = listOf(480, 1200))
        val k1 = MedicationRules.doseKey("m1", 480)
        val k2 = MedicationRules.doseKey("m1", 1200)

        // Zero doses logged yet -> only today counts as expected (MISSED), prior 6 days are NO_DOSES.
        val dayOneZero = AdherenceCalculator.calculate(listOf(med), emptyMap(), today)
        assertTrue(dayOneZero.hasScheduledDoses)
        assertEquals(2, dayOneZero.totalExpected)
        assertEquals(0, dayOneZero.totalTaken)
        assertEquals(0, dayOneZero.weeklyPercent)
        assertTrue(dayOneZero.days.take(6).all { it.status == AdherenceStatus.NO_DOSES })
        assertEquals(AdherenceStatus.MISSED, dayOneZero.days.last().status)

        // 3-day history: Dec 25 complete (2/2), Dec 26 missed (0/2), Dec 27 partial (1/2) -> 3/6 = 50%.
        val threeDay = AdherenceCalculator.calculate(
            listOf(med),
            mapOf(
                "2026-12-25" to setOf(k1, k2),
                "2026-12-27" to setOf(k1),
            ),
            today,
        )
        assertTrue(threeDay.days.take(4).all { it.status == AdherenceStatus.NO_DOSES })
        assertEquals(AdherenceStatus.COMPLETE, threeDay.days[4].status) // Dec 25
        assertEquals(AdherenceStatus.MISSED, threeDay.days[5].status)   // Dec 26
        assertEquals(AdherenceStatus.PARTIAL, threeDay.days[6].status)  // Dec 27
        assertEquals(6, threeDay.totalExpected)
        assertEquals(3, threeDay.totalTaken)
        assertEquals(50, threeDay.weeklyPercent)
    }
}
