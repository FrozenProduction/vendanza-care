package pt.upca.vendanzacare.ui.medication.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.Locale
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.ui.components.AppDialog
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.OutlineButton
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.RoundButton
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.StatusMessage
import pt.upca.vendanzacare.ui.components.TimeChip
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.EmergencyText
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

private val INTERVAL_OPTIONS = listOf(6, 8, 12, 24)
private val QUICK_DURATION_DAYS = listOf(7, 10, 14)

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
internal fun TimePickerSection(
    onDismiss: () -> Unit,
    initialMinute: Int = 8 * 60,
    title: String? = null,
    onPick: (Int) -> Unit,
) {
    val t = LocalAppStrings.current
    val safeMinute = initialMinute.coerceIn(0, MedicationRules.MINUTES_PER_DAY - 1)
    var typedTime by rememberSaveable(safeMinute) { mutableStateOf(MedicationRules.formatTime(safeMinute)) }
    val minutes = MedicationRules.parseTime(typedTime)
    val timeInvalid = typedTime.isNotBlank() && minutes == null
    val large = largeText()
    val state = rememberTimePickerState(
        initialHour = safeMinute / 60,
        initialMinute = safeMinute % 60,
        is24Hour = true,
    )
    AppDialog(title ?: t.chooseTime, { onDismiss() }) {
        if (large) {
            OutlinedTextField(
                value = typedTime,
                onValueChange = { typedTime = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = true,
                isError = timeInvalid,
                label = { Text(t.timeInMinutes, style = MaterialTheme.typography.bodyMedium) },
                supportingText = {
                    Text(if (timeInvalid) t.invalidTime else t.timeExample, style = MaterialTheme.typography.bodySmall)
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        minutes?.let {
                            onPick(it)
                            onDismiss()
                        }
                    },
                ),
            )
        } else {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimeInput(state = state) }
        }
        PrimaryButton(t.ok, {
            val time = if (large) minutes else state.hour * 60 + state.minute
            time?.let(onPick)
            onDismiss()
        }, enabled = !large || minutes != null)
        OutlineButton(t.cancel, { onDismiss() })
    }
}

@Composable
internal fun EndDatePickerDialog(
    initialIso: String,
    today: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val t = LocalAppStrings.current
    val base = if (MedicationRules.isValidIsoDate(initialIso)) initialIso else today
    val parts = base.split("-")
    var day by rememberSaveable(base) { mutableStateOf(parts.getOrNull(2).orEmpty()) }
    var month by rememberSaveable(base) { mutableStateOf(parts.getOrNull(1).orEmpty()) }
    var year by rememberSaveable(base) { mutableStateOf(parts.firstOrNull().orEmpty()) }
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val candidate = String.format(
        Locale.ROOT,
        "%s-%s-%s",
        year.padStart(4, '0'),
        month.padStart(2, '0'),
        day.padStart(2, '0'),
    )
    val validIso = candidate.takeIf {
        year.length == 4 &&
            year.toIntOrNull() in currentYear..(currentYear + 10) &&
            MedicationRules.isValidIsoDate(it)
    }
    val dateInvalid = day.isNotBlank() && month.isNotBlank() && year.length == 4 && validIso == null

    AppDialog(t.endDateOptional, onDismiss) {
        EndDateField(t.day, day, 1..31, 2) { day = it }
        EndDateField(t.month, month, 1..12, 2) { month = it }
        EndDateField(t.year, year, currentYear..(currentYear + 10), 4) { year = it }
        if (dateInvalid) {
            Text(t.invalidDate, style = MaterialTheme.typography.bodyMedium, color = EmergencyText)
        }
        PrimaryButton(t.save, { validIso?.let(onPick); onDismiss() }, enabled = validIso != null)
        OutlineButton(t.cancel, onDismiss)
    }
}

