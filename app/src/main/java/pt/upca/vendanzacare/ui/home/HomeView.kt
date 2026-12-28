package pt.upca.vendanzacare.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.domain.EmergencyCardFormatter
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.BrandBar
import pt.upca.vendanzacare.ui.components.EmergencyBanner112
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.SectionTitle
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.PreviewTheme
import pt.upca.vendanzacare.ui.util.currentMinute

@Composable
fun HomeView(
    medications: List<Medication>,
    name: String,
    onOpenMedications: () -> Unit,
    onOpenQuestions: () -> Unit,
    onAddMedication: () -> Unit,
    onOpenContacts: () -> Unit,
    takenDoses: Set<String>,
    day: String,
    onMarkDose: (String, List<String>, Int, Boolean) -> Unit,
    onOpenEmergencyCard: () -> Unit = {},
) {
    HomeViewContent(medications, name, onOpenMedications, onOpenQuestions, onAddMedication, onOpenContacts,
        takenDoses, day, onMarkDose, currentMinute(), onOpenEmergencyCard)
}

@Composable
fun HomeViewContent(
    medications: List<Medication>,
    name: String,
    onOpenMedications: () -> Unit,
    onOpenQuestions: () -> Unit,
    onAddMedication: () -> Unit,
    onOpenContacts: () -> Unit,
    takenDoses: Set<String>,
    day: String,
    onMarkDose: (String, List<String>, Int, Boolean) -> Unit,
    now: Int,
    onOpenEmergencyCard: () -> Unit = {},
) {
    val t = LocalAppStrings.current
    val activeMedications = remember(medications, day) {
        medications.filter { MedicationRules.isActive(it, day) }
    }
    val hasEmergencyCardEntries = remember(medications, day) {
        activeMedications.isNotEmpty() || medications.any {
            MedicationRules.isRecentlyFinished(it, day, EmergencyCardFormatter.RECENTLY_FINISHED_DAYS)
        }
    }
    val missedDose = remember(activeMedications, now, takenDoses) {
        MedicationRules.missedDose(activeMedications, now, takenDoses)
    }
    val next = remember(activeMedications, now, takenDoses) {
        MedicationRules.nextDose(activeMedications, now, takenDoses)
    }
    val remaining = next?.let { MedicationRules.minutesUntil(now, it.time) } ?: 0
    val triggerTime = when {
        next == null -> ""
        next.tomorrow -> t.tomorrow
        remaining == 0 -> t.now
        remaining < 60 -> t.minutesRemaining(remaining)
        else -> t.hoursMinutesRemaining(remaining / 60, remaining % 60)
    }
    val greeting = t.greeting(now)
    val today = remember(activeMedications) { dailyDoses(activeMedications) }
    val todayLabel = remember(day, t.locale) {
        MedicationRules.todayLabel(System.currentTimeMillis(), locale = t.locale)
    }
    val nextMedications = remember(activeMedications, next, takenDoses) {
        if (next == null) {
            emptyList()
        } else {
            activeMedications.filter {
                next.time in it.times &&
                    (next.tomorrow || MedicationRules.doseKey(it.id, next.time) !in takenDoses)
            }
        }
    }
    val listenText = remember(greeting, name, triggerTime, activeMedications, t) {
        listOf(
            greeting,
            name,
            triggerTime,
            MedicationRules.listText(activeMedications, t.dailyDoses),
            t.helpNowText,
        ).joinToString(". ")
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        // no start/top inset: the brand band below has to reach both screen edges
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "brand", contentType = "brand") {
            Column {
                if (largeText()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Paper)
                            .padding(horizontal = PageMargin, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        BrandBar()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            ListenButton(listenText, "inicio")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Paper)
                            .padding(horizontal = PageMargin, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { BrandBar() }
                        Spacer(Modifier.width(10.dp))
                        ListenButton(listenText, "inicio")
                    }
                }
                HorizontalDivider(color = DividerColor)
            }
        }

        item(key = "greeting", contentType = "greeting") {
            Column(
                Modifier.padding(start = PageMargin, end = PageMargin, top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (name.isBlank()) "$greeting." else "$greeting, ${name.trim().substringBefore(' ')}.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MidnightBlue,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    todayLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "next-dose", contentType = "dose-card") {
            Box(Modifier.padding(start = PageMargin, end = PageMargin, top = 16.dp)) {
                when {
                    missedDose != null -> {
                        val (time, list) = missedDose
                        val elapsed = now - time
                        DoseCard(
                            medications = list,
                            time = time,
                            triggerTime = when {
                                elapsed == 0 -> t.now
                                elapsed < 60 -> t.minutesElapsed(elapsed)
                                else -> t.hoursMinutesElapsed(elapsed / 60, elapsed % 60)
                            },
                            onOpenMedications = onOpenMedications,
                            onTake = { onMarkDose(day, list.map { it.id }, time, true) },
                        )
                    }
                    next != null -> DoseCard(
                        medications = nextMedications,
                        time = next.time,
                        triggerTime = triggerTime,
                        onOpenMedications = onOpenMedications,
                    )
                    activeMedications.isNotEmpty() -> InvitationCard(
                        title = t.noTimes,
                        text = t.timesHelp,
                        button = t.viewMedications,
                        icon = AppIcons.Clock,
                        onClick = onOpenMedications,
                    )
                    else -> InvitationCard(
                        title = t.noMedicationTitle,
                        text = t.noMedicationText,
                        button = t.addToList,
                        icon = AppIcons.Pill,
                        onClick = onAddMedication,
                    )
                }
            }
        }

        if (today.isNotEmpty()) {
            item(key = "schedule-header", contentType = "section-header") {
                Column(Modifier.padding(start = PageMargin, end = PageMargin, top = 22.dp)) {
                    SectionTitle(t.dailyDoses)
                    Text(t.scheduleHelp, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                }
            }
            item(key = "schedule", contentType = "daily-schedule") {
                Box(Modifier.padding(start = PageMargin, end = PageMargin, top = 10.dp)) {
                    DailySchedule(
                        doses = today,
                        now = now,
                        next = next?.takeIf { !it.tomorrow }?.time,
                        takenDoses = takenDoses,
                        onMark = { m, time, taken -> onMarkDose(day, listOf(m.id), time, taken) },
                    )
                }
            }
        }

        item(key = "emergency-112", contentType = "banner") {
            Box(Modifier.padding(start = PageMargin, end = PageMargin, top = 22.dp)) {
                EmergencyBanner112(onMoreContacts = onOpenContacts)
            }
        }

        if (hasEmergencyCardEntries) {
            item(key = "emergency-card", contentType = "banner") {
                Box(Modifier.padding(start = PageMargin, end = PageMargin, top = 14.dp)) {
                    EmergencyCardBanner(onOpenEmergencyCard)
                }
            }
        }

        item(key = "questions", contentType = "banner") {
            Box(Modifier.padding(start = PageMargin, end = PageMargin, top = 14.dp)) {
                QuestionsBanner(onOpenQuestions)
            }
        }
    }
}

/** Every dose time today, with what is taken at each. */
internal fun dailyDoses(medications: List<Medication>): List<Pair<Int, List<Medication>>> =
    medications
        .flatMap { m -> m.times.map { it to m } }
        .groupBy({ it.first }, { it.second })
        .toSortedMap()
        .map { (time, list) -> time to list }

@Preview(showBackground = true)
@Composable
private fun HomeViewPreview() {
    PreviewTheme {
        HomeViewContent(listOf(Medication("example", "Paracetamol", times = listOf(480))), "Ana", {}, {}, {}, {}, emptySet(), "2026-12-10", { _, _, _, _ -> }, 480)
    }
}
