package pt.upca.vendanzacare.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.Medication

enum class AdherenceStatus {
    COMPLETE,
    PARTIAL,
    MISSED,
    NO_DOSES,
}

data class DayAdherence(
    val dayIso: String,
    val weekdayShort: String,
    val expectedCount: Int,
    val takenCount: Int,
    val status: AdherenceStatus,
    val isToday: Boolean,
)

data class WeeklyAdherence(
    val days: List<DayAdherence>,
    val totalExpected: Int,
    val totalTaken: Int,
    val weeklyPercent: Int,
) {
    val hasScheduledDoses: Boolean get() = totalExpected > 0
}

/** Pure Kotlin 7-day adherence summary respecting each medication's end date. */
object AdherenceCalculator {

    const val WINDOW_DAYS = 7

    private val PT_WEEKDAYS = mapOf(
        Calendar.MONDAY to "Seg",
        Calendar.TUESDAY to "Ter",
        Calendar.WEDNESDAY to "Qua",
        Calendar.THURSDAY to "Qui",
        Calendar.FRIDAY to "Sex",
        Calendar.SATURDAY to "Sáb",
        Calendar.SUNDAY to "Dom",
    )

    private val EN_WEEKDAYS = mapOf(
        Calendar.MONDAY to "Mon",
        Calendar.TUESDAY to "Tue",
        Calendar.WEDNESDAY to "Wed",
        Calendar.THURSDAY to "Thu",
        Calendar.FRIDAY to "Fri",
        Calendar.SATURDAY to "Sat",
        Calendar.SUNDAY to "Sun",
    )

    fun calculate(
        medications: List<Medication>,
        takenByDay: Map<String, Set<String>>,
        today: String,
        language: String = AppLanguages.PT,
    ): WeeklyAdherence {
        if (!MedicationRules.isValidIsoDate(today)) {
            return WeeklyAdherence(emptyList(), 0, 0, 0)
        }
        val en = AppLanguages.normalize(language) == AppLanguages.EN
        val rawWindow = (-(WINDOW_DAYS - 1)..0).map { offset ->
            val dayIso = MedicationRules.addDays(today, offset)
            val expectedKeys = medications
                .filter { MedicationRules.isActive(it, dayIso) && it.times.isNotEmpty() }
                .flatMap { med -> med.times.map { minute -> MedicationRules.doseKey(med.id, minute) } }
                .toSet()
            val takenCount = takenByDay[dayIso].orEmpty().intersect(expectedKeys).size
            Triple(dayIso, expectedKeys.size, takenCount) to (offset == 0)
        }
        val trackingStartDay = rawWindow.firstOrNull { it.first.third > 0 }?.first?.first ?: today

        val days = rawWindow.map { (dayData, isToday) ->
            val (dayIso, rawExpected, rawTaken) = dayData
            val beforeTracking = dayIso < trackingStartDay
            val expectedCount = if (beforeTracking) 0 else rawExpected
            val takenCount = if (beforeTracking) 0 else rawTaken
            val status = when {
                expectedCount == 0 -> AdherenceStatus.NO_DOSES
                takenCount >= expectedCount -> AdherenceStatus.COMPLETE
                takenCount > 0 -> AdherenceStatus.PARTIAL
                else -> AdherenceStatus.MISSED
            }
            DayAdherence(
                dayIso = dayIso,
                weekdayShort = weekdayLabel(dayIso, en),
                expectedCount = expectedCount,
                takenCount = takenCount,
                status = status,
                isToday = isToday,
            )
        }
        val totalExpected = days.sumOf { it.expectedCount }
        val totalTaken = days.sumOf { it.takenCount }
        val weeklyPercent = if (totalExpected == 0) {
            0
        } else {
            ((totalTaken * 100.0) / totalExpected).roundToInt().coerceIn(0, 100)
        }
        return WeeklyAdherence(
            days = days,
            totalExpected = totalExpected,
            totalTaken = totalTaken,
            weeklyPercent = weeklyPercent,
        )
    }

    private fun weekdayLabel(isoDate: String, english: Boolean): String {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        val date = runCatching { format.parse(isoDate) }.getOrNull() ?: return ""
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = date }
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        return (if (english) EN_WEEKDAYS else PT_WEEKDAYS)[dayOfWeek].orEmpty()
    }
}
