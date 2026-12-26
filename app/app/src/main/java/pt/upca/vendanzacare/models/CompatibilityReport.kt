package pt.upca.vendanzacare.models

enum class CompatibilitySeverity {
    ATTENTION,
    INFO,
}

/**
 * Sanitized medication entry sent to compatibility analysis.
 * Strictly excludes patient PII (name, DOB, email, UID) and free-text personal notes.
 */
data class CompatibilityMedicationInput(
    val label: String,
    val strength: String = "",
    val form: String = "",
    val times: List<Int> = emptyList(),
)

data class CompatibilityNote(
    val severity: CompatibilitySeverity,
    val title: String,
    val detail: String,
    val medications: List<String> = emptyList(),
)

data class CompatibilityReport(
    val notes: List<CompatibilityNote>,
    val source: ReadingSource,
    val checkedAtMillis: Long,
)
