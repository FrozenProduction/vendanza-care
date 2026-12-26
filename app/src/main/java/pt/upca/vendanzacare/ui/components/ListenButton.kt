package pt.upca.vendanzacare.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DisabledDarkBackground
import pt.upca.vendanzacare.ui.theme.DisabledDarkBorder
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryTextOnDark
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader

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
    val speaking = reader.speaking == key
    val background = when {
        speaking -> if (onDark) Paper else tone.ink
        onDark -> Color.White.copy(alpha = 0.16f)
        onTinted -> Paper
        else -> tone.background
    }
    val ink = when {
        speaking -> if (onDark) MidnightBlue else Color.White
        onDark -> Color.White
        else -> tone.ink
    }
    val borderColor = when {
        speaking -> null
        onDark -> BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
        onTinted -> BorderStroke(1.dp, DividerColor)
        else -> null
    }
    val disabledBackground = if (onDark) DisabledDarkBackground else DisabledBackground
    val disabledInk = if (onDark) SecondaryTextOnDark else DisabledInk
    val disabledBorder = when {
        onDark -> BorderStroke(1.dp, DisabledDarkBorder)
        else -> BorderStroke(1.dp, DividerColor)
    }
    ButtonBase(
        onClick = { if (speaking) reader.stop() else reader.speak(text, key) },
        modifier = modifier.semantics { if (!reader.available) stateDescription = t.voiceUnavailable },
        background = background,
        ink = ink,
        enabled = reader.available,
        borderColor = if (reader.available) borderColor else disabledBorder,
        disabledColors = disabledBackground to disabledInk,
        padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(if (speaking) AppIcons.Stop else AppIcons.Listen, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (speaking) t.stop else t.listen,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
