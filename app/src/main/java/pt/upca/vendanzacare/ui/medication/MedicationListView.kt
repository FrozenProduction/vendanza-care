package pt.upca.vendanzacare.ui.medication

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.AdherenceCalculator
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.EmergencyCardFormatter
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.CompatibilityReport
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.MedicationOverlap
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.DeleteMedicationDialog
import pt.upca.vendanzacare.ui.components.DividerBorder
import pt.upca.vendanzacare.ui.components.EmptyState
import pt.upca.vendanzacare.ui.components.HighlightCard
import pt.upca.vendanzacare.ui.components.LabelChip
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.LocalPhotos
import pt.upca.vendanzacare.ui.components.MedicationPhoto
import pt.upca.vendanzacare.ui.components.OutlineButton
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.PrivacyNote
import pt.upca.vendanzacare.ui.components.ScreenTitle
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.SectionTitle
import pt.upca.vendanzacare.ui.components.SquareIcon
import pt.upca.vendanzacare.ui.components.TimeChip
import pt.upca.vendanzacare.ui.components.WarningCardBorder
import pt.upca.vendanzacare.ui.components.prewarmThumbnail
import pt.upca.vendanzacare.ui.components.sideStripe
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.CareTeal
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.EmergencyText
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.WarningBackground
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.PreviewTheme

private const val LIST_THUMB_DECODE_SIDE = 180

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
    onDelete: (String) -> Unit = {},
    day: String = CalendarUtils.day(),
    guest: Boolean = true,
    takenLast7Days: Map<String, Set<String>> = emptyMap(),
    compatibilityState: ResultWrapper<CompatibilityReport>? = null,
    onCheckCompatibility: () -> Unit = {},
    onEnableCloudAi: (() -> Unit)? = null,
    onDismissCompatibility: () -> Unit = {},
    onOpenEmergencyCard: () -> Unit = {},
    guestMedicationCount: Int = 0,
    importingGuest: Boolean = false,
    onRequestGuestImport: () -> Unit = {},
) {
    val context = LocalContext.current
    var remindersEnabled by remember { mutableStateOf(notificationsEnabled(context)) }
    LifecycleResumeEffect(context) {
        remindersEnabled = notificationsEnabled(context)
        onPauseOrDispose { }
    }

    MedicationListViewContent(
        medications = medications,
        overlaps = overlaps,
        name = name,
        dateOfBirth = dateOfBirth,
        onAdd = onAdd,
        onOpen = onOpen,
        onDelete = onDelete,
        remindersEnabled = remindersEnabled,
        onOpenEmergencyCard = onOpenEmergencyCard,
        onNotificationSettings = { openNotificationSettings(context) },
        day = day,
        guest = guest,
        takenLast7Days = takenLast7Days,
        compatibilityState = compatibilityState,
        onCheckCompatibility = onCheckCompatibility,
        onEnableCloudAi = onEnableCloudAi,
        onDismissCompatibility = onDismissCompatibility,
        guestMedicationCount = guestMedicationCount,
        importingGuest = importingGuest,
        onRequestGuestImport = onRequestGuestImport,
    )
}

