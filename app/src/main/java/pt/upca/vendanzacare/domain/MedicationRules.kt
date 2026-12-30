package pt.upca.vendanzacare.domain

import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.MedicationOverlap
import pt.upca.vendanzacare.models.ScheduledDose

object MedicationRules {

    const val MINUTES_PER_DAY = 24 * 60
    const val MAX_MEDICATION_TIMES = 24

    /** Reject fractional and overflowing values before using a stored minute of the day. */
    fun validMinutes(values: Iterable<Number>): List<Int> =
        values.mapNotNull { value ->
            val minute = value.toInt()
            minute.takeIf { it in 0 until MINUTES_PER_DAY && value.toDouble() == it.toDouble() }
        }.distinct().sorted().take(MAX_MEDICATION_TIMES)

    /** Result of reading what someone typed into the time field. */
    data class ParsedTimes(val times: List<Int>, val invalid: List<String>) {
        val allValid: Boolean get() = invalid.isEmpty() && times.isNotEmpty()
    }

    /** Accepts `8`, `08:00`, `8h`, `8h30`, `14.30`, `0800`. Returns minutes of day, or null. */
    fun parseTime(token: String): Int? {
        var t = token.trim().lowercase(Locale.ROOT)
        if (t.isEmpty()) return null
        if (t.endsWith("h")) t = t.dropLast(1)
        // Normalise alternate time separators before parsing hours and minutes.
        t = t.replace('h', ':').replace('.', ':')
        if (t.isEmpty()) return null

        val parts = t.split(':')
        if (parts.size == 1) {
            val d = parts[0]
            if (d.isEmpty() || !d.all { it.isDigit() }) return null
            return if (d.length == 4) {
                val h = d.substring(0, 2).toIntOrNull() ?: return null
                val m = d.substring(2, 4).toIntOrNull() ?: return null
                valid(h, m)
            } else {
                valid(d.toIntOrNull() ?: return null, 0)
            }
        }
        if (parts.size != 2) return null
        val hs = parts[0]
        val ms = parts[1]
        if (hs.isEmpty() || ms.isEmpty()) return null
        if (!hs.all { it.isDigit() } || !ms.all { it.isDigit() }) return null
        return valid(hs.toIntOrNull() ?: return null, ms.toIntOrNull() ?: return null)
    }

    private fun valid(h: Int, m: Int): Int? =
        if (h in 0..23 && m in 0..59) h * 60 + m else null

