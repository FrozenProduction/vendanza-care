package pt.upca.vendanzacare.repositories

import android.graphics.Bitmap
import android.net.Uri

/** Private medication images for one user. */
interface PhotoRepository {
    fun newCapture(): Uri
    fun importPhoto(source: Uri): String?
    fun confirm(photo: String): String?
    fun deleteOwned(photo: String?)
    fun clear(inUse: Collection<String?>)
    fun thumbnail(photo: String?, side: Int): Bitmap?

    fun interface Factory {
        fun forUser(userId: String): PhotoRepository
    }
}
