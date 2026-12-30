package pt.upca.vendanzacare.repositories

import android.graphics.Bitmap
import android.net.Uri

/** Private medication images for one user. */
interface PhotoRepository {
    fun newCapture(): Uri
    fun importPhoto(source: Uri): String?
    fun confirm(photo: String): String?
    fun copyPhotoFromGuest(sourcePhoto: String): String? = null
    fun deleteOwned(photo: String?)
    fun deleteAll(): Boolean = false
    fun clear(inUse: Collection<String?>)
    fun thumbnail(photo: String?, side: Int): Bitmap?
    fun encodeThumbnailBase64(photo: String?): String? = null
    fun saveRestoredThumbnail(medicationId: String, photoBase64: String): String? = null
    fun matchesPhotoHash(photo: String?, expectedHash: String): Boolean = false

    fun interface Factory {
        fun forUser(userId: String): PhotoRepository
    }
}
