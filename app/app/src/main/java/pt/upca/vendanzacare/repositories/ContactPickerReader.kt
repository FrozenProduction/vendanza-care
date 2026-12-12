package pt.upca.vendanzacare.repositories

import android.net.Uri

fun interface ContactPickerReader {
    fun read(uri: Uri): Pair<String, String>?
}
