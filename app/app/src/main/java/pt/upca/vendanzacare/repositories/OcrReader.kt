package pt.upca.vendanzacare.repositories

import android.net.Uri
import pt.upca.vendanzacare.models.OcrLine

fun interface OcrReader {
    fun read(photo: Uri): List<OcrLine>
}
