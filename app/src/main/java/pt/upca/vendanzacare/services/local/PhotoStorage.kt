package pt.upca.vendanzacare.services.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import pt.upca.vendanzacare.models.CloudSyncIds
import pt.upca.vendanzacare.models.GUEST_UID

class PhotoStorage(private val userId: String) {

    private val MAX_DIMENSION = 1280
    private val JPEG_QUALITY = 85

    private fun authority(context: Context) = "${context.packageName}.fotos"

    private fun directory(context: Context) = LocalStoragePaths.photoDirectory(context, userId)

    private fun drafts(context: Context) =
        File(File(context.cacheDir, "fotos"), userId).apply { mkdirs() }

    /** An empty private file for the camera app to write into, as a content:// URI it is allowed to open. */
    fun newCapture(context: Context): Uri {
        val file = File(drafts(context), "captura-${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(context, authority(context), file)
    }

    fun importPhoto(context: Context, source: Uri): String? = runCatching {
        val resolver = context.contentResolver
        if (source.authority == authority(context) && ownedFile(context, source.toString()) == null) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DIMENSION) sample *= 2
        val raw = resolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null

        val degrees = resolver.openInputStream(source)?.use { rotation(ExifInterface(it)) } ?: 0
        val scale = minOf(1f, MAX_DIMENSION.toFloat() / maxOf(raw.width, raw.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(degrees.toFloat())
        }
        val scaled = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)

        val destination = File(drafts(context), "foto-${UUID.randomUUID()}.jpg")
        destination.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        if (scaled !== raw) scaled.recycle()
        raw.recycle()

        if (ownedFile(context, source.toString())?.parentFile == drafts(context)) deleteOwned(context, source.toString())
        FileProvider.getUriForFile(context, authority(context), destination).toString()
    }.getOrNull()

    /** Promote a private draft only after the person confirms the complete form. */
    fun confirm(context: Context, photo: String): String? {
        val current = ownedFile(context, photo) ?: return null
        if (current.parentFile == directory(context)) return photo
        val permanent = File(directory(context), current.name)
        if (!current.renameTo(permanent)) return null
        return FileProvider.getUriForFile(context, authority(context), permanent).toString()
    }

    /**
     * Copies a verified local-guest photo into this signed-in user's permanent photo directory
     * without re-compressing the JPEG, leaving the guest file intact.
     */
    fun copyPhotoFromGuest(context: Context, sourcePhoto: String): String? {
        if (userId == GUEST_UID || sourcePhoto.isBlank()) return null
        return runCatching {
            val uri = Uri.parse(sourcePhoto)
            if (uri.authority != authority(context)) return null
            val name = uri.lastPathSegment ?: return null
            if (File(name).name != name) return null

            val guestDirectory = LocalStoragePaths.photoDirectory(context, GUEST_UID)
            val sourceFile = File(guestDirectory, name)
            if (!sourceFile.isFile) return null
            if (sourceFile.canonicalFile.parentFile != guestDirectory.canonicalFile) return null
            if (FileProvider.getUriForFile(context, authority(context), sourceFile) != uri) return null

            val destination = File(directory(context), "foto-${UUID.randomUUID()}.jpg")
            try {
                sourceFile.copyTo(destination, overwrite = false)
            } catch (error: Throwable) {
                destination.delete()
                throw error
            }
            FileProvider.getUriForFile(context, authority(context), destination).toString()
        }.getOrNull()
    }

    /** Deletes a photo this class created. Anything else (an old gallery URI) is left alone. */
    fun deleteOwned(context: Context, photo: String?) {
        ownedFile(context, photo)?.delete()
    }

    /** Deletes every permanent and draft medication photo scoped to [userId]. */
    fun deleteAll(context: Context): Boolean {
        var success = true
        for (folder in listOf(directory(context), drafts(context))) {
            val files = folder.listFiles()
            if (files == null) {
                if (folder.exists()) success = false
                continue
            }
            for (file in files) {
                if (!file.delete() && file.exists()) success = false
            }
        }
        val prefix = "$userId/"
        uploadedHashes.keys.filter { it.startsWith(prefix) }.forEach { uploadedHashes.remove(it) }
        return success
    }

