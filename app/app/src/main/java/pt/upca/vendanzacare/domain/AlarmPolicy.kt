package pt.upca.vendanzacare.domain

import java.util.Calendar

object AlarmPolicy {
    private val actions = setOf("android.intent.action.BOOT_COMPLETED", "android.intent.action.MY_PACKAGE_REPLACED",
        "android.intent.action.TIME_SET", "android.intent.action.TIMEZONE_CHANGED",
        "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")

    fun handles(action: String?) = action in actions

    fun onSystemEvent(action: String?, reschedule: () -> Unit) {
        if (handles(action)) reschedule()
    }

    fun schedule(api: Int, allowed: () -> Boolean, exact: () -> Unit, approximate: () -> Unit) {
        try {
            if (api < 31 || allowed()) {
                exact()
                return
            }
        } catch (_: SecurityException) {
            // Access can be revoked between checking the permission and setting the alarm.
        }
        approximate()
    }

    fun nextOccurrence(now: Calendar, time: Int): Long {
        require(time in 0 until 1440)
        val nextOccurrence = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, time / 60)
            set(Calendar.MINUTE, time % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!nextOccurrence.after(now)) nextOccurrence.add(Calendar.DAY_OF_YEAR, 1)
        return nextOccurrence.timeInMillis
    }
}