    fun parseTimes(input: String): ParsedTimes {
        val tokens = input.split(',', ';', '\n', '\t', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val times = mutableListOf<Int>()
        val invalid = mutableListOf<String>()
        for (t in tokens) {
            val m = parseTime(t)
            if (m == null) invalid += t else times += m
        }
        return ParsedTimes(validMinutes(times), invalid)
    }

    fun formatTime(minute: Int): String {
        val h = (minute / 60) % 24
        val m = minute % 60
        return String.format(Locale.ROOT, "%02d:%02d", h, m)
    }

    /** Generates sorted daily minutes starting at [startMinute] every [intervalHours]. */
    fun generateIntervalTimes(startMinute: Int, intervalHours: Int): List<Int> {
        if (startMinute !in 0 until MINUTES_PER_DAY) return emptyList()
        if (intervalHours !in 1..24 || 24 % intervalHours != 0) return emptyList()
        val stepMinutes = intervalHours * 60
        val count = 24 / intervalHours
        return (0 until count)
            .map { index -> (startMinute + index * stepMinutes) % MINUTES_PER_DAY }
            .distinct()
            .sorted()
    }

    /** Minutes until [time], wrapping to tomorrow if the time has passed. */
    fun minutesUntil(currentMinute: Int, time: Int): Int =
        if (time >= currentMinute) time - currentMinute else time + MINUTES_PER_DAY - currentMinute

    /** Skip today's [takenDoses] by [doseKey]. If no dose remains, return tomorrow's first scheduled dose. */
    fun nextDose(
        medications: List<Medication>,
        currentMinute: Int,
        takenDoses: Set<String> = emptySet(),
        tomorrowIso: String = "",
    ): ScheduledDose? {
        val candidates = medications.flatMap { m -> m.times.map { h -> ScheduledDose(m, h) } }
        if (candidates.isEmpty()) return null
        val today = candidates
            .filter { it.time >= currentMinute && doseKey(it.medication.id, it.time) !in takenDoses }
            .minByOrNull { it.time }
        if (today != null) return today
        return candidates.asSequence()
            .filter { tomorrowIso.isBlank() || isActive(it.medication, tomorrowIso) }
            .minByOrNull { it.time }?.copy(tomorrow = true)
    }

    const val MISSED_DOSE_WINDOW = 180

    fun doseKey(medicationId: String, time: Int): String = "$medicationId@$time"

    fun missedDose(
        medications: List<Medication>,
        currentMinute: Int,
        takenDoses: Set<String>,
        window: Int = MISSED_DOSE_WINDOW,
    ): Pair<Int, List<Medication>>? =
        medications
            .flatMap { m -> m.times.map { h -> h to m } }
            .filter { (h, m) -> h <= currentMinute && currentMinute - h <= window && doseKey(m.id, h) !in takenDoses }
            .groupBy({ it.first }, { it.second })
            .minByOrNull { it.key }
            ?.let { it.key to it.value }

    fun alarmDayOffset(currentMinute: Int, time: Int): Int = if (currentMinute < time) -1 else 0

    /** A snooze keeps its original dose date, even after the last day of treatment. */
    fun activeAlarmDay(
        medication: Medication,
        time: Int,
        originalDay: String?,
        now: Long = System.currentTimeMillis(),
    ): String? {
        val day = originalDay ?: CalendarUtils.day(alarmDayOffset(CalendarUtils.minuteOfDay(now), time), now)
        return if (isExpired(medication, day)) null else day
    }

    /** Keeps digits and an optional leading plus sign for the dialer. */
    fun dialableNumber(number: String): String {
        val cleaned = number.trim().filter { it.isDigit() || it == '+' }
        return if (cleaned.startsWith('+')) "+" + cleaned.drop(1).replace("+", "") else cleaned.replace("+", "")
    }

    /** Accepts numbers with at least three digits, including 112. */
    fun isValidNumber(number: String): Boolean = dialableNumber(number).count { it.isDigit() } >= 3

    /** A numeric strength or unit marks the end of the ingredient name. */
    private val DOSE = Regex("^[0-9]+([.,][0-9]+)?(mg|g|mcg|ug|ml|ui|%)?$")
    private val UNITS = setOf(
        "mg", "g", "mcg", "ug", "ml", "ui", "comp", "comprimido", "comprimidos", "capsula", "capsulas",
        "gotas", "saqueta", "saquetas", "xarope", "injetavel",
    )

    /** Ignore salt names and connecting words when comparing ingredients. */
    private val SALTS = setOf(
        "de", "do", "da", "cloridrato", "dicloridrato", "bromidrato", "sulfato", "maleato", "besilato",
        "tartarato", "fumarato", "succinato", "sodico", "potassico", "calcico", "magnesico",
    )

    /** Portuguese generic (MG) manufacturers that must never stand alone as a medication brand name. */
    val GENERIC_MANUFACTURERS = setOf(
        "zentiva", "generis", "ciclum", "mylan", "ratiopharm", "teva",
        "bluepharma", "sandoz", "krka", "alter", "farmoz", "labesfal",
        "tolife", "basi", "aurovitas", "viatris", "stada", "cinfa",
    )

    /** Rejects generic manufacturer logos returned alone as a brand name. */
    fun sanitizeGenericBrand(brand: String): String {
        val trimmed = brand.trim()
        if (trimmed.isEmpty()) return ""
        val tokens = normalize(trimmed)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() && it != "mg" && it != "generico" && it != "medicamento" }
        if (tokens.size == 1 && tokens.first() in GENERIC_MANUFACTURERS) return ""
        return trimmed
    }

    /** Capitalizes stylized all-lowercase brand logos (e.g. `venopress` -> `Venopress`), preserving mixed-case brands. */
    fun formatBrandCasing(brand: String): String {
        val trimmed = brand.trim()
        if (trimmed.isEmpty()) return ""
        val locale = Locale.forLanguageTag("pt-PT")
        return if (trimmed == trimmed.lowercase(locale)) {
            trimmed.replaceFirstChar { it.titlecase(locale) }
        } else {
            trimmed
        }
    }

    private val ingredientSeparator = Regex("""[+/,;]|\s+e\s+""", RegexOption.IGNORE_CASE)

    fun activeIngredients(name: String, dictionary: BrandDictionary): List<String> =
        name.split(ingredientSeparator)
            .flatMap { part -> ingredientsInPart(part, dictionary) }
            .distinct()

