package pt.upca.vendanzacare.ui.medication

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.delay
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.MedicationOverlap
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.ConsultationList
import pt.upca.vendanzacare.ui.components.EmptyState
import pt.upca.vendanzacare.ui.components.HighlightCard
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.MedicationPhoto
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.PrivacyNote
import pt.upca.vendanzacare.ui.components.ScreenTitle
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.SquareIcon
import pt.upca.vendanzacare.ui.components.TimeChip
import pt.upca.vendanzacare.ui.components.sideStripe
import pt.upca.vendanzacare.ui.theme.CareTeal
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.WarningBorder
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.PreviewTheme

private data class Duplicate(val other: String, val ingredient: String, val displayIngredient: String) {
    /** Avoid repeating the ingredient when the other medication name already starts with it. */
    val nameIncludesIngredient: Boolean get() = MedicationRules.normalize(other).startsWith(ingredient)
}

/** A local consultation list with the shared ingredient identified on each affected medicine. */
@Composable
fun MedicationListView(
    medications: List<Medication>,
    overlaps: List<MedicationOverlap>,
    name: String,
    dateOfBirth: String,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val context = LocalContext.current
    var remindersEnabled by remember { mutableStateOf(notificationsEnabled(context)) }
    // Poll while reminders are disabled so the warning clears after a change in Android settings.
    LaunchedEffect(remindersEnabled) {
        while (!remindersEnabled) {
            delay(1_500L)
            remindersEnabled = notificationsEnabled(context)
        }
    }

    var showList by remember { mutableStateOf(false) }
    MedicationListViewContent(medications, overlaps, name, dateOfBirth, onAdd, onOpen,
        remindersEnabled, showList, { showList = it }, { openNotificationSettings(context) })
}

@Composable
fun MedicationListViewContent(
    medications: List<Medication>,
    overlaps: List<MedicationOverlap>,
    name: String,
    dateOfBirth: String,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    remindersEnabled: Boolean,
    showList: Boolean,
    onShowList: (Boolean) -> Unit,
    onNotificationSettings: () -> Unit,
) {
    val t = LocalAppStrings.current
    val duplicates: Map<String, List<Duplicate>> = remember(overlaps) {
        overlaps
            .flatMap { s ->
                listOf(s.a.id to Duplicate(s.b.name, s.ingredient, s.displayIngredient), s.b.id to Duplicate(s.a.name, s.ingredient, s.displayIngredient))
            }
            .groupBy({ it.first }, { it.second })
    }

    val identity = listOf(name, MedicationRules.formatDate(dateOfBirth)).filter(String::isNotBlank).joinToString(" · ")
    val lines = medications.map { m ->
        m.name to listOf(
            listOf(m.activeIngredient, m.strength, m.form).filter(String::isNotBlank).joinToString(" · "),
            m.dose, m.times.joinToString(" · ") { MedicationRules.formatTime(it) }.ifBlank { t.noTimes }, m.note,
        ).filter(String::isNotBlank).joinToString("\n")
    }
    val text = (listOf(t.myMedication, identity) + lines.flatMap { listOf(it.first, it.second) }).joinToString(". ")
    if (showList) ConsultationList(t.myMedication, lines, identity) { onShowList(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        // Keep the list actions together in the header.
        item {
            Column(Modifier.fillMaxWidth().background(Paper)) {
                ScreenTitle(
                    title = t.myMedication,
                    subtitle = t.medicationCount(medications.size),
                    horizontalInset = PageMargin,
                ) { ListenButton(text, "medicacao") }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    t.addMedication,
                    onAdd,
                    icon = AppIcons.Plus,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
                )
                if (medications.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(
                        t.shareList,
                        { onShowList(true) },
                        icon = AppIcons.Share,
                        tone = TealTone,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(VendanzaBlue))
            }
        }

        if (medications.isNotEmpty() && !remindersEnabled) {
            item {
                HighlightCard(
                    text = t.remindersDisabled,
                    icon = AppIcons.Bell,
                    action = t.enableNotifications to onNotificationSettings,
                    modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = 16.dp),
                )
            }
        }

        if (medications.isEmpty()) {
            item {
                EmptyState(
                    title = t.emptyListTitle,
                    detail = t.emptyListText,
                    icon = AppIcons.Pill,
                    modifier = Modifier.padding(horizontal = PageMargin, vertical = 24.dp),
                )
            }
        }

        items(medications, key = { it.id }) { medication ->
            MedicationCard(
                medication = medication,
                duplicates = duplicates[medication.id].orEmpty(),
                onOpen = { onOpen(medication.id) },
                modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = 12.dp),
            )
        }

        item { PrivacyNote(t.listOnPhoneOnly, Modifier.padding(top = 16.dp)) }
    }
}

/** The side stripe highlights ingredient overlap first, then distinguishes scheduled and unscheduled medication. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicationCard(
    medication: Medication,
    duplicates: List<Duplicate>,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalAppStrings.current
    val tone = TealTone
    val state = when {
        duplicates.isNotEmpty() -> WarningText
        medication.times.isNotEmpty() -> CareTeal
        else -> SecondaryText
    }
    Surface(
        onClick = onOpen,
        color = Paper,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, if (duplicates.isNotEmpty()) WarningBorder else DividerColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .sideStripe(state, 5.dp)
                .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                if (medication.photo != null) {
                    MedicationPhoto(uri = medication.photo, modifier = Modifier.size(60.dp))
                } else if (!largeText()) {
                    // Hide the placeholder at large text sizes to leave room for the name.
                    SquareIcon(AppIcons.Pill, tone, size = 48.dp)
                }
                if (medication.photo != null || !largeText()) Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(medication.name, style = MaterialTheme.typography.titleMedium, color = MidnightBlue)
                    val meta = listOf(medication.activeIngredient, medication.strength, medication.form)
                        .filter(String::isNotBlank).joinToString(" · ")
                    if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                    if (medication.dose.isNotBlank()) {
                        Text(medication.dose, style = MaterialTheme.typography.titleSmall, color = MidnightBlue)
                    }
                }
                Icon(
                    AppIcons.Next,
                    contentDescription = null,
                    tint = SecondaryText,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = DividerColor)
            Spacer(Modifier.height(12.dp))

            if (medication.times.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.Bell, contentDescription = null, tint = WarningText, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(t.noTimes, style = MaterialTheme.typography.bodyMedium, color = WarningText)
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    medication.times.forEach { TimeChip(it, tone = tone) }
                }
            }

            if (medication.note.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        AppIcons.Info,
                        contentDescription = null,
                        tint = SecondaryText,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(medication.note, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                }
            }

            if (duplicates.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                val warnings = duplicates.map { r ->
                    if (r.nameIncludesIngredient) t.identicalMedication(r.other) else t.sameIngredient(r.other, r.displayIngredient)
                }
                HighlightCard(title = warnings.distinct().joinToString(" "), text = t.overlapAdvice)
            }
        }
    }
}

private fun notificationsEnabled(context: Context): Boolean =
    runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(false)

/** Straight to this app's notification switch (API 26+), or its App info page on Android 7. */
private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    }
    runCatching { context.startActivity(intent) }
}

@Preview(showBackground = true)
@Composable
private fun MedicationListViewPreview() {
    PreviewTheme {
        MedicationListViewContent(listOf(Medication("example", "Paracetamol", times = listOf(480))), emptyList(), "Ana", "", {}, {}, true, false, {}, {})
    }
}
