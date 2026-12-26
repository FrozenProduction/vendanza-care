package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.models.OcrExtraction

/** Reads medication packaging, pharmacy stickers or treatment guides via cloud multimodal AI. */
fun interface CloudMedicationReader {
    suspend fun read(photoUri: String): OcrExtraction?
}
