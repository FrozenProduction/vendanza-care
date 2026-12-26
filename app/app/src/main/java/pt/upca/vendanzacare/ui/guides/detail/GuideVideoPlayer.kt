package pt.upca.vendanzacare.ui.guides.detail

import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.delay
import pt.upca.vendanzacare.domain.SubtitleCue
import pt.upca.vendanzacare.domain.WebVttParser
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.SquareIcon
import pt.upca.vendanzacare.ui.components.TouchTarget
import pt.upca.vendanzacare.ui.theme.CareTeal
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader

private const val SEEK_STEP_MS = 10_000L
private const val SEEK_SETTLE_MS = 600L

/**
 * Offline guide video player built on Android's standard VideoView with accessible Compose
 * Play/Pause, seek slider, -10s/+10s jumps, Replay controls and synchronized subtitles that
 * scale up to 200% text size.
 */
@Composable
internal fun GuideVideoPlayer(
    path: String?,
    subtitles: List<SubtitleCue> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val t = LocalAppStrings.current
    val tts = LocalTtsReader.current
    val haptic = LocalHapticFeedback.current
    val form = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = form,
        color = TealTone.background,
        border = BorderStroke(1.dp, CareTeal.copy(alpha = 0.25f)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SquareIcon(AppIcons.Video, Tone(Paper, TealTone.ink), size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.videoTitle, style = MaterialTheme.typography.titleSmall, color = MidnightBlue)
                    if (t.englishSubtitlesNote.isNotBlank() && path != null) {
                        Text(t.englishSubtitlesNote, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (path == null) {
                Text(t.noVideo, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
            } else {
                var expanded by remember(path) { mutableStateOf(false) }
                var videoViewRef by remember(path) { mutableStateOf<VideoView?>(null) }
                var isPlaying by remember(path) { mutableStateOf(false) }
                var completed by remember(path) { mutableStateOf(false) }
                var positionMs by remember(path) { mutableLongStateOf(0L) }
                var durationMs by remember(path) { mutableLongStateOf(0L) }
                var isSeeking by remember(path) { mutableStateOf(false) }
                var seekPreviewMs by remember(path) { mutableLongStateOf(0L) }
                var pendingSeekTargetMs by remember(path) { mutableStateOf<Long?>(null) }
                var pendingSeekDeadlineMs by remember(path) { mutableLongStateOf(0L) }
                var activeCaption by remember(path, subtitles) {
                    mutableStateOf(captionFor(subtitles, 0L))
                }

                fun seekToPosition(targetMs: Long) {
                    val view = videoViewRef ?: return
                    val maxPos = durationMs.coerceAtLeast(0L)
                    val clamped = targetMs.coerceIn(0L, maxPos)
                    positionMs = clamped
                    completed = maxPos > 0L && clamped >= maxPos
                    activeCaption = captionFor(subtitles, clamped)
                    pendingSeekTargetMs = clamped
                    pendingSeekDeadlineMs = System.currentTimeMillis() + SEEK_SETTLE_MS
                    runCatching { view.seekTo(clamped.toInt()) }
                }

                fun restartPlayback() {
                    val view = videoViewRef ?: return
                    tts.stop()
                    isSeeking = false
                    pendingSeekTargetMs = 0L
                    pendingSeekDeadlineMs = System.currentTimeMillis() + SEEK_SETTLE_MS
                    view.seekTo(0)
                    view.start()
                    isPlaying = true
                    completed = false
                    positionMs = 0L
                    activeCaption = captionFor(subtitles, 0L)
                }

                fun togglePlayPause() {
                    val view = videoViewRef ?: return
                    when {
                        completed -> restartPlayback()
                        isPlaying -> {
                            view.pause()
                            isPlaying = false
                        }
                        else -> {
                            tts.stop()
                            view.start()
                            isPlaying = true
                        }
                    }
                }

                if (expanded) {
                    SecondaryButton(
                        text = t.closeVideo,
                        onClick = {
                            videoViewRef?.stopPlayback()
                            isPlaying = false
                            completed = false
                            isSeeking = false
                            pendingSeekTargetMs = null
                            positionMs = 0L
                            expanded = false
                        },
                        icon = AppIcons.Close,
                        tone = Tone(Paper, CareTeal),
                        borderColor = CareTeal,
                    )
                } else {
                    PrimaryButton(
                        text = t.watchVideo,
                        onClick = {
                            tts.stop()
                            completed = false
                            isSeeking = false
                            pendingSeekTargetMs = null
                            positionMs = 0L
                            activeCaption = captionFor(subtitles, 0L)
                            expanded = true
                        },
                        icon = AppIcons.Play,
                        background = CareTeal,
                        ink = Color.White,
                    )
                }

                DisposableEffect(path) {
                    onDispose {
                        videoViewRef?.stopPlayback()
                        videoViewRef = null
                    }
                }

                LaunchedEffect(expanded, path, subtitles) {
                    if (!expanded) return@LaunchedEffect
                    tts.stop()
                    while (true) {
                        val view = videoViewRef
                        if (view != null && !isSeeking) {
                            val dur = runCatching { view.duration.toLong() }.getOrNull()
                            if (dur != null && dur > 0L) durationMs = dur
                            val pos = runCatching { view.currentPosition.toLong() }.getOrNull()
                            if (pos != null && !completed) {
                                val target = pendingSeekTargetMs
                                val settled = target == null ||
                                    abs(pos - target) <= 2_000L ||
                                    System.currentTimeMillis() >= pendingSeekDeadlineMs
                                if (settled) {
                                    pendingSeekTargetMs = null
                                    positionMs = pos.coerceIn(0L, durationMs.coerceAtLeast(pos))
                                    val cue = captionFor(subtitles, positionMs)
                                    if (cue.isNotEmpty() || positionMs > 0L) {
                                        activeCaption = cue
                                    }
                                }
                            }
                        }
                        delay(120L)
                    }
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(tween(240)) + fadeIn(tween(220)),
                    exit = shrinkVertically(tween(200)) + fadeOut(tween(160)),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().clip(form).background(MidnightBlue)) {
                            AndroidView(
                                factory = { context ->
                                    VideoView(context).apply {
                                        setOnPreparedListener { mediaPlayer ->
                                            durationMs = mediaPlayer.duration.toLong().coerceAtLeast(1L)
                                            completed = false
                                            isPlaying = true
                                            tts.stop()
                                            start()
                                        }
                                        setOnCompletionListener {
                                            isPlaying = false
                                            completed = true
                                            pendingSeekTargetMs = null
                                            if (durationMs > 0L) {
                                                positionMs = durationMs
                                                activeCaption = captionFor(subtitles, durationMs)
                                            }
                                        }
                                        val uri = if ("://" in path) Uri.parse(path) else Uri.fromFile(File(path))
                                        setVideoURI(uri)
                                        videoViewRef = this
                                    }
                                },
                                update = { view -> videoViewRef = view },
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                                onRelease = { view ->
                                    view.stopPlayback()
                                    if (videoViewRef === view) videoViewRef = null
                                },
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        val displayedPositionMs = if (isSeeking) seekPreviewMs else positionMs
                        val progress = if (durationMs > 0L) {
                            (displayedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        Slider(
                            value = progress,
                            onValueChange = { fraction ->
                                if (durationMs > 0L) {
                                    val targetMs = (fraction.coerceIn(0f, 1f) * durationMs.toFloat())
                                        .toLong()
                                        .coerceIn(0L, durationMs)
                                    isSeeking = true
                                    seekPreviewMs = targetMs
                                    activeCaption = captionFor(subtitles, targetMs)
                                }
                            },
                            onValueChangeFinished = {
                                if (durationMs > 0L) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    seekToPosition(seekPreviewMs)
                                }
                                isSeeking = false
                            },
                            enabled = durationMs > 0L,
                            colors = SliderDefaults.colors(
                                thumbColor = CareTeal,
                                activeTrackColor = CareTeal,
                                inactiveTrackColor = Paper,
                                disabledThumbColor = SecondaryText,
                                disabledActiveTrackColor = SecondaryText,
                                disabledInactiveTrackColor = Paper,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = t.videoProgress },
                        )

                        if (largeText()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = formatClock(displayedPositionMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MidnightBlue,
                                )
                                Text(
                                    text = formatClock(durationMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SecondaryText,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SeekJumpChip(
                                    label = "-10 s",
                                    description = t.rewindTenSeconds,
                                    enabled = durationMs > 0L,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        seekToPosition(displayedPositionMs - SEEK_STEP_MS)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                SeekJumpChip(
                                    label = "+10 s",
                                    description = t.forwardTenSeconds,
                                    enabled = durationMs > 0L,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        seekToPosition(displayedPositionMs + SEEK_STEP_MS)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SeekJumpChip(
                                    label = "-10 s",
                                    description = t.rewindTenSeconds,
                                    enabled = durationMs > 0L,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        seekToPosition(displayedPositionMs - SEEK_STEP_MS)
                                    },
                                )
                                Text(
                                    text = "${formatClock(displayedPositionMs)} / ${formatClock(durationMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MidnightBlue,
                                    textAlign = TextAlign.Center,
                                )
                                SeekJumpChip(
                                    label = "+10 s",
                                    description = t.forwardTenSeconds,
                                    enabled = durationMs > 0L,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        seekToPosition(displayedPositionMs + SEEK_STEP_MS)
                                    },
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        val playLabel = if (isPlaying) t.pauseVideo else t.playVideo
                        val playIcon = if (isPlaying) AppIcons.Pause else AppIcons.Play
                        if (largeText()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryButton(
                                    text = playLabel,
                                    onClick = ::togglePlayPause,
                                    icon = playIcon,
                                    tone = Tone(Paper, CareTeal),
                                    borderColor = CareTeal,
                                )
                                SecondaryButton(
                                    text = t.replayVideo,
                                    onClick = ::restartPlayback,
                                    icon = AppIcons.Replay,
                                    tone = Tone(Paper, MidnightBlue),
                                    borderColor = CareTeal.copy(alpha = 0.4f),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SecondaryButton(
                                    text = playLabel,
                                    onClick = ::togglePlayPause,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    icon = playIcon,
                                    tone = Tone(Paper, CareTeal),
                                    borderColor = CareTeal,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                )
                                SecondaryButton(
                                    text = t.replayVideo,
                                    onClick = ::restartPlayback,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    icon = AppIcons.Replay,
                                    tone = Tone(Paper, MidnightBlue),
                                    borderColor = CareTeal.copy(alpha = 0.4f),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                )
                            }
                        }

                        if (subtitles.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                                shape = form,
                                color = MidnightBlue,
                                contentColor = Paper,
                            ) {
                                Text(
                                    text = activeCaption,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Paper,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekJumpChip(
    label: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Paper,
        contentColor = if (enabled) CareTeal else SecondaryText,
        border = BorderStroke(1.dp, CareTeal.copy(alpha = if (enabled) 0.45f else 0.2f)),
        modifier = modifier
            .heightIn(min = TouchTarget)
            .semantics { contentDescription = description },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun captionFor(subtitles: List<SubtitleCue>, positionMs: Long): String {
    if (subtitles.isEmpty()) return ""
    val active = WebVttParser.activeText(subtitles, positionMs)
    if (active.isNotEmpty()) return active
    if (positionMs <= subtitles.first().startMs) return subtitles.first().text
    if (positionMs >= subtitles.last().endMs) return subtitles.last().text
    return ""
}

private fun formatClock(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
