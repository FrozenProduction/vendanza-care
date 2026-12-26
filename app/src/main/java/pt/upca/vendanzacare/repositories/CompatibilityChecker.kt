package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.models.CompatibilityMedicationInput
import pt.upca.vendanzacare.models.CompatibilityNote

/** Checks sanitized active medication lists for known class overlaps and timing cautions (zero PII). */
fun interface CompatibilityChecker {
    suspend fun check(medications: List<CompatibilityMedicationInput>, language: String): List<CompatibilityNote>?
}
