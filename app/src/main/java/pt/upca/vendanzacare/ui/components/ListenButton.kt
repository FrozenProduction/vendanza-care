package pt.upca.vendanzacare.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DisabledDarkBackground
import pt.upca.vendanzacare.ui.theme.DisabledDarkBorder
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryTextOnDark
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader

private val ListenChipShape = RoundedCornerShape(12.dp)
private val ListenDarkBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
private val ListenDisabledDarkBorder = BorderStroke(1.dp, DisabledDarkBorder)
private val ListenDarkFill = Color.White.copy(alpha = 0.12f)
private val ListenColorSpec = tween<Color>(150)

/** Compact, calm editorial chip for TTS readout inside a >= 48x48 dp accessible touch target. */
@Composable
fun ListenButton(
    text: String,
    key: String,
    modifier: Modifier = Modifier,
    tone: Tone = BlueTone,
    onDark: Boolean = false,
    onTinted: Boolean = false,
) {
    val reader = LocalTtsReader.current
    val t = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val speaking = reader.speaking == key
    val available = reader.available

    val targetBackground = when {
        !available -> if (onDark) DisabledDarkBackground else DisabledBackground
        speaking -> if (onDark) Paper else tone.ink
        onDark -> ListenDarkFill
        else -> Paper
    }
    val targetInk = when {
        !available -> if (onDark) SecondaryTextOnDark else DisabledInk
        speaking -> if (onDark) MidnightBlue else Color.White
        onDark -> Color.White
        else -> tone.ink
    }
    val border = remember(available, speaking, onDark, onTinted, tone.ink) {
        when {
            !available -> if (onDark) ListenDisabledDarkBorder else DividerBorder
            speaking -> null
            onDark -> ListenDarkBorder
            onTinted -> DividerBorder
            else -> BorderStroke(1.dp, tone.ink.copy(alpha = 0.28f))
        }
    }

    val background by animateColorAsState(targetBackground, ListenColorSpec, label = "listenBg")
    val ink by animateColorAsState(targetInk, ListenColorSpec, label = "listenInk")

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                if (!available) {
                    stateDescription = t.voiceUnavailable
                } else if (speaking) {
                    stateDescription = t.stop
                }
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = available,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (speaking) reader.stop() else reader.speak(text, key)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 38.dp)
                .clip(ListenChipShape)
                .background(background)
                .then(if (border != null) Modifier.border(border, ListenChipShape) else Modifier)
                .indication(interaction, ripple(bounded = true, color = ink))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (speaking) AppIcons.Stop else AppIcons.Listen,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(if (speaking) 16.dp else 18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (speaking) t.stop else t.listen,
                style = MaterialTheme.typography.labelMedium,
                color = ink,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
