package pt.upca.vendanzacare.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.models.GuestImportSummary
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.util.LocalAppStrings

/** Confirmation dialog for explicitly copying local guest data into the signed-in account. */
@Composable
fun GuestImportConfirmDialog(
    summary: GuestImportSummary,
    importing: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalAppStrings.current
    val summaryText = t.guestImportSummaryText(summary)
    AppDialog(
        title = t.guestImportConfirmTitle,
        close = { if (!importing) onDismiss() },
    ) {
        if (summaryText.isNotBlank()) {
            Text(summaryText, style = MaterialTheme.typography.titleSmall, color = MidnightBlue)
        }
        Text(t.guestImportConfirmBody, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
        if (importing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(color = VendanzaBlue, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Text(t.guestImportInProgress, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
            }
        } else {
            PrimaryButton(
                text = t.guestImportConfirmAction,
                onClick = onConfirm,
                icon = AppIcons.Import,
            )
            OutlineButton(text = t.cancel, onClick = onDismiss)
        }
    }
}
