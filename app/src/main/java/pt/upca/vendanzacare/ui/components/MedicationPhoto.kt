package pt.upca.vendanzacare.ui.components

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.repositories.PhotoRepository

/** Default decode size in pixels for list and home thumbnails. */
private const val DEFAULT_DECODE_SIDE = 256

/** Bounded in-memory thumbnail cache to avoid repeated disk decoding during scrolling and tab switches. */
private const val MAX_CACHED_THUMBNAILS = 24
private val thumbnailCache = LruCache<String, ImageBitmap>(MAX_CACHED_THUMBNAILS)

/** Evicts all decoded medication box thumbnails from memory. */
fun clearThumbnailCache() {
    thumbnailCache.evictAll()
}

/** Pre-decodes a thumbnail off the main thread so fast list scrolling hits RAM cache on frame 1. */
suspend fun prewarmThumbnail(
    photos: PhotoRepository,
    uri: String?,
    decodeSide: Int = DEFAULT_DECODE_SIDE,
) {
    if (uri.isNullOrBlank()) return
    val cacheKey = "$uri@$decodeSide"
    if (thumbnailCache.get(cacheKey) != null) return
    val decoded = withContext(Dispatchers.IO) {
        photos.thumbnail(uri, decodeSide)?.asImageBitmap()
    }
    if (decoded != null) thumbnailCache.put(cacheKey, decoded)
}

val LocalPhotos = staticCompositionLocalOf<PhotoRepository> { error("Photo repository is missing") }

@Composable
fun MedicationPhoto(
    uri: String?,
    modifier: Modifier = Modifier.size(64.dp),
    form: Shape = RoundedCornerShape(14.dp),
    decodeSide: Int = DEFAULT_DECODE_SIDE,
) {
    if (uri.isNullOrBlank()) return

    val photos = LocalPhotos.current
    val cacheKey = "$uri@$decodeSide"
    val cached = remember(cacheKey) { thumbnailCache.get(cacheKey) }
    val image by produceState<ImageBitmap?>(initialValue = cached, photos, cacheKey) {
        value = cached
        if (value == null) {
            val decoded = withContext(Dispatchers.IO) {
                photos.thumbnail(uri, decodeSide)?.asImageBitmap()
            }
            if (decoded != null) thumbnailCache.put(cacheKey, decoded)
            value = decoded
        }
    }

    image?.let {
        Image(
            bitmap = it,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(form),
        )
    }
}
