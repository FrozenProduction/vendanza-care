package pt.upca.vendanzacare.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.SurfaceSubtle
import pt.upca.vendanzacare.ui.theme.Tone

// Primary, secondary and outline buttons share ButtonBase. Raised buttons move down when pressed.

internal val DisabledBackground = SurfaceSubtle

internal val DisabledInk = SecondaryText

private val PressScaleSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

private val PressOffsetSpring = spring<Dp>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

private val RoundButtonPaperBorder = BorderStroke(1.dp, DividerColor)

@Composable
internal fun ButtonBase(
    onClick: () -> Unit,
    modifier: Modifier,
    background: Color,
    ink: Color,
    enabled: Boolean,
    elevation: Boolean = false,
    borderColor: BorderStroke? = null,
    disabledColors: Pair<Color, Color> = DisabledBackground to DisabledInk,
    padding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = PressScaleSpring,
        label = "buttonScale",
    )
    val raised = elevation && enabled
    val offset by animateDpAsState(
        targetValue = if (pressed && raised) ButtonElevation - 1.dp else 0.dp,
        animationSpec = PressOffsetSpring,
        label = "pressOffset",
    )
    val baseColor = remember(background) { lerp(background, Color.Black, 0.3f) }
    val scaleModifier = if (scale != 1f) {
        Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    } else {
        Modifier
    }
    val offsetModifier = if (offset != 0.dp) {
        Modifier.graphicsLayer { translationY = offset.toPx() }
    } else {
        Modifier
    }

    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .then(scaleModifier)
            .padding(bottom = if (elevation) ButtonElevation else 0.dp)
            .drawBehind {
                if (raised) {
                    drawRoundRect(
                        color = baseColor,
                        topLeft = Offset(0f, ButtonElevation.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(size.height / 2),
                    )
                }
            },
    ) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            enabled = enabled,
            shape = CircleShape,
            color = if (enabled) background else disabledColors.first,
            contentColor = if (enabled) ink else disabledColors.second,
            border = borderColor,
            interactionSource = interaction,
            modifier = offsetModifier.heightIn(min = TouchTarget),
        ) {
            Row(
                modifier = Modifier.padding(padding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

private val ButtonElevation = 3.dp

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: ImageVector? = null,
    background: Color = MaterialTheme.colorScheme.primary,
    ink: Color = Color.White,
    enabled: Boolean = true,
    arrow: Boolean = false,
) {
    ButtonBase(onClick, modifier, background, ink, enabled, elevation = true) { ButtonContent(text, icon, arrow) }
}

/** A flat secondary action with an optional [borderColor] for use on tinted surfaces. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: ImageVector? = null,
    tone: Tone = BlueTone,
    enabled: Boolean = true,
    arrow: Boolean = false,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
) {
    ButtonBase(
        onClick, modifier, tone.background, tone.ink, enabled,
        borderColor = borderColor?.let { BorderStroke(1.5.dp, it) },
        padding = contentPadding,
    ) { ButtonContent(text, icon, arrow) }
}

/** An outlined action with a transparent background and a matching label and border. */
@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: ImageVector? = null,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    ButtonBase(
        onClick, modifier, Color.Transparent, color, enabled = true,
        borderColor = BorderStroke(1.5.dp, color),
        padding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
    ) { ButtonContent(text, icon, arrow = false) }
}

@Composable
private fun RowScope.ButtonContent(text: String, icon: ImageVector?, arrow: Boolean) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
    }
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f, fill = false),
    )
    if (arrow) {
        Spacer(Modifier.width(8.dp))
        Icon(AppIcons.Next, contentDescription = null, modifier = Modifier.size(20.dp))
    }
}

/** A choice tile with an icon, a label and optional detail, used for camera and gallery actions. */
@Composable
fun LargeButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    tone: Tone = BlueTone,
    highlight: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = PressScaleSpring,
        label = "buttonScale",
    )
    val background = if (highlight) tone.ink else tone.background
    val ink = if (highlight) Color.White else MidnightBlue
    val scaleModifier = if (scale != 1f) {
        Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    } else {
        Modifier
    }
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = MaterialTheme.shapes.large,
        color = background,
        contentColor = ink,
        interactionSource = interaction,
        modifier = modifier
            .then(scaleModifier)
            .heightIn(min = 132.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircleIcon(
                icon,
                if (highlight) Tone(Color.White.copy(alpha = 0.2f), Color.White) else Tone(Paper, tone.ink),
                size = 56.dp,
            )
            Spacer(Modifier.height(12.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    color = if (highlight) Color.White else SecondaryText,
                )
            }
        }
    }
}

/** Round icon-only button, 56 dp. Always has a spoken label. */
@Composable
fun RoundButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Paper,
    ink: Color = MidnightBlue,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = background,
        contentColor = ink,
        border = if (background == Paper) RoundButtonPaperBorder else null,
        modifier = modifier.size(TouchTarget),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(24.dp))
        }
    }
}

/** An inline navigation row with a full-width touch target. */
@Composable
fun ActionLink(text: String, onClick: () -> Unit, icon: ImageVector) {
    Surface(onClick = onClick, color = Color.Transparent, contentColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget)) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(AppIcons.Next, null, modifier = Modifier.size(18.dp))
        }
    }
}
