package pt.upca.vendanzacare.domain

import com.google.gson.JsonParser
import java.util.Locale
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.CompatibilityMedicationInput
import pt.upca.vendanzacare.models.CompatibilityNote
import pt.upca.vendanzacare.models.CompatibilityReport
import pt.upca.vendanzacare.models.CompatibilitySeverity
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.MedicationOverlap
import pt.upca.vendanzacare.models.ReadingSource

/** Display text factories used when building an offline duplicate-ingredient report. */
data class CompatibilityFallbackLabels(
    val duplicateTitle: (ingredient: String) -> String = { ingredient ->
        "Possible duplicate active ingredient ($ingredient)"
    },
    val duplicateDetail: (medA: String, medB: String, ingredient: String) -> String = { medA, medB, ingredient ->
        "$medA and $medB both contain $ingredient. Confirm with your doctor or pharmacist before making any changes."
    },
)

/** Payload sanitizer, offline overlap fallback and JSON parser for medication compatibility checks. */
object CompatibilitySanitizer {

    private const val MAX_NOTES = 10

    /** Extracts only active medication clinical fields, excluding all personal identifiers and free-text notes. */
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

    /** Builds the prompt text containing sanitized medication entries and the requested output language. */
    fun buildSafeUserPrompt(inputs: List<CompatibilityMedicationInput>, language: String): String {
        val targetLang = if (AppLanguages.normalize(language) == AppLanguages.EN) {
            "English (plain, clear)"
        } else {
            "European Portuguese (PT-PT, 3rd person formal)"
        }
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

    /** Builds an offline fallback report from local [MedicationRules.findOverlaps] matches. */
    fun localFallbackReport(
        medications: List<Medication>,
        dictionary: BrandDictionary,
        today: String,
        checkedAtMillis: Long,
        labels: CompatibilityFallbackLabels = CompatibilityFallbackLabels(),
    ): CompatibilityReport {
        val active = medications.filter { MedicationRules.isActive(it, today) }
        val notes = MedicationRules.findOverlaps(active, dictionary).map { duplicateNote(it, labels) }
        return CompatibilityReport(
            notes = notes,
            source = ReadingSource.ON_DEVICE_OCR,
            checkedAtMillis = checkedAtMillis,
        )
    }

    private fun duplicateNote(overlap: MedicationOverlap, labels: CompatibilityFallbackLabels) =
        CompatibilityNote(
            severity = CompatibilitySeverity.ATTENTION,
            title = labels.duplicateTitle(overlap.displayIngredient),
            detail = labels.duplicateDetail(overlap.a.name, overlap.b.name, overlap.displayIngredient),
            medications = listOf(overlap.a.name, overlap.b.name).distinct(),
        )

    fun mergeOverlaps(
        cloudNotes: List<CompatibilityNote>,
        overlaps: List<MedicationOverlap>,
        labels: CompatibilityFallbackLabels,
    ): List<CompatibilityNote> {
        val warnings = cloudNotes.filter { it.severity == CompatibilitySeverity.ATTENTION }
        val missing = overlaps.mapNotNull { overlap ->
            val local = duplicateNote(overlap, labels)
            val ingredient = MedicationRules.normalize(overlap.displayIngredient)
            val covered = warnings.any { warning ->
                val medicines = warning.medications.map { MedicationRules.normalize(it.trim()) }
                val title = MedicationRules.normalize(warning.title)
                val duplicate = "duplic" in title || "repetid" in title || "sobreposi" in title
                warning == local || (duplicate && (ingredient in medicines ||
                    local.medications.all { MedicationRules.normalize(it) in medicines }))
            }
            local.takeUnless { covered }
        }
        return (cloudNotes + missing).sortedByDescending { it.severity == CompatibilitySeverity.ATTENTION }
    }

    /** Returns null when the response is missing its notes or contains an invalid entry. */
    fun parseResponseJson(rawJson: String): List<CompatibilityNote>? {
        val root = runCatching { JsonParser.parseString(rawJson) }.getOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: return null
        val rawNotes = root.get("notes")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
        val notes = mutableListOf<CompatibilityNote>()
        for (element in rawNotes) {
            if (!element.isJsonObject) return null
            val obj = element.asJsonObject
            val title = obj.get("title")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString?.trim().orEmpty()
            val detail = obj.get("detail")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString?.trim().orEmpty()
            if (title.isBlank() || detail.isBlank()) return null
            val severityText = obj.get("severity")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString ?: return null
            val severity = when (severityText.lowercase(Locale.ROOT)) {
                "attention" -> CompatibilitySeverity.ATTENTION
                "info" -> CompatibilitySeverity.INFO
                else -> return null
            }
            val meds = obj.get("medications")?.let { field ->
                if (!field.isJsonArray) return null
                field.asJsonArray.map { item ->
                    if (!item.isJsonPrimitive || !item.asJsonPrimitive.isString) return null
                    item.asString.trim()
                }.filter(String::isNotBlank).distinct()
            }.orEmpty()
            notes += CompatibilityNote(severity = severity, title = title, detail = detail, medications = meds)
        }
        return notes.sortedByDescending { it.severity == CompatibilitySeverity.ATTENTION }.take(MAX_NOTES)
    }
}
