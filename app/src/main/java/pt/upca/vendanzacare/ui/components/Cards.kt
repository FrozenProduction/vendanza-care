package pt.upca.vendanzacare.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.WarningBackground
import pt.upca.vendanzacare.ui.theme.WarningBorder
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

/** Shared horizontal inset for screen content. */
val PageMargin = 20.dp

/** Default minimum touch target for interactive controls. */
val TouchTarget = 56.dp

internal val DividerBorder = BorderStroke(1.dp, DividerColor)
internal val WarningCardBorder = BorderStroke(1.dp, WarningBorder)

/** A card with an optional click action and a thin border on white surfaces. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    color: Color = Paper,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val borderColor = if (color == Paper) DividerBorder else null
    val body: @Composable () -> Unit = { Column(Modifier.padding(padding), content = content) }
    if (onClick != null) {
        // Scale the card down while pressed without allocating a render layer while idle.
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(if (pressed) 0.985f else 1f, label = "cardScale")
        val scaleModifier = if (scale != 1f) {
            Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        } else {
            Modifier
        }
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            modifier = modifier
                .then(scaleModifier)
                .fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = color,
            border = borderColor,
            content = body,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = color,
            border = borderColor,
            content = body,
        )
    }
}

@Composable
fun GroupedCard(
    modifier: Modifier = Modifier,
    color: Color = Paper,
    borderColor: Color = DividerColor,
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = remember(borderColor) {
        if (borderColor == DividerColor) DividerBorder else BorderStroke(1.dp, borderColor)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = color,
        border = border,
    ) {
        Column(content = content)
    }
}

/** Draw a full-height accent along the left edge of a grouped row. */
fun Modifier.sideStripe(color: Color, width: Dp = 4.dp): Modifier = drawBehind {
    drawRect(color = color, size = Size(width.toPx(), size.height))
}

/** Circular tinted icon badge used on rows and action tiles. */
@Composable
fun CircleIcon(icon: ImageVector, tone: Tone, modifier: Modifier = Modifier, size: Dp = 52.dp) {
    Box(
        modifier = modifier
            .size(size)
            .background(tone.background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tone.ink, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun SquareIcon(icon: ImageVector, tone: Tone, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier = modifier
            .size(size)
            .background(tone.background, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tone.ink, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
fun LabelChip(text: String, background: Color, ink: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = ink,
        modifier = modifier
            .background(background, CircleShape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
fun StatusMessage(text: String, tone: Tone, icon: ImageVector) {
    Surface(color = tone.background, contentColor = tone.ink, shape = MaterialTheme.shapes.small) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, modifier = Modifier.size(22.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun HighlightCard(
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector = AppIcons.Alert,
    action: Pair<String, () -> Unit>? = null,
) {
    val form = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = WarningBackground,
        shape = form,
        border = WarningCardBorder,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .sideStripe(WarningText, 4.dp)
                .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        ) {
            Icon(icon, contentDescription = null, tint = WarningText, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = WarningText)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = WarningText)
                if (action != null) {
                    TextButton(
                        onClick = action.second,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = TouchTarget),
                    ) {
                        Text(action.first, style = MaterialTheme.typography.labelLarge, color = WarningText)
                    }
                }
            }
        }
    }
}

/** A single time of day, as a pill with a clock. With [onRemove] it gets an ✕ and becomes a removable chip. */
@Composable
fun TimeChip(time: Int, modifier: Modifier = Modifier, tone: Tone = BlueTone, onRemove: (() -> Unit)? = null) {
    val t = LocalAppStrings.current
    val text = MedicationRules.formatTime(time)
    Row(
        modifier = modifier
            .background(tone.background, CircleShape)
            .padding(start = 12.dp, end = if (onRemove == null) 14.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Clock, contentDescription = null, tint = tone.ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = tone.ink,
            modifier = Modifier.padding(vertical = 7.dp),
        )
        if (onRemove != null) {
            Surface(onClick = onRemove, shape = CircleShape, color = Color.Transparent, modifier = Modifier.size(TouchTarget)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        AppIcons.Close,
                        contentDescription = t.removeTimeLabel(text),
                        tint = tone.ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** Empty state: a picture, what is missing, and what to do next. */
@Composable
fun EmptyState(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = AppIcons.Info,
    tone: Tone = BlueTone,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircleIcon(icon, tone, size = 96.dp)
        Spacer(Modifier.padding(top = 4.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MidnightBlue, textAlign = TextAlign.Center)
        Text(
            detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.padding(top = 6.dp))
            action()
        }
    }
}

@Composable
fun PrivacyNote(text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(AppIcons.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
