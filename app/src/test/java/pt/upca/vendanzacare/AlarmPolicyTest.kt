package pt.upca.vendanzacare

import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test
import pt.upca.vendanzacare.domain.AlarmPolicy
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.database.LegacyPrefsMigration
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.services.cloud.cloudSchedule
import pt.upca.vendanzacare.services.reminders.ReminderDose
import pt.upca.vendanzacare.services.reminders.activeReminderDoses
import pt.upca.vendanzacare.services.reminders.updateReminders

class AlarmPolicyTest {
    @Test fun finalDaySnoozeKeepsTheOriginalDoseAfterMidnight() {
        val time = 23 * 60 + 55
        val med = Medication("a", "A", times = listOf(time), endDate = "2026-12-31")
        val now = Calendar.getInstance().apply { set(2027, Calendar.JANUARY, 1, 0, 5, 0) }.timeInMillis
        assertEquals("2026-12-31", MedicationRules.activeAlarmDay(med, time, "2026-12-31", now))
        assertEquals("2026-12-31", MedicationRules.activeAlarmDay(med, time, null, now))
        assertNull(MedicationRules.activeAlarmDay(med, time, "2027-01-01", now))
    }

    @Test fun discardsOutOfRangeAndMalformedMinutesAtIngestion() {
        val raw = listOf(1440L, 1439L, 0, -1, 0, null, "invalid", 4_294_967_296L, 3.5)
        assertEquals("0,1439", LegacyPrefsMigration.schedule(raw))
        assertEquals(listOf(0, 1439), cloudSchedule(raw))
    }

    @Test fun reschedulingDismissesOnlyObsoleteNotificationsAndIsolatesAlarmFailures() {
        val meds = listOf(
            Medication("active", "A", times = listOf(-1, 480, 1440, 960)),
            Medication("expired", "B", times = listOf(480), endDate = "2026-12-24"),
        )
        val doses = activeReminderDoses(meds, "2026-12-25")
        val current = ReminderDose("active", 480)
        val next = ReminderDose("active", 960)
        assertEquals(listOf(current, next), doses)
        val obsolete = listOf(ReminderDose("expired", 480), ReminderDose("deleted", 540), ReminderDose("active", 1200))
        val posted = (obsolete + current).map { it.notificationId }
        val cancelled = mutableListOf<Int>()
        val scheduled = mutableListOf<ReminderDose>()
        updateReminders(doses, posted, { cancelled += it }) { dose ->
            if (dose == current) throw SecurityException()
            scheduled += dose
        }
        assertEquals(obsolete.map { it.notificationId }, cancelled)
        assertEquals(listOf(next), scheduled)
    }

    @Test fun fallsBackWhenExactAlarmsAreUnavailable() {
        fun execute(api: Int, allowed: Boolean, revoked: Boolean = false): String {
            var mode = ""
            AlarmPolicy.schedule(api, { check(api >= 31); allowed },
                { if (revoked) throw SecurityException(); mode = "exact" }, { mode = "approximate" })
            return mode
        }
        assertEquals("exact", execute(24, false))
        assertEquals("exact", execute(31, true))
        assertEquals("approximate", execute(31, false))
        assertEquals("approximate", execute(37, true, true))
    }

    @Test fun rearmsOnlyOnSupportedEvents() {
        var count = 0
        for (event in listOf("BOOT_COMPLETED", "MY_PACKAGE_REPLACED", "TIME_SET", "TIMEZONE_CHANGED")) {
            val before = count
            AlarmPolicy.onSystemEvent("android.intent.action.$event") { count++ }
            assertEquals(before + 1, count)
        }
        AlarmPolicy.onSystemEvent("android.intent.action.SCREEN_ON") { fail("Unexpected system event") }
        AlarmPolicy.onSystemEvent(null) { fail("Missing action") }

    }

    @Test fun advancesToTomorrowAfterScheduledTime() {
        val now = Calendar.getInstance().apply { set(2026, 11, 3, 8, 0, 0); set(Calendar.MILLISECOND, 0) }
        val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        assertEquals(tomorrow.timeInMillis, AlarmPolicy.nextOccurrence(now, 480))
        assertEquals(now.timeInMillis + 60_000, AlarmPolicy.nextOccurrence(now, 481))
    }
}