    private fun ingredientWords(part: String): List<String> =
        normalize(part)
            .replace(Regex("[^a-z0-9%\\s-]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

    private fun ingredientsInPart(part: String, dictionary: BrandDictionary): List<String> {
        val words = ingredientWords(part)
        if (words.isEmpty()) return emptyList()

        dictionary.brand(words)?.let { return it }

        val name = words
            .takeWhile { !DOSE.matches(it) && it !in UNITS }
            .filter { p -> p.any { it.isLetter() } && p !in SALTS && p !in GENERIC_MANUFACTURERS && p != "mg" }
        return if (name.isEmpty()) emptyList() else listOf(name.joinToString(" "))
    }

    private fun commonIngredient(x: String, y: String): String? {
        val a = x.split(' ')
        val b = y.split(' ')
        val (shorter, longer) = if (a.size <= b.size) a to b else b to a
        return if (longer.take(shorter.size) == shorter) shorter.joinToString(" ") else null
    }

    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    fun findOverlaps(medications: List<Medication>, dictionary: BrandDictionary): List<MedicationOverlap> {
        val ingredients = medications.map { m ->
            val fromField = activeIngredients(m.activeIngredient, dictionary)
            if (fromField.isEmpty()) activeIngredients(m.name, dictionary)
            else (fromField + dictionary.brand(ingredientWords(m.name)).orEmpty()).distinct()
        }
        val result = mutableListOf<MedicationOverlap>()
        for (i in medications.indices) {
            for (j in i + 1 until medications.size) {
                val common = ingredients[i].firstNotNullOfOrNull { p ->
                    ingredients[j].firstNotNullOfOrNull { q -> commonIngredient(p, q) }
                } ?: continue
                result += MedicationOverlap(medications[i], medications[j], common, dictionary.displayLabel(common))
            }
        }
        return result
    }

    /** Formats medications into a plain-text list to show or read aloud. */
    fun listText(medications: List<Medication>, heading: String = ""): String {
        if (medications.isEmpty()) return ""
        val sb = StringBuilder()
        if (heading.isNotBlank()) sb.append(heading.trim()).append("\n\n")
        for (m in medications.sortedBy { normalize(it.name) }) {
            sb.append("• ").append(m.name)
            for (field in listOf(m.activeIngredient, m.strength, m.form).filter(String::isNotBlank)) sb.append(" · ").append(field)
            if (m.dose.isNotBlank()) sb.append(" · ").append(m.dose)
            if (m.times.isNotEmpty()) sb.append(" · ").append(m.times.joinToString(", ") { formatTime(it) })
            if (m.note.isNotBlank()) sb.append(" · ").append(m.note)
            sb.append('\n')
        }
        return sb.toString().trim()
    }

    /** Formats the weekday, day and month in the device time zone unless a zone is supplied. */
    fun todayLabel(millis: Long, locale: String = "pt-PT", zone: String = TimeZone.getDefault().id): String {
        val tag = Locale.forLanguageTag(locale)
        val pattern = if (tag.language == AppLanguages.EN) "EEEE, d MMMM" else "EEEE, d 'de' MMMM"
        val format = SimpleDateFormat(pattern, tag)
        format.timeZone = java.util.TimeZone.getTimeZone(zone)
        return format.format(Date(millis)).replaceFirstChar { it.uppercase(tag) }
    }

    /** Converts `yyyy-MM-dd` to `dd/MM/yyyy` and preserves the input if parsing fails. */
    fun formatDate(iso: String): String = runCatching {
        val input = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            // Reject impossible dates instead of rolling them into the next month.
            isLenient = false
        }
        val output = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        output.format(input.parse(iso) ?: return iso)
    }.getOrDefault(iso)

    private val ISO_DATE_REGEX = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

    private fun parseIsoDateUtc(iso: String): Calendar? {
        if (!ISO_DATE_REGEX.matches(iso)) return null
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        val parsed = runCatching { format.parse(iso) }.getOrNull() ?: return null
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = parsed }
    }

    /** True when [iso] is a real calendar date in strict `YYYY-MM-DD` format. */
    fun isValidIsoDate(iso: String): Boolean = parseIsoDateUtc(iso) != null

    /** Adds [days] (positive or negative) to a strict `YYYY-MM-DD` date; returns `""` on invalid input. */
    fun addDays(isoDate: String, days: Int): String {
        val calendar = parseIsoDateUtc(isoDate) ?: return ""
        calendar.add(Calendar.DAY_OF_YEAR, days)
        val output = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return output.format(calendar.time)
    }

    /** True when [medication] has a valid end date strictly before [today]. */
    fun isExpired(medication: Medication, today: String): Boolean {
        if (medication.endDate.isBlank()) return false
        if (!isValidIsoDate(medication.endDate) || !isValidIsoDate(today)) return false
        return today > medication.endDate
    }

    /** True when [medication] is still active on [today] (continuous or `today <= endDate`). */
    fun isActive(medication: Medication, today: String): Boolean = !isExpired(medication, today)

    /** True when [medication] expired within the last [withinDays] days relative to [today]. */
    fun isRecentlyFinished(medication: Medication, today: String, withinDays: Int = 14): Boolean {
        if (withinDays < 0 || !isExpired(medication, today)) return false
        val cutoff = addDays(today, -withinDays)
        return cutoff.isNotEmpty() && medication.endDate >= cutoff
    }
}
