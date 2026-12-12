package pt.upca.vendanzacare

import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test
import pt.upca.vendanzacare.domain.AlarmPolicy

class AlarmPolicyTest {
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
