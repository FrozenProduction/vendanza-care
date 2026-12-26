package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.models.OcrLine

fun interface OcrReader {
    fun read(photoUri: String): List<OcrLine>
}
