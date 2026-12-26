package pt.upca.vendanzacare.domain

import java.util.Locale
import pt.upca.vendanzacare.models.CompatibilityMedicationInput
import pt.upca.vendanzacare.models.CompatibilityNote
import pt.upca.vendanzacare.models.CompatibilityReport
import pt.upca.vendanzacare.models.CompatibilitySeverity
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.ReadingSource

/**
 * Privacy-preserving payload sanitizer, offline overlap fallback, and pure-Kotlin JSON parser
 * for the AI Compatibility & Timing Safety Check.
 */
object CompatibilitySanitizer {

    private const val MAX_NOTES = 10

    /**
     * Extracts ONLY active medication clinical attributes (`activeIngredient`/name, `strength`, `form`, `times`).
     * Never includes patient name, date of birth, email, UID, photo URI, or personal notes.
     */
    fun toSafeInputs(medications: List<Medication>, today: String): List<CompatibilityMedicationInput> =
        medications
            .filter { MedicationRules.isActive(it, today) }
            .mapNotNull { m ->
                val label = m.activeIngredient.trim().ifBlank { m.name.trim() }
                if (label.isBlank()) return@mapNotNull null
                CompatibilityMedicationInput(
                    label = label,
                    strength = m.strength.trim(),
                    form = m.form.trim(),
                    times = m.times.distinct().sorted(),
                )
            }

    /** Builds the prompt text containing exclusively sanitized medication entries and output language. */
    fun buildSafeUserPrompt(inputs: List<CompatibilityMedicationInput>, language: String): String {
        val targetLang = if (language == "en") "English (plain, clear)" else "European Portuguese (PT-PT, 3rd person formal)"
        val lines = inputs.mapIndexed { index, item ->
            val parts = buildList {
                add(item.label)
                if (item.strength.isNotBlank()) add(item.strength)
                if (item.form.isNotBlank()) add(item.form)
                if (item.times.isNotEmpty()) add("times: ${item.times.joinToString(", ") { MedicationRules.formatTime(it) }}")
            }
            "${index + 1}. ${parts.joinToString(" | ")}"
        }
        return "Language: $targetLang\nActive medications:\n${lines.joinToString("\n")}"
    }

    /** Offline fallback powered by local INFARMED-based [MedicationRules.findOverlaps]. */
    fun localFallbackReport(
        medications: List<Medication>,
        dictionary: BrandDictionary,
        today: String,
        language: String,
        checkedAtMillis: Long,
    ): CompatibilityReport {
        val active = medications.filter { MedicationRules.isActive(it, today) }
        val overlaps = MedicationRules.findOverlaps(active, dictionary)
        val en = language == "en"
        val notes = overlaps.map { overlap ->
            val title = if (en) {
                "Possible duplicate active ingredient (${overlap.displayIngredient})"
            } else {
                "Possível princípio ativo repetido (${overlap.displayIngredient})"
            }
            val detail = if (en) {
                "${overlap.a.name} and ${overlap.b.name} both contain ${overlap.displayIngredient}. " +
                    "Confirm with your doctor or pharmacist before making any changes."
            } else {
                "${overlap.a.name} e ${overlap.b.name} contêm ${overlap.displayIngredient}. " +
                    "Confirme com o seu médico ou farmacêutico antes de fazer qualquer alteração."
            }
            CompatibilityNote(
                severity = CompatibilitySeverity.ATTENTION,
                title = title,
                detail = detail,
                medications = listOf(overlap.a.name, overlap.b.name).distinct(),
            )
        }
        return CompatibilityReport(
            notes = notes,
            source = ReadingSource.ON_DEVICE_OCR,
            checkedAtMillis = checkedAtMillis,
        )
    }

    /**
     * Parses strict JSON responses `{ "notes": [ { "severity", "title", "detail", "medications" } ] }`.
     * Returns `null` if JSON is malformed or missing the `notes` array so callers fall back offline.
     */
    fun parseResponseJson(rawJson: String): List<CompatibilityNote>? {
        val root = MinimalJsonParser(rawJson).parse() as? Map<*, *> ?: return null
        val rawNotes = root["notes"] as? List<*> ?: return null
        val notes = mutableListOf<CompatibilityNote>()
        for (item in rawNotes) {
            val map = item as? Map<*, *> ?: continue
            val title = (map["title"] as? String)?.trim().orEmpty()
            val detail = (map["detail"] as? String)?.trim().orEmpty()
            if (title.isBlank() || detail.isBlank()) continue
            val severityText = (map["severity"] as? String)?.trim()?.lowercase(Locale.ROOT).orEmpty()
            val severity = if (severityText == "attention") {
                CompatibilitySeverity.ATTENTION
            } else {
                CompatibilitySeverity.INFO
            }
            val meds = (map["medications"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
                ?.distinct()
                .orEmpty()
            notes += CompatibilityNote(
                severity = severity,
                title = title,
                detail = detail,
                medications = meds,
            )
            if (notes.size >= MAX_NOTES) break
        }
        return notes
    }

    /** Small, zero-dependency JSON parser so cloud response parsing is 100% pure-JVM testable. */
    private class MinimalJsonParser(private val source: String) {
        private var pos = 0

        fun parse(): Any? {
            skipWhitespace()
            val value = readValue() ?: return null
            skipWhitespace()
            return if (pos == source.length) value else null
        }

        private fun readValue(): Any? {
            skipWhitespace()
            if (pos >= source.length) return null
            return when (source[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                '-', in '0'..'9' -> readNumber()
                else -> null
            }
        }

        private fun readObject(): Map<String, Any?>? {
            if (!consume('{')) return null
            val result = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return result
            }
            while (pos < source.length) {
                skipWhitespace()
                val key = readString() ?: return null
                skipWhitespace()
                if (!consume(':')) return null
                skipWhitespace()
                val value = if (peek() == 'n') {
                    if (!consumeLiteral("null")) return null
                    null
                } else {
                    readValue() ?: return null
                }
                result[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return result
                    }
                    else -> return null
                }
            }
            return null
        }

        private fun readArray(): List<Any?>? {
            if (!consume('[')) return null
            val result = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return result
            }
            while (pos < source.length) {
                skipWhitespace()
                val value = if (peek() == 'n') {
                    if (!consumeLiteral("null")) return null
                    null
                } else {
                    readValue() ?: return null
                }
                result += value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return result
                    }
                    else -> return null
                }
            }
            return null
        }

        private fun readString(): String? {
            if (!consume('"')) return null
            val sb = StringBuilder()
            while (pos < source.length) {
                val ch = source[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= source.length) return null
                        when (val esc = source[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > source.length) return null
                                val code = source.substring(pos, pos + 4).toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> return null
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return null
        }

        private fun readBoolean(): Boolean? = when {
            consumeLiteral("true") -> true
            consumeLiteral("false") -> false
            else -> null
        }

        private fun readNull(): Any? = if (consumeLiteral("null")) Unit else null

        private fun readNumber(): Double? {
            val start = pos
            if (peek() == '-') pos++
            while (pos < source.length && source[pos] in "0123456789.eE+-") pos++
            return source.substring(start, pos).toDoubleOrNull()
        }

        private fun skipWhitespace() {
            while (pos < source.length && source[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? = source.getOrNull(pos)

        private fun consume(expected: Char): Boolean {
            if (peek() != expected) return false
            pos++
            return true
        }

        private fun consumeLiteral(literal: String): Boolean {
            if (!source.startsWith(literal, pos)) return false
            pos += literal.length
            return true
        }
    }
}
