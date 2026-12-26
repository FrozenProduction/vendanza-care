package pt.upca.vendanzacare.ui.medication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.domain.AdherenceStatus
import pt.upca.vendanzacare.domain.DayAdherence
import pt.upca.vendanzacare.domain.WeeklyAdherence
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.LabelChip
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.CareTeal
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.GreenTone
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.WarningBackground
import pt.upca.vendanzacare.ui.theme.WarningBorder
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

/**
 * Compact, high-contrast 7-day adherence strip driven by Room `tomas`.
 * Wraps cleanly into a 2-row FlowRow at 150%/200% text scale so labels never clip.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdherenceStrip(
    adherence: WeeklyAdherence,
    modifier: Modifier = Modifier,
) {
    if (!adherence.hasScheduledDoses || adherence.days.isEmpty()) return
    val t = LocalAppStrings.current
    val (pillBg, pillInk) = when {
        adherence.weeklyPercent >= 80 -> GreenTone.background to GreenTone.ink
        adherence.weeklyPercent >= 50 -> WarningBackground to WarningText
        else -> BlueTone.background to BlueTone.ink
    }

    GroupedCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = t.adherenceTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MidnightBlue,
                )
                LabelChip(
                    text = "${adherence.weeklyPercent}%",
                    background = pillBg,
                    ink = pillInk,
                )
            }

            if (largeText()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    maxItemsInEachRow = 4,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (day in adherence.days) {
                        DayDot(day = day, modifier = Modifier.weight(1f))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (day in adherence.days) {
                        DayDot(day = day, modifier = Modifier.weight(1f))
                    }
                }
            }

            Text(
                text = t.adherenceSummary(adherence.totalTaken, adherence.totalExpected),
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
            )
        }
    }
}

@Composable
private fun DayDot(day: DayAdherence, modifier: Modifier = Modifier) {
    val t = LocalAppStrings.current
    val description = t.adherenceDayLabel(day.weekdayShort, day.takenCount, day.expectedCount)
    val fill: Color
    val border: BorderStroke
    when (day.status) {
        AdherenceStatus.COMPLETE -> {
            fill = CareTeal
            border = BorderStroke(if (day.isToday) 2.5.dp else 1.dp, if (day.isToday) VendanzaBlue else CareTeal)
        }
        AdherenceStatus.PARTIAL -> {
            fill = WarningBackground
            border = BorderStroke(2.dp, if (day.isToday) VendanzaBlue else WarningBorder)
        }
        AdherenceStatus.MISSED -> {
            fill = Paper
            border = BorderStroke(if (day.isToday) 2.5.dp else 1.5.dp, if (day.isToday) VendanzaBlue else SecondaryText)
        }
        AdherenceStatus.NO_DOSES -> {
            fill = DividerColor.copy(alpha = 0.45f)
            border = BorderStroke(1.dp, DividerColor)
        }
    }

    Column(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(fill, CircleShape)
                .border(border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            when (day.status) {
                AdherenceStatus.COMPLETE -> Icon(
                    AppIcons.Check,
                    contentDescription = null,
                    tint = Paper,
                    modifier = Modifier.size(18.dp),
                )
                AdherenceStatus.PARTIAL -> Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(WarningText, CircleShape),
                )
                AdherenceStatus.MISSED -> Text("–", style = MaterialTheme.typography.labelMedium, color = SecondaryText)
                AdherenceStatus.NO_DOSES -> Unit
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = day.weekdayShort,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = if (day.isToday) VendanzaBlue else SecondaryText,
            maxLines = 1,
        )
    }
}
