package pt.upca.vendanzacare.ui.guides.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.models.GuideChecklist
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.SectionTitle
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader

@Composable
internal fun GuideChecklistCard(
    checklist: GuideChecklist,
    checked: Set<Int>,
    onChange: (Set<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalAppStrings.current
    val reader = LocalTtsReader.current
    val items = checklist.items
    val progress = t.checklistProgress(checked.size, items.size)
    val readout = buildString {
        appendLine(checklist.title)
        appendLine(progress)
        items.forEachIndexed { index, text ->
            appendLine(text + " " + if (index in checked) t.itemChecked else t.itemUnchecked)
        }
    }
    GroupedCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(checklist.title)
            Text(progress, style = MaterialTheme.typography.titleSmall, color = VendanzaBlue)
            ListenButton(readout, "guide-checklist", Modifier.align(Alignment.End))
            items.forEachIndexed { index, text ->
                HorizontalDivider(color = DividerColor)
                val selected = index in checked
                Row(
                    Modifier.fillMaxWidth()
                        .toggleable(value = selected, role = Role.Checkbox) {
                            reader.stop()
                            onChange(if (it) checked + index else checked - index)
                        }
                        .heightIn(min = 56.dp)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = VendanzaBlue, uncheckedColor = MidnightBlue, checkmarkColor = Paper,
                        ),
                    )
                    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
                }
            }
            if (checked.isNotEmpty()) {
                SecondaryButton(t.resetChecklist, onClick = {
                    reader.stop()
                    onChange(emptySet())
                })
            }
        }
    }
}