@Composable
private fun EndDateField(label: String, value: String, range: IntRange, digits: Int, change: (String) -> Unit) {
    val t = LocalAppStrings.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { if (it.length <= digits && it.all(Char::isDigit)) change(it) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        val current = value.toIntOrNull()
        RoundButton(AppIcons.Minus, "${t.decrease} $label", {
            change(((current?.minus(1) ?: range.last).coerceIn(range)).toString())
        })
        RoundButton(AppIcons.Plus, "${t.increase} $label", {
            change(((current?.plus(1) ?: range.first).coerceIn(range)).toString())
        })
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        checked = selected,
        onCheckedChange = { onClick() },
        shape = MaterialTheme.shapes.small,
        color = if (selected) VendanzaBlue else Paper,
        contentColor = if (selected) Paper else MidnightBlue,
        border = if (selected) null else BorderStroke(1.dp, DividerColor),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleSection(
    times: List<Int>,
    changeTimes: (List<Int>) -> Unit,
    onChooseTime: () -> Unit,
    firstDoseMinute: Int,
    onChooseFirstDose: () -> Unit,
    onSelectInterval: (Int) -> Unit,
    endDate: String,
    onEndDateChange: (String) -> Unit,
    onChooseEndDate: () -> Unit,
    suggestedBanner: Boolean = false,
    suggestedEndDateBanner: Boolean = false,
    today: String = CalendarUtils.day(),
) {
    val t = LocalAppStrings.current
    val presets = listOf(8 * 60 to t.morning, 13 * 60 to t.lunch, 20 * 60 to t.dinner, 22 * 60 to t.bedtime)
    val otherTimes = times.filter { h -> presets.none { it.first == h } }
    val matchingInterval = INTERVAL_OPTIONS.firstOrNull { hours ->
        times.isNotEmpty() && times == MedicationRules.generateIntervalTimes(firstDoseMinute, hours)
    }
    val quickDates = QUICK_DURATION_DAYS.map { days -> days to MedicationRules.addDays(today, days) }
    val customEndDateSelected = endDate.isNotBlank() && quickDates.none { it.second == endDate }

    FormStep(3, t.timesStep) {
        if (suggestedBanner && times.isNotEmpty()) {
            StatusMessage(t.suggestedTimesNotice, BlueTone, AppIcons.Info)
            Spacer(Modifier.height(12.dp))
        }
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
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (h in otherTimes) TimeChip(h, onRemove = { changeTimes(times - h) })
            }
        }
        Spacer(Modifier.height(10.dp))
        SecondaryButton(t.otherTime, onChooseTime, icon = AppIcons.Clock)

        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = DividerColor)
        Spacer(Modifier.height(16.dp))

        Text(t.repeatByInterval, style = MaterialTheme.typography.titleSmall, color = MidnightBlue)
        Spacer(Modifier.height(4.dp))
        Text(t.repeatByIntervalHelp, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
        Spacer(Modifier.height(10.dp))
        FlowRow(
            maxItemsInEachRow = 2,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            for (hours in INTERVAL_OPTIONS) {
                OptionChip(
                    label = t.everyHoursLabel(hours),
                    selected = matchingInterval == hours,
                    onClick = { onSelectInterval(hours) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            onClick = onChooseFirstDose,
            shape = MaterialTheme.shapes.small,
            color = BlueTone.background,
            contentColor = VendanzaBlue,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Clock, contentDescription = null, tint = VendanzaBlue, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "${t.firstDose}: ${MedicationRules.formatTime(firstDoseMinute)}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                Icon(AppIcons.Next, contentDescription = null, tint = VendanzaBlue)
            }
        }

        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = DividerColor)
        Spacer(Modifier.height(16.dp))

        Text(t.endDateOptional, style = MaterialTheme.typography.titleSmall, color = MidnightBlue)
        Spacer(Modifier.height(4.dp))
        Text(t.endDateHelp, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
        if (suggestedEndDateBanner && endDate.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            StatusMessage(t.suggestedEndDateNotice, BlueTone, AppIcons.Info)
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OptionChip(
                label = t.noLimit,
                selected = endDate.isBlank(),
                onClick = { onEndDateChange("") },
            )
            for ((days, targetIso) in quickDates) {
                OptionChip(
                    label = t.daysLabel(days),
                    selected = endDate == targetIso,
                    onClick = { onEndDateChange(targetIso) },
                )
            }
            OptionChip(
                label = t.chooseDate,
                selected = customEndDateSelected,
                onClick = onChooseEndDate,
            )
        }
        if (endDate.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            StatusMessage(
                text = t.takeUntilLabel(MedicationRules.formatDate(endDate)),
                tone = TealTone,
                icon = AppIcons.CalendarUtils,
            )
        }
    }
}
