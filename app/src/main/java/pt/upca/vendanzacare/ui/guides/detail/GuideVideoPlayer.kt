package pt.upca.vendanzacare.ui.guides.detail

import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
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
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
import pt.upca.vendanzacare.ui.util.TtsReader

private const val SEEK_STEP_MS = 10_000L
private const val SEEK_SETTLE_MS = 600L

private val VideoCardBorder = BorderStroke(1.dp, CareTeal.copy(alpha = 0.25f))

/** Holds mutable playback state so 120 ms ticks recompose only the controls child, never AndroidView. */
private class VideoPlaybackController(
    savedPositionMs: MutableLongState,
    shouldResumePlayback: MutableState<Boolean>,
) {
    var videoView: VideoView? = null
    var isPlaying by shouldResumePlayback
    var completed by mutableStateOf(false)
    var durationMs by mutableLongStateOf(0L)
    var positionMs by savedPositionMs
    var restoring = false
    var pendingSeekTargetMs: Long? = null
    var pendingSeekDeadlineMs: Long = 0L

    fun savePosition() {
        val view = videoView ?: return
        if (completed || restoring || pendingSeekTargetMs != null || view.duration <= 0) return
        positionMs = view.currentPosition.toLong().coerceIn(0L, durationMs)
    }

    fun reset() {
        isPlaying = false
        completed = false
        restoring = false
        durationMs = 0L
        positionMs = 0L
        pendingSeekTargetMs = null
        pendingSeekDeadlineMs = 0L
    }
}

