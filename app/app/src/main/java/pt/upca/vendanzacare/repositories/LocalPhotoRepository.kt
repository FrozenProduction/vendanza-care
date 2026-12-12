package pt.upca.vendanzacare.repositories

import android.content.Context
import android.net.Uri
import pt.upca.vendanzacare.services.local.PhotoStorage

class LocalPhotoRepository(private val context: Context, userId: String) : PhotoRepository {
    private val storage = PhotoStorage(userId)
    override fun newCapture() = storage.newCapture(context)
    override fun importPhoto(source: Uri) = storage.importPhoto(context, source)
    override fun confirm(photo: String) = storage.confirm(context, photo)
    override fun deleteOwned(photo: String?) = storage.deleteOwned(context, photo)
    override fun clear(inUse: Collection<String?>) = storage.clear(context, inUse)
    override fun thumbnail(photo: String?, side: Int) = storage.thumbnail(context, photo, side)
}
