package pt.upca.vendanzacare.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.models.NationalContacts
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.EmergencyBackground
import pt.upca.vendanzacare.ui.theme.EmergencyBorder
import pt.upca.vendanzacare.ui.theme.EmergencyText
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.openDialer

@Composable
fun EmergencyBanner112(modifier: Modifier = Modifier, onMoreContacts: (() -> Unit)? = null) {
    val context = LocalContext.current
    val t = LocalAppStrings.current
    val form = MaterialTheme.shapes.large
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = form,
        color = EmergencyBackground,
        border = BorderStroke(1.5.dp, EmergencyBorder),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .sideStripe(EmergencyText, 5.dp)
                .padding(start = 21.dp, end = 18.dp, top = 18.dp, bottom = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIcon(AppIcons.Phone, Tone(EmergencyBackground, EmergencyText), size = 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.helpNow, style = MaterialTheme.typography.titleMedium, color = EmergencyText)
                    Text(t.helpNowText, style = MaterialTheme.typography.bodyMedium, color = EmergencyText)
                }
            }
            Spacer(Modifier.padding(top = 14.dp))
            PrimaryButton(
                text = t.call112,
                onClick = { openDialer(context, NationalContacts.EMERGENCY_112) },
                icon = AppIcons.Phone,
                background = EmergencyText,
            )
            Spacer(Modifier.height(12.dp))
            // Keep secondary numbers on a white sub-container for legibility.
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Paper,
                border = BorderStroke(1.dp, EmergencyBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 14.dp)) {
                    ActionLink(t.callSns24, { openDialer(context, NationalContacts.SNS24_DIAL) }, AppIcons.Phone)
                    if (onMoreContacts != null) {
                        HorizontalDivider(color = DividerColor)
                        ActionLink(t.otherContacts, onMoreContacts, AppIcons.Person)
                    }
                }
            }
        }
    }
}
