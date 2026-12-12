package pt.upca.vendanzacare.ui.guides.detail

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.SquareIcon
import pt.upca.vendanzacare.ui.theme.CareTeal
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.util.LocalAppStrings

/** Shows local playback controls when a guide video is available and a placeholder otherwise. */
@Composable
internal fun GuideVideoPlayer(path: String?, modifier: Modifier = Modifier) {
    val t = LocalAppStrings.current
    val form = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = form,
        color = TealTone.background,
        border = BorderStroke(1.dp, CareTeal.copy(alpha = 0.25f)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SquareIcon(AppIcons.Picture, Tone(Paper, TealTone.ink), size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Text(t.videoTitle, style = MaterialTheme.typography.titleSmall, color = MidnightBlue)
            }
            Spacer(Modifier.height(10.dp))
            if (path == null) {
                Text(t.noVideo, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
            } else {
                var expanded by remember(path) { mutableStateOf(false) }
                SecondaryButton(if (expanded) t.closeVideo else t.watchVideo, { expanded = !expanded }, tone = TealTone)
                if (expanded) {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().clip(form).background(MidnightBlue)) {
                        AndroidView(
                            factory = { c ->
                                VideoView(c).apply {
                                    setMediaController(MediaController(c).also { it.setAnchorView(this) })
                                    setVideoPath(path)
                                    start()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                            onRelease = { it.stopPlayback() },
                        )
                    }
                }
            }
        }
    }
}
