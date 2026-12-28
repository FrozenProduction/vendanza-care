package pt.upca.vendanzacare.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import pt.upca.vendanzacare.ui.theme.EmergencyText
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

/** Title, content and actions share one scroll viewport, including with the keyboard open. */
@Composable
fun AppDialog(
    title: String,
    close: () -> Unit,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = close) {
        Surface(shape = MaterialTheme.shapes.large, color = Paper) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DialogTitleRow(title = title, headerAction = headerAction)
                content()
            }
        }
    }
}

@Composable
internal fun DialogTitleRow(
    title: String,
    headerAction: (@Composable () -> Unit)? = null,
) {
    when {
        headerAction == null -> Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        largeText() -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    headerAction()
                }
            }
        }
        else -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                headerAction()
            }
        }
    }
}

@Composable
fun DeleteMedicationDialog(
    medicationName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalAppStrings.current
    AppDialog(t.deletionTitleFor(medicationName), onDismiss) {
        Text(t.deletionText, style = MaterialTheme.typography.bodyLarge)
        PrimaryButton(t.delete, onConfirm, background = EmergencyText)
        OutlineButton(t.cancel, onDismiss)
    }
}
