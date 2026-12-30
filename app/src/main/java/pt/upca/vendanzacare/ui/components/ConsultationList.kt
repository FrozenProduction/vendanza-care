package pt.upca.vendanzacare.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

@Composable
fun ConsultationList(
    title: String,
    lines: List<Pair<String, String>>,
    identity: String = "",
    onShare: (() -> Unit)? = null,
    close: () -> Unit,
) {
    val t = LocalAppStrings.current
    val reading = (listOf(title, identity) + lines.flatMap { listOf(it.first, it.second) })
        .filter(String::isNotBlank).joinToString(". ")
    AppDialog(
        title = title,
        close = close,
        headerAction = { ListenButton(reading, "lista-consulta") },
    ) {
        if (identity.isNotBlank()) Text(identity, style = MaterialTheme.typography.titleMedium)
        for ((name, detail) in lines) {
            HorizontalDivider(color = DividerColor)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodyLarge, color = SecondaryText)
            }
        }
        if (onShare != null && lines.isNotEmpty()) {
            SecondaryButton(t.shareQuestionsAction, onShare, icon = AppIcons.Share)
        }
        PrimaryButton(t.close, close)
    }
}
