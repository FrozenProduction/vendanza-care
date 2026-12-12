package pt.upca.vendanzacare.ui.medication.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.ui.components.AppDialog
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.OutlineButton
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.TimeChip
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

@Composable
internal fun TimeToggle(label: String, time: Int, checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // The toggleable surface exposes the time and selection state to TalkBack.
    Surface(
        checked = checked,
        onCheckedChange = { onClick() },
        shape = MaterialTheme.shapes.medium,
        color = if (checked) VendanzaBlue else Paper,
        contentColor = if (checked) Paper else MidnightBlue,
        border = if (checked) null else BorderStroke(1.dp, DividerColor),
        modifier = modifier.heightIn(min = 64.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = Paper,
                border = if (checked) null else BorderStroke(2.dp, SecondaryText),
                modifier = Modifier.size(26.dp),
            ) {
                if (checked) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Check, contentDescription = null, tint = VendanzaBlue, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(MedicationRules.formatTime(time), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimePickerSection(onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val t = LocalAppStrings.current
    var typedTime by rememberSaveable { mutableStateOf("08:00") }
    val minutes = MedicationRules.parseTime(typedTime)
    val large = largeText()
    val state = rememberTimePickerState(initialHour = 8, initialMinute = 0, is24Hour = true)
    AppDialog(t.chooseTime, { onDismiss() }) {
        if (large) OutlinedTextField(typedTime, { typedTime = it }, Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge, singleLine = true,
            label = { Text(t.timeInMinutes, style = MaterialTheme.typography.bodyMedium) },
            supportingText = { Text(t.timeExample, style = MaterialTheme.typography.bodySmall) })
        else Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimeInput(state = state) }
        PrimaryButton(t.ok, {
            val time = if (large) minutes else state.hour * 60 + state.minute
            time?.let(onPick)
            onDismiss()
        }, enabled = !large || minutes != null)
        OutlineButton(t.cancel, { onDismiss() })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleSection(times: List<Int>, changeTimes: (List<Int>) -> Unit, onChooseTime: () -> Unit) {
    val t = LocalAppStrings.current
    val presets = listOf(8 * 60 to t.morning, 13 * 60 to t.lunch, 20 * 60 to t.dinner, 22 * 60 to t.bedtime)
    val otherTimes = times.filter { h -> presets.none { it.first == h } }
    FormStep(3, t.timesStep) {
        Text(t.timesHelp, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
        Spacer(Modifier.height(12.dp))
        FlowRow(
            maxItemsInEachRow = if (largeText()) 1 else 2,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            for ((time, label) in presets) {
                val checked = time in times
                TimeToggle(
                    label = label,
                    time = time,
                    checked = checked,
                    onClick = { changeTimes(if (checked) times - time else times + time) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (otherTimes.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (h in otherTimes) TimeChip(h, onRemove = { changeTimes(times - h) })
            }
        }
        Spacer(Modifier.height(10.dp))
        SecondaryButton(t.otherTime, onChooseTime, icon = AppIcons.Clock)
    }
}
