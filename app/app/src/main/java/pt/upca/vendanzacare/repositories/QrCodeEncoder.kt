package pt.upca.vendanzacare.repositories

import android.graphics.Bitmap

/** Encodes plain text into a high-contrast QR code bitmap completely offline. */
fun interface QrCodeEncoder {
    suspend fun encode(content: String, sizePx: Int): Bitmap?
}
