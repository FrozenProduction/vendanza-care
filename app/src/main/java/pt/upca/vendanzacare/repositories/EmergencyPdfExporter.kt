package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.domain.EmergencyCardData
import pt.upca.vendanzacare.domain.EmergencyCardLabels

/** Generates a card on a worker thread and returns its shareable content URI, or null on failure. */
interface EmergencyPdfExporter {
    suspend fun exportPdf(userId: String, data: EmergencyCardData, labels: EmergencyCardLabels, qrPayload: String): String?

    suspend fun clearForUser(userId: String): Boolean = true
}
