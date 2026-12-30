package pt.upca.vendanzacare.ui.medication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.models.CompatibilityNote
import pt.upca.vendanzacare.models.CompatibilityReport
import pt.upca.vendanzacare.models.CompatibilitySeverity
import pt.upca.vendanzacare.models.ReadingSource
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.components.ActionLink
import pt.upca.vendanzacare.ui.components.AppDialog
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.LabelChip
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.StatusMessage
import pt.upca.vendanzacare.ui.components.sideStripe
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.GreenTone
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.WarningBackground
import pt.upca.vendanzacare.ui.theme.WarningBorder
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

/** Displays the results of the AI / offline medication compatibility & timing check with safety disclaimer. */
@Composable
internal fun CompatibilityDialog(
    state: ResultWrapper<CompatibilityReport>,
    onClose: () -> Unit,
    onEnableCloudAi: (() -> Unit)? = null,
) {
    val t = LocalAppStrings.current
    val successReport = (state as? ResultWrapper.Success)?.data
    val cloudReport = successReport?.source == ReadingSource.CLOUD_AI
    val emptyMessage = if (cloudReport) t.compatibilityNoIssues else t.compatibilityOfflineNoDuplicates
    val sourceLabel = successReport?.let {
        if (cloudReport) t.compatibilityCloudSource else t.compatibilityOfflineSource
    }
    val spoken = if (successReport != null && sourceLabel != null) {
        buildList {
            add(t.compatibilityTitle)
            add(sourceLabel)
            if (successReport.notes.isEmpty()) {
                add(emptyMessage)
            } else {
                for (note in successReport.notes) {
                    add(note.title)
                    add(note.detail)
                }
            }
            if (!cloudReport && onEnableCloudAi != null) add(t.cloudAiCheckNotice)
            add(t.compatibilityDisclaimer)
        }.joinToString(". ")
    } else {
        null
    }

    AppDialog(
        title = t.compatibilityTitle,
        close = onClose,
        headerAction = spoken?.let { { ListenButton(it, "compatibilidade") } },
    ) {
        when (state) {
            ResultWrapper.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), color = VendanzaBlue)
                    Text(t.checkingCompatibility, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
                }
            }
            is ResultWrapper.Error -> {
                StatusMessage(t.messageFor(state.reason), BlueTone, AppIcons.Info)
                PrimaryButton(t.close, onClose)
            }
            is ResultWrapper.Success -> {
                val report = state.data
                LabelChip(
                    text = sourceLabel.orEmpty(),
                    background = if (cloudReport) BlueTone.background else TealTone.background,
                    ink = if (cloudReport) BlueTone.ink else TealTone.ink,
                )

                if (report.notes.isEmpty()) {
                    if (cloudReport) {
                        StatusMessage(emptyMessage, GreenTone, AppIcons.Check)
                    } else {
                        StatusMessage(emptyMessage, BlueTone, AppIcons.Info)
                    }
                } else {
                    for (note in report.notes) {
                        CompatibilityNoteCard(note)
                    }
                }

                if (!cloudReport && onEnableCloudAi != null) {
                    Text(t.cloudAiCheckNotice, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                    ActionLink(t.enableCloudAiInline, onEnableCloudAi, AppIcons.Globe)
                }
                StatusMessage(t.compatibilityDisclaimer, BlueTone, AppIcons.Info)
                PrimaryButton(t.close, onClose)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompatibilityNoteCard(note: CompatibilityNote) {
    val attention = note.severity == CompatibilitySeverity.ATTENTION
    val background = if (attention) WarningBackground else Paper
    val border = if (attention) WarningBorder else DividerColor
    val accent = if (attention) WarningText else VendanzaBlue
    val icon = if (attention) AppIcons.Alert else AppIcons.Info

    Surface(
        color = background,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sideStripe(accent, 4.dp)
                .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(note.title, style = MaterialTheme.typography.titleSmall, color = accent)
            }
            if (note.medications.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (med in note.medications) {
                        LabelChip(
                            text = med,
                            background = Paper,
                            ink = MidnightBlue,
                        )
                    }
                }
            }
            Text(
                text = note.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = if (attention) WarningText else SecondaryText,
            )
        }
    }
}
