package pt.upca.vendanzacare.models

/** Summary of local guest data eligible for explicit import into a signed-in account. */
data class GuestImportSummary(
    val medicationCount: Int = 0,
    val doseCount: Int = 0,
    val contactCount: Int = 0,
    val hasSettings: Boolean = false,
) {
    val hasData: Boolean
        get() = medicationCount > 0 || doseCount > 0 || contactCount > 0 || hasSettings
}

/** Result counts returned after copying local guest data into a signed-in account. */
data class GuestImportResult(
    val importedMedications: Int = 0,
    val skippedMedications: Int = 0,
    val importedDoses: Int = 0,
    val importedContacts: Int = 0,
    val importedSettings: Boolean = false,
)
