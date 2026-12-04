package pt.upca.vendanzacare.ui.componentes

import androidx.compose.runtime.staticCompositionLocalOf
import pt.upca.vendanzacare.dados.Fotos
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Longest side the app ever needs: the 160 dp preview in the form at xxxhdpi is ~640 px. */
private const val LADO_MAXIMO = 640

val LocalFotos = staticCompositionLocalOf<Fotos> { error("Fotos não fornecidas") }

/**
 * The packaging photo, loaded from the private `content://` URI the medication entry stores — a copy inside the
 * app's own folder, made and shrunk by `dados/Fotos.kt`. Nothing is uploaded; if the file is gone the image
 * simply does not appear.
 *
 * Decoded down-sampled: a 12 MP camera photo decoded whole is ~48 MB of heap per thumbnail, enough to kill
 * the app on the 2 GB phones it targets.
 */
@Composable
fun FotoDaEmbalagem(
    uri: String?,
    modifier: Modifier = Modifier.size(64.dp),
    forma: Shape = RoundedCornerShape(14.dp),
) {
    if (uri.isNullOrBlank()) return
    val contexto = LocalContext.current

    val fotos = LocalFotos.current
    val imagem by produceState<ImageBitmap?>(initialValue = null, fotos, uri) {
        value = withContext(Dispatchers.IO) { fotos.miniatura(contexto, uri, LADO_MAXIMO)?.asImageBitmap() }
    }

    imagem?.let {
        Image(
            bitmap = it,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(forma),
        )
    }
}
