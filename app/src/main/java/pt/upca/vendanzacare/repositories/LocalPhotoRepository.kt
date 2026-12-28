package pt.upca.vendanzacare.repositories

import android.content.Context
import android.net.Uri
import pt.upca.vendanzacare.services.local.PhotoStorage

class LocalPhotoRepository(private val context: Context, userId: String) : PhotoRepository {
    private val storage = PhotoStorage(userId)
    override fun newCapture() = storage.newCapture(context)
    override fun importPhoto(source: Uri) = storage.importPhoto(context, source)
    override fun confirm(photo: String) = storage.confirm(context, photo)
    override fun copyPhotoFromGuest(sourcePhoto: String) = storage.copyPhotoFromGuest(context, sourcePhoto)
    override fun deleteOwned(photo: String?) = storage.deleteOwned(context, photo)
    override fun deleteAll() = storage.deleteAll(context)
    override fun clear(inUse: Collection<String?>) = storage.clear(context, inUse)
    override fun thumbnail(photo: String?, side: Int) = storage.thumbnail(context, photo, side)
    override fun encodeThumbnailBase64(photo: String?) = storage.encodeThumbnailBase64(context, photo)
    override fun saveRestoredThumbnail(medicationId: String, photoBase64: String) =
        storage.saveRestoredThumbnail(context, medicationId, photoBase64)
    override fun matchesPhotoHash(photo: String?, expectedHash: String) =
        storage.matchesPhotoHash(context, photo, expectedHash)
}
