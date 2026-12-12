package pt.upca.vendanzacare.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.CircleIcon
import pt.upca.vendanzacare.ui.components.LabelChip
import pt.upca.vendanzacare.ui.components.MedicationPhoto
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.theme.DoseGradient
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.util.LocalAppStrings

@Composable
internal fun DoseCard(
    medications: List<Medication>,
    time: Int,
    triggerTime: String,
    onOpenMedications: () -> Unit,
    onTake: (() -> Unit)? = null,
) {
    val t = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(DoseGradient)
            .padding(22.dp),
    ) {
        LabelChip(
            if (onTake != null) t.doseDue else t.nextDose,
            background = Color.White.copy(alpha = 0.12f),
            ink = Color.White,
        )
        Spacer(Modifier.height(10.dp))
        Text(MedicationRules.formatTime(time), style = MaterialTheme.typography.displayMedium, color = Color.White)
        Text(triggerTime, style = MaterialTheme.typography.bodyLarge, color = Color.White)

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.25f))
        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (m in medications.take(4)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (m.photo != null) {
                        MedicationPhoto(uri = m.photo, modifier = Modifier.size(48.dp), form = CircleShape)
                    } else {
                        CircleIcon(AppIcons.Pill, Tone(Color.White.copy(alpha = 0.18f), Color.White), size = 48.dp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        if (m.dose.isNotBlank()) {
                            Text(m.dose, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        if (onTake != null) {
            PrimaryButton(text = t.markedTaken, onClick = onTake, icon = AppIcons.Check, background = Paper, ink = VendanzaBlue)
        } else {
            PrimaryButton(
                text = t.viewMedications,
                onClick = onOpenMedications,
                background = Paper,
                ink = VendanzaBlue,
                arrow = true,
            )
        }
    }
}