    fun clear(context: Context, inUse: Collection<String?>) {
        val used = inUse.mapNotNull { ownedFile(context, it)?.name }.toSet()
        val limit = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        drafts(context).listFiles()?.filter { it.lastModified() < limit }?.forEach { it.delete() }
        directory(context).listFiles()?.forEach { f ->
            if (f.name !in used && f.lastModified() < limit) f.delete()
        }
    }

    /** A small bitmap of [photo] for the reminder notification; null when there is none. */
    fun thumbnail(context: Context, photo: String?, side: Int = 256): Bitmap? {
        if (photo.isNullOrBlank()) return null
        if (ownedFile(context, photo) == null) {
            // Some pre-FileProvider lists contain a gallery URI with a persisted read grant.
            val uri = Uri.parse(photo)
            if (userId != GUEST_UID || uri.scheme != "content" || uri.authority == authority(context) ||
                context.contentResolver.persistedUriPermissions.none { it.isReadPermission && it.uri == uri }) return null
        }
        return runCatching {
            val uri = Uri.parse(photo)
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= side) sample *= 2
            resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }.getOrNull()
    }

    /** Encodes [photo] as a <= 480 px JPEG Base64 thumbnail for cloud sync. */
    fun encodeThumbnailBase64(context: Context, photo: String?): String? {
        val raw = thumbnail(context, photo, MAX_CLOUD_THUMB_SIDE) ?: return null
        val longest = maxOf(raw.width, raw.height)
        val scaled = if (longest > MAX_CLOUD_THUMB_SIDE) {
            val ratio = MAX_CLOUD_THUMB_SIDE.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
                raw,
                maxOf(1, (raw.width * ratio).toInt()),
                maxOf(1, (raw.height * ratio).toInt()),
                true,
            )
        } else {
            raw
        }
        return try {
            val qualities = intArrayOf(70, 55, 40)
            var encoded: String? = null
            for (quality in qualities) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val candidate = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                encoded = candidate
                if (candidate.length <= MAX_PHOTO_BASE64_CHARS) break
            }
            val result = encoded?.takeIf { it.length <= MAX_PHOTO_BASE64_CHARS }
            if (result != null) {
                ownedFile(context, photo)?.name?.let { fileName ->
                    uploadedHashes["$userId/$fileName"] = CloudSyncIds.shortHash(result)
                }
            }
            result
        } finally {
            if (scaled !== raw) scaled.recycle()
            raw.recycle()
        }
    }

    /** Saves a Base64 cloud thumbnail under a content-hash filename to skip duplicate writes. */
    fun saveRestoredThumbnail(context: Context, medicationId: String, photoBase64: String): String? = runCatching {
        if (photoBase64.isBlank() || photoBase64.length > MAX_PHOTO_BASE64_CHARS) return null
        val hash = CloudSyncIds.shortHash(photoBase64)
        val file = File(directory(context), "sync-${CloudSyncIds.sanitizeId(medicationId)}-$hash.jpg")
        if (file.isFile) {
            return FileProvider.getUriForFile(context, authority(context), file).toString()
        }
        val bytes = Base64.decode(photoBase64, Base64.DEFAULT)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        file.writeBytes(bytes)
        FileProvider.getUriForFile(context, authority(context), file).toString()
    }.getOrNull()

    /** True when [photo] already corresponds to the remote thumbnail with content hash [expectedHash]. */
    fun matchesPhotoHash(context: Context, photo: String?, expectedHash: String): Boolean {
        val file = ownedFile(context, photo) ?: return false
        return file.name.endsWith("-$expectedHash.jpg") || uploadedHashes["$userId/${file.name}"] == expectedHash
    }

    private fun ownedFile(context: Context, photo: String?): File? {
        if (photo.isNullOrBlank()) return null
        val uri = Uri.parse(photo)
        if (uri.authority != authority(context)) return null
        val name = uri.lastPathSegment ?: return null
        if (File(name).name != name) return null
        return listOf(directory(context), drafts(context)).map { File(it, name) }.firstOrNull {
            it.isFile && FileProvider.getUriForFile(context, authority(context), it) == uri
        }
    }

    private fun rotation(exif: ExifInterface): Int = when (
        exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    ) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }

    private companion object {
        const val MAX_CLOUD_THUMB_SIDE = 480
        const val MAX_PHOTO_BASE64_CHARS = 140_000
        val uploadedHashes = ConcurrentHashMap<String, String>()
    }
}
