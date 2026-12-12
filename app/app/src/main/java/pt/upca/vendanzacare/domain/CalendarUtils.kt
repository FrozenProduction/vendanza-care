package pt.upca.vendanzacare.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object CalendarUtils {

    /** Today, or [offset] days from it, as `yyyy-MM-dd`. */
    fun day(offset: Int = 0, now: Long = System.currentTimeMillis()): String {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, offset)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(calendar.time)
    }

    /** Minutes since midnight, in the phone's zone. `0`–`1439`. */
    fun minuteOfDay(now: Long = System.currentTimeMillis()): Int {
        val calendar = Calendar.getInstance().apply { timeInMillis = now }
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    }

    /** Checks the `yyyy-MM-dd` format only. Calendar dates can still be invalid. */
    fun isValidDay(day: String): Boolean = day.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))
}
