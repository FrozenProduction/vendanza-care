package pt.upca.vendanzacare.models

enum class CompatibilitySeverity {
    ATTENTION,
    INFO,
}

/** Sanitized medication fields sent to compatibility analysis without personal data. */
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
