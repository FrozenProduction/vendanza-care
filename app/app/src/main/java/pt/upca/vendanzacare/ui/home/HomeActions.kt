package pt.upca.vendanzacare.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.components.AppCard
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.CircleIcon
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.SquareIcon
import pt.upca.vendanzacare.ui.components.TouchTarget
import pt.upca.vendanzacare.ui.components.sideStripe
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.CareTeal
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.util.LocalAppStrings

/** Explains the empty schedule and offers a next action. */
@Composable
internal fun InvitationCard(title: String, text: String, button: String, icon: ImageVector, onClick: () -> Unit) {
    AppCard(padding = PaddingValues(22.dp)) {
        CircleIcon(icon, BlueTone, size = 60.dp)
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MidnightBlue)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
        val add = icon == AppIcons.Pill
        PrimaryButton(text = button, onClick = onClick, icon = AppIcons.Plus.takeIf { add }, arrow = !add)
    }
}

/** A 1-tap shortcut to the offline Emergency Medication Card & QR code. */
@Composable
internal fun EmergencyCardBanner(onClick: () -> Unit) {
    val t = LocalAppStrings.current
    val form = MaterialTheme.shapes.large
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = form,
        color = BlueTone.background,
        border = BorderStroke(1.dp, VendanzaBlue.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget)
                .sideStripe(VendanzaBlue, 4.dp)
                .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SquareIcon(
                AppIcons.Shield,
                Tone(Paper, BlueTone.ink),
                size = 40.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(t.emergencyCardButton, style = MaterialTheme.typography.titleSmall, color = MidnightBlue)
                Text(t.emergencyCardSubtitle, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
            }
            Icon(AppIcons.Next, contentDescription = null, tint = BlueTone.ink, modifier = Modifier.size(18.dp))
        }
    }
}

/** A shortcut to the questions prepared for a consultation. */
@Composable
internal fun QuestionsBanner(onClick: () -> Unit) {
    val t = LocalAppStrings.current
    val form = MaterialTheme.shapes.large
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = form,
        color = TealTone.background,
        border = BorderStroke(1.dp, CareTeal.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget)
                .sideStripe(CareTeal, 4.dp)
                .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SquareIcon(
                AppIcons.Question,
                Tone(Paper, TealTone.ink),
                size = 40.dp,
            )
            Spacer(Modifier.width(14.dp))
            Text(
                t.questionsForProfessionals,
                style = MaterialTheme.typography.titleSmall,
                color = MidnightBlue,
                modifier = Modifier.weight(1f),
            )
            Icon(AppIcons.Next, contentDescription = null, tint = TealTone.ink, modifier = Modifier.size(18.dp))
        }
    }
}
