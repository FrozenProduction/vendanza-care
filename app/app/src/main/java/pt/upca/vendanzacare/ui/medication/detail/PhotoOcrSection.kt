package pt.upca.vendanzacare.ui.medication.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.LargeButton
import pt.upca.vendanzacare.ui.components.MedicationPhoto
import pt.upca.vendanzacare.ui.components.OutlineButton
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

/**
 * No photo yet: two big tiles, the camera first and filled. With a photo: the photo itself, large enough to
 * read the box from while typing, then "take another" / "from the gallery" / "remove".
 */
@Composable
internal fun PhotoOcrSection(
    photo: String,
    preparing: Boolean,
    progress: String,
    onCapture: () -> Unit,
    onChoose: () -> Unit,
    onRemove: () -> Unit,
) {
    val t = LocalAppStrings.current
    val large = largeText()
    when {
        preparing -> Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = VendanzaBlue, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(14.dp))
                Text(progress, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
            }
        }

        photo.isBlank() -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t.photographyHelp, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
            val camera: @Composable (Modifier) -> Unit = { m ->
                LargeButton(t.takePhoto, AppIcons.Camera, onCapture, m, detail = t.useCamera, highlight = true)
            }
            val gallery: @Composable (Modifier) -> Unit = { m ->
                LargeButton(t.fromGallery, AppIcons.Picture, onChoose, m, detail = t.existingPhoto)
            }
            if (large) {
                camera(Modifier.fillMaxWidth())
                gallery(Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    camera(Modifier.weight(1f))
                    gallery(Modifier.weight(1f))
                }
            }
        }

        else -> Column {
            MedicationPhoto(
                uri = photo,
                form = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            )
            Spacer(Modifier.height(10.dp))
            val buttons: @Composable (Modifier) -> Unit = { m ->
                SecondaryButton(t.retakePhoto, onCapture, m, icon = AppIcons.Camera)
            }
            if (large) {
                buttons(Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton(t.fromGallery, onChoose, Modifier.fillMaxWidth(), icon = AppIcons.Picture)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    buttons(Modifier.weight(1f))
                    SecondaryButton(t.fromGallery, onChoose, Modifier.weight(1f), icon = AppIcons.Picture)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlineButton(t.removePhoto, onRemove, icon = AppIcons.Close, color = SecondaryText)
        }
    }
}