/** Offline guide video player with Compose playback controls and synchronized subtitles. */
@Composable
internal fun GuideVideoPlayer(
    path: String?,
    subtitles: List<SubtitleCue> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val t = LocalAppStrings.current
    val tts = LocalTtsReader.current
    val form = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = form,
        color = TealTone.background,
        border = VideoCardBorder,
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
                var expanded by rememberSaveable(path) { mutableStateOf(false) }
                val savedPositionMs = rememberSaveable(path) { mutableLongStateOf(0L) }
                val shouldResumePlayback = rememberSaveable(path) { mutableStateOf(false) }
                val controller = remember(path) {
                    VideoPlaybackController(savedPositionMs, shouldResumePlayback)
                }

                if (expanded) {
                    SecondaryButton(
                        text = t.closeVideo,
                        onClick = {
                            controller.videoView?.stopPlayback()
                            controller.reset()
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
                            controller.reset()
                            controller.isPlaying = true
                            expanded = true
                        },
                        icon = AppIcons.Play,
                        background = CareTeal,
                        ink = Color.White,
                    )
                }

                DisposableEffect(path) {
                    onDispose {
                        controller.savePosition()
                        controller.videoView?.stopPlayback()
                        controller.videoView = null
                    }
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(tween(240)) + fadeIn(tween(220)),
                    exit = shrinkVertically(tween(200)) + fadeOut(tween(160)),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(10.dp))
                        VideoSurface(
                            path = path,
                            form = form,
                            controller = controller,
                            tts = tts,
                        )
                        VideoPlaybackControls(
                            path = path,
                            form = form,
                            subtitles = subtitles,
                            controller = controller,
                            tts = tts,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoSurface(
    path: String,
    form: Shape,
    controller: VideoPlaybackController,
    tts: TtsReader,
) {
    Box(Modifier.fillMaxWidth().clip(form).background(MidnightBlue)) {
        AndroidView(
            factory = { context ->
                VideoView(context).apply {
                    setOnPreparedListener { mediaPlayer ->
                        controller.durationMs = mediaPlayer.duration.toLong().coerceAtLeast(1L)
                        val position = controller.positionMs.coerceIn(0L, controller.durationMs)
                        controller.completed = position == controller.durationMs
                        if (position > 0L) {
                            // Ignore the player's initial zero until the saved frame is ready.
                            controller.restoring = true
                            mediaPlayer.setOnSeekCompleteListener {
                                controller.restoring = false
                                it.setOnSeekCompleteListener(null)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                mediaPlayer.seekTo(position, MediaPlayer.SEEK_CLOSEST)
                            } else {
                                seekTo(position.toInt())
                            }
                        }
                        if (controller.isPlaying && !controller.completed) {
                            tts.stop()
                            start()
                        } else {
                            controller.isPlaying = false
                            pause()
                        }
                    }
                    setOnCompletionListener {
                        controller.isPlaying = false
                        controller.completed = true
                        controller.pendingSeekTargetMs = null
                        if (controller.durationMs > 0L) {
                            controller.positionMs = controller.durationMs
                        }
                    }
                    val uri = if ("://" in path) Uri.parse(path) else Uri.fromFile(File(path))
                    setVideoURI(uri)
                    controller.videoView = this
                }
            },
            update = { view -> controller.videoView = view },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            onRelease = { view ->
                if (controller.videoView === view) controller.savePosition()
                view.stopPlayback()
                if (controller.videoView === view) controller.videoView = null
            },
        )
    }
}

@Composable
private fun VideoPlaybackControls(
    path: String,
    form: Shape,
    subtitles: List<SubtitleCue>,
    controller: VideoPlaybackController,
    tts: TtsReader,
) {
    val t = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    var isSeeking by remember(path) { mutableStateOf(false) }
    var seekPreviewMs by remember(path) { mutableLongStateOf(0L) }
    var activeCaption by remember(path, subtitles) {
        mutableStateOf(captionFor(subtitles, controller.positionMs))
    }

    fun seekToPosition(targetMs: Long) {
        val view = controller.videoView ?: return
        val maxPos = controller.durationMs.coerceAtLeast(0L)
        val clamped = targetMs.coerceIn(0L, maxPos)
        controller.positionMs = clamped
        controller.completed = maxPos > 0L && clamped >= maxPos
        activeCaption = captionFor(subtitles, clamped)
        controller.pendingSeekTargetMs = clamped
        controller.pendingSeekDeadlineMs = System.currentTimeMillis() + SEEK_SETTLE_MS
        runCatching { view.seekTo(clamped.toInt()) }
    }

    fun restartPlayback() {
        val view = controller.videoView ?: return
        tts.stop()
        isSeeking = false
        controller.pendingSeekTargetMs = 0L
        controller.pendingSeekDeadlineMs = System.currentTimeMillis() + SEEK_SETTLE_MS
        view.seekTo(0)
        view.start()
        controller.isPlaying = true
        controller.completed = false
        controller.positionMs = 0L
        activeCaption = captionFor(subtitles, 0L)
    }

    fun togglePlayPause() {
        val view = controller.videoView ?: return
        when {
            controller.completed -> restartPlayback()
            controller.isPlaying -> {
                view.pause()
                controller.savePosition()
                controller.isPlaying = false
            }
            else -> {
                tts.stop()
                view.start()
                controller.isPlaying = true
            }
        }
    }

    LaunchedEffect(path, subtitles) {
        tts.stop()
        while (true) {
            val view = controller.videoView
            if (view != null && !isSeeking && !controller.restoring) {
                val dur = runCatching { view.duration.toLong() }.getOrNull()
                if (dur != null && dur > 0L) controller.durationMs = dur
                val pos = if (dur != null && dur > 0L) runCatching { view.currentPosition.toLong() }.getOrNull() else null
                if (pos != null && !controller.completed) {
                    val target = controller.pendingSeekTargetMs
                    val settled = target == null ||
                        abs(pos - target) <= 2_000L ||
                        System.currentTimeMillis() >= controller.pendingSeekDeadlineMs
                    if (settled) {
                        controller.pendingSeekTargetMs = null
                        controller.positionMs = pos.coerceIn(0L, controller.durationMs.coerceAtLeast(pos))
                        val cue = captionFor(subtitles, controller.positionMs)
                        if (cue.isNotEmpty() || controller.positionMs > 0L) {
                            activeCaption = cue
                        }
                    }
                } else if (controller.completed && controller.durationMs > 0L) {
                    activeCaption = captionFor(subtitles, controller.durationMs)
                }
            }
            delay(120L)
        }
    }

    Spacer(Modifier.height(6.dp))
    val durationMs = controller.durationMs
    val displayedPositionMs = if (isSeeking) seekPreviewMs else controller.positionMs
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
    val playLabel = if (controller.isPlaying) t.pauseVideo else t.playVideo
    val playIcon = if (controller.isPlaying) AppIcons.Pause else AppIcons.Play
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