@Composable
fun MedicationListViewContent(
    medications: List<Medication>,
    overlaps: List<MedicationOverlap>,
    name: String,
    dateOfBirth: String,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
    remindersEnabled: Boolean,
    onOpenEmergencyCard: () -> Unit,
    onNotificationSettings: () -> Unit,
    day: String = CalendarUtils.day(),
    guest: Boolean = true,
    takenLast7Days: Map<String, Set<String>> = emptyMap(),
    compatibilityState: ResultWrapper<CompatibilityReport>? = null,
    onCheckCompatibility: () -> Unit = {},
    onEnableCloudAi: (() -> Unit)? = null,
    onDismissCompatibility: () -> Unit = {},
    guestMedicationCount: Int = 0,
    importingGuest: Boolean = false,
    onRequestGuestImport: () -> Unit = {},
) {
    val t = LocalAppStrings.current
    var pendingDelete by remember { mutableStateOf<Medication?>(null) }
    val activeMedications = remember(medications, day) {
        medications.filter { MedicationRules.isActive(it, day) }
    }
    val photos = LocalPhotos.current
    LaunchedEffect(photos, activeMedications) {
        val uris = activeMedications.mapNotNull { it.photo?.takeIf(String::isNotBlank) }
        if (uris.isEmpty()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            for (uri in uris) prewarmThumbnail(photos, uri, LIST_THUMB_DECODE_SIDE)
        }
    }
    val expiredMedications = remember(medications, day) {
        medications.filter { MedicationRules.isExpired(it, day) }
    }
    val hasEmergencyCardEntries = remember(medications, day) {
        activeMedications.isNotEmpty() || medications.any {
            MedicationRules.isRecentlyFinished(it, day, EmergencyCardFormatter.RECENTLY_FINISHED_DAYS)
        }
    }
    val adherence = remember(medications, takenLast7Days, day, t.language) {
        AdherenceCalculator.calculate(medications, takenLast7Days, day, t.language)
    }
    val duplicates: Map<String, List<Duplicate>> = remember(overlaps) {
        overlaps
            .flatMap { s ->
                listOf(s.a.id to Duplicate(s.b.name, s.ingredient, s.displayIngredient), s.b.id to Duplicate(s.a.name, s.ingredient, s.displayIngredient))
            }
            .groupBy({ it.first }, { it.second })
    }

    val identity = remember(name, dateOfBirth) {
        listOf(name, MedicationRules.formatDate(dateOfBirth)).filter(String::isNotBlank).joinToString(" · ")
    }
    val lines = remember(activeMedications, t) {
        activeMedications.map { m ->
            m.name to listOf(
                listOf(m.activeIngredient, m.strength, m.form).filter(String::isNotBlank).joinToString(" · "),
                m.dose,
                m.times.joinToString(" · ") { MedicationRules.formatTime(it) }.ifBlank { t.noTimes },
                if (m.endDate.isNotBlank()) t.takeUntilLabel(MedicationRules.formatDate(m.endDate)) else "",
                m.note,
            ).filter(String::isNotBlank).joinToString("\n")
        }
    }
    val text = remember(t.myMedication, identity, lines) {
        (listOf(t.myMedication, identity) + lines.flatMap { listOf(it.first, it.second) }).joinToString(". ")
    }
    compatibilityState?.let {
        CompatibilityDialog(state = it, onClose = onDismissCompatibility, onEnableCloudAi = onEnableCloudAi)
    }
    pendingDelete?.let { med ->
        DeleteMedicationDialog(
            medicationName = med.name,
            onConfirm = {
                pendingDelete = null
                onDelete(med.id)
            },
            onDismiss = { pendingDelete = null },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        // Keep the list actions together in the header.
        item(key = "header", contentType = "header") {
            Column(Modifier.fillMaxWidth().background(Paper)) {
                ScreenTitle(
                    title = t.myMedication,
                    subtitle = t.medicationCount(activeMedications.size),
                    horizontalInset = PageMargin,
                ) { ListenButton(text, "medicacao") }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    t.addMedication,
                    onAdd,
                    icon = AppIcons.Plus,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
                )
                if (hasEmergencyCardEntries) {
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(
                        t.emergencyCardButton,
                        onOpenEmergencyCard,
                        icon = AppIcons.Shield,
                        tone = TealTone,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
                    )
                }
                if (activeMedications.size >= 2) {
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(
                        t.checkCompatibility,
                        onCheckCompatibility,
                        icon = AppIcons.Info,
                        tone = BlueTone,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(VendanzaBlue))
            }
        }

        if (adherence.hasScheduledDoses) {
            item(key = "adherence", contentType = "adherence") {
                AdherenceStrip(
                    adherence = adherence,
                    modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = 16.dp),
                )
            }
        }

        if (activeMedications.isNotEmpty() && !remindersEnabled) {
            item(key = "reminders-disabled", contentType = "banner") {
                HighlightCard(
                    text = t.remindersDisabled,
                    icon = AppIcons.Bell,
                    action = t.enableNotifications to onNotificationSettings,
                    modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = 16.dp),
                )
            }
        }

        if (medications.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 24.dp)) {
                    EmptyState(
                        title = t.emptyListTitle,
                        detail = t.emptyListText,
                        icon = AppIcons.Pill,
                    )
                    if (!guest && guestMedicationCount > 0) {
                        SecondaryButton(
                            text = t.importGuestMedicationsButton(guestMedicationCount),
                            onClick = onRequestGuestImport,
                            icon = AppIcons.Import,
                            tone = TealTone,
                            enabled = !importingGuest,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        items(activeMedications, key = { it.id }, contentType = { "medication" }) { medication ->
            MedicationCard(
                medication = medication,
                duplicates = duplicates[medication.id].orEmpty(),
                onOpen = { onOpen(medication.id) },
                modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = 12.dp),
            )
        }

        if (expiredMedications.isNotEmpty()) {
            item(key = "finished-header", contentType = "section-header") {
                SectionTitle(
                    t.finishedTreatments,
                    modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = 22.dp, bottom = 2.dp),
                )
            }
            items(expiredMedications, key = { "expired-${it.id}" }, contentType = { "finished-medication" }) { medication ->
                FinishedMedicationCard(
                    medication = medication,
                    onOpen = { onOpen(medication.id) },
                    onDelete = { pendingDelete = medication },
                    modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = 10.dp),
                )
            }
        }

        item(key = "privacy", contentType = "privacy") {
            PrivacyNote(
                if (guest) t.listOnPhoneOnly else t.cloudSyncPrivacyNote,
                Modifier.padding(start = PageMargin, end = PageMargin, top = 16.dp),
            )
        }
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
    val meta = remember(medication.activeIngredient, medication.strength, medication.form) {
        listOf(medication.activeIngredient, medication.strength, medication.form)
            .filter(String::isNotBlank).joinToString(" · ")
    }
    val warningTitle = remember(duplicates, t) {
        if (duplicates.isEmpty()) {
            ""
        } else {
            duplicates.map { r ->
                if (r.nameIncludesIngredient) t.identicalMedication(r.other) else t.sameIngredient(r.other, r.displayIngredient)
            }.distinct().joinToString(" ")
        }
    }
    Surface(
        onClick = onOpen,
        color = Paper,
        shape = MaterialTheme.shapes.large,
        border = if (duplicates.isNotEmpty()) WarningCardBorder else DividerBorder,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .sideStripe(state, 5.dp)
                .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                // Reserve the same space while the thumbnail loads.
                Box(Modifier.size(56.dp)) {
                    if (medication.photo != null) {
                        MedicationPhoto(
                            uri = medication.photo,
                            modifier = Modifier.size(56.dp),
                            decodeSide = LIST_THUMB_DECODE_SIDE,
                        )
                    } else {
                        SquareIcon(AppIcons.Pill, tone, size = 56.dp)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(medication.name, style = MaterialTheme.typography.titleMedium, color = MidnightBlue)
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

            if (medication.endDate.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.CalendarUtils,
                        contentDescription = null,
                        tint = CareTeal,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        t.takeUntilLabel(MedicationRules.formatDate(medication.endDate)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CareTeal,
                    )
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

            if (warningTitle.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                HighlightCard(title = warningTitle, text = t.overlapAdvice)
            }
        }
    }
}

@Composable
private fun FinishedMedicationCard(
    medication: Medication,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalAppStrings.current
    val meta = remember(medication.activeIngredient, medication.strength, medication.form) {
        listOf(medication.activeIngredient, medication.strength, medication.form)
            .filter(String::isNotBlank).joinToString(" · ")
    }
    Surface(
        onClick = onOpen,
        color = Paper,
        shape = MaterialTheme.shapes.large,
        border = WarningCardBorder,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .sideStripe(WarningText, 5.dp)
                .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(medication.name, style = MaterialTheme.typography.titleMedium, color = SecondaryText)
                    if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                }
                Icon(
                    AppIcons.Next,
                    contentDescription = null,
                    tint = SecondaryText,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
            }
            LabelChip(
                text = t.finishedOnLabel(MedicationRules.formatDate(medication.endDate)),
                background = WarningBackground,
                ink = WarningText,
            )
            OutlineButton(
                text = t.delete,
                onClick = onDelete,
                icon = AppIcons.Trash,
                color = EmergencyText,
            )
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
        MedicationListViewContent(listOf(Medication("example", "Paracetamol", times = listOf(480))), emptyList(), "Ana", "", {}, {}, {}, true, {}, {})
    }
}
