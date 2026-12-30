package pt.upca.vendanzacare.ui.medication.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.components.ActionLink
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.LargeButton
import pt.upca.vendanzacare.ui.components.MedicationPhoto
import pt.upca.vendanzacare.ui.components.OutlineButton
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

/** Step 1 photo capture and scan area. */
@Composable
internal fun PhotoOcrSection(
    photo: String,
    preparing: Boolean,
    progress: String,
    onCapture: () -> Unit,
    onChoose: () -> Unit,
    onRemove: () -> Unit,
    onEnableCloudAi: (() -> Unit)?,
) {
    val t = LocalAppStrings.current
    val large = largeText()
    when {
        preparing -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (photo.isNotBlank()) {
                MedicationPhoto(
                    uri = photo,
                    form = MaterialTheme.shapes.medium,
                    decodeSide = PREVIEW_DECODE_SIDE,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                )
            }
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
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    camera(Modifier.weight(1f).fillMaxHeight())
                    gallery(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }

        else -> Column {
            MedicationPhoto(
                uri = photo,
                form = MaterialTheme.shapes.medium,
                decodeSide = PREVIEW_DECODE_SIDE,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            )
            Spacer(Modifier.height(10.dp))
            if (large) {
                SecondaryButton(t.retakePhoto, onCapture, Modifier.fillMaxWidth(), icon = AppIcons.Camera)
                Spacer(Modifier.height(8.dp))
                SecondaryButton(t.fromGallery, onChoose, Modifier.fillMaxWidth(), icon = AppIcons.Picture)
            } else {
                PhotoActionRow(t.retakePhoto, onCapture, onChoose)
            }
            Spacer(Modifier.height(8.dp))
            OutlineButton(t.removePhoto, onRemove, icon = AppIcons.Close, color = SecondaryText)
        }
    }
    if (!preparing && onEnableCloudAi != null) {
        Spacer(Modifier.height(12.dp))
        Text(t.cloudAiPhotoNotice, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
        ActionLink(t.enableCloudAiInline, onEnableCloudAi, AppIcons.Globe)
    }
}

/** Compact box-photo preview shown at the top of Step 2. */
@Composable
internal fun CompactPhotoCard(
    photo: String,
    busy: Boolean,
    progress: String,
    onRetake: () -> Unit,
    onGallery: () -> Unit,
) {
    val t = LocalAppStrings.current
    val large = largeText()
    GroupedCard {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = VendanzaBlue, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(progress, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
                }
            } else if (photo.isNotBlank()) {
                if (large) {
                    MedicationPhoto(
                        uri = photo,
                        form = MaterialTheme.shapes.medium,
                        decodeSide = PREVIEW_DECODE_SIDE,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                    )
                    SecondaryButton(t.retakePhoto, onRetake, Modifier.fillMaxWidth(), icon = AppIcons.Camera)
                    OutlineButton(t.fromGallery, onGallery, icon = AppIcons.Picture, color = SecondaryText)
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MedicationPhoto(
                            uri = photo,
                            form = MaterialTheme.shapes.small,
                            modifier = Modifier.size(96.dp),
                        )
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SecondaryButton(t.retakePhoto, onRetake, Modifier.fillMaxWidth(), icon = AppIcons.Camera)
                            OutlineButton(t.fromGallery, onGallery, icon = AppIcons.Picture, color = SecondaryText)
                        }
                    }
                }
            } else {
                if (large) {
                    SecondaryButton(t.addPhoto, onRetake, Modifier.fillMaxWidth(), icon = AppIcons.Camera)
                    OutlineButton(t.fromGallery, onGallery, icon = AppIcons.Picture, color = SecondaryText)
                } else {
                    PhotoActionRow(t.addPhoto, onRetake, onGallery)
                }
            }
        }
    }
}

@Composable
private fun PhotoActionRow(cameraLabel: String, onCamera: () -> Unit, onGallery: () -> Unit) {
    val galleryLabel = LocalAppStrings.current.fromGallery
    val padding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Keep both labels on one line before making room for the 22 dp icons and 10 dp gaps.
        val labelWidth = maxOf(
            measurer.measure(cameraLabel, style).size.width,
            measurer.measure(galleryLabel, style).size.width,
        )
        val showIcons = with(LocalDensity.current) {
            labelWidth.toDp() + 24.dp + 22.dp + 10.dp <= (maxWidth - 8.dp) / 2
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryButton(
                cameraLabel,
                onCamera,
                Modifier.weight(1f).fillMaxHeight(),
                icon = if (showIcons) AppIcons.Camera else null,
                contentPadding = padding,
            )
            SecondaryButton(
                galleryLabel,
                onGallery,
                Modifier.weight(1f).fillMaxHeight(),
                icon = if (showIcons) AppIcons.Picture else null,
                contentPadding = padding,
            )
        }
    }
}

private const val PREVIEW_DECODE_SIDE = 640
