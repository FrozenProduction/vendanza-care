package pt.upca.vendanzacare.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.LabelChip
import pt.upca.vendanzacare.ui.components.TouchTarget
import pt.upca.vendanzacare.ui.components.sideStripe
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.GreenTone
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

@Composable
internal fun DailySchedule(
    doses: List<Pair<Int, List<Medication>>>,
    now: Int,
    next: Int?,
    takenDoses: Set<String>,
    onMark: (Medication, Int, Boolean) -> Unit,
) {
    val t = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    GroupedCard {
        doses.forEachIndexed { i, (time, list) ->
            val passed = time < now
            val isNext = time == next
            if (i > 0) HorizontalDivider(color = DividerColor)
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (isNext) Modifier.background(BlueTone.background) else Modifier)
                    .then(if (isNext) Modifier.sideStripe(VendanzaBlue, 4.dp) else Modifier),
            ) {
                if (largeText()) {
                    Text(
                        MedicationRules.formatTime(time),
                        style = MaterialTheme.typography.titleMedium,
                        color = VendanzaBlue,
                        modifier = Modifier.padding(start = 16.dp, top = 10.dp),
                    )
                }
                list.forEachIndexed { j, m ->
                    val taken = MedicationRules.doseKey(m.id, time) in takenDoses
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = taken,
                                role = Role.Checkbox,
                                onValueChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onMark(m, time, it)
                                },
                            )
                            .semantics { stateDescription = if (taken) t.taken else t.pendingDose }
                            .heightIn(min = TouchTarget)
                            .padding(start = if (isNext) 12.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!largeText()) {
                            Text(
                                if (j == 0) MedicationRules.formatTime(time) else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = when {
                                    isNext -> VendanzaBlue
                                    passed -> SecondaryText
                                    else -> MidnightBlue
                                },
                                modifier = Modifier.widthIn(min = 64.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                m.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isNext && !taken) FontWeight.Bold else FontWeight.Normal,
                                color = if (passed || taken) SecondaryText else MidnightBlue,
                            )
                            if (taken) {
                                Text(t.taken, style = MaterialTheme.typography.labelMedium, color = GreenTone.ink)
                            } else if (isNext && j == 0) {
                                // under the name, not beside it: beside, it broke "Paracetamol" in two
                                Spacer(Modifier.height(4.dp))
                                LabelChip(t.next, background = VendanzaBlue, ink = Color.White)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        DoseCheckbox(taken)
                    }
                }
            }
        }
    }
}

/** The tick box of a dose: green with a spring-animated tick when taken, outlined circle when not. */
@Composable
private fun DoseCheckbox(taken: Boolean) {
    val fill by animateColorAsState(
        targetValue = if (taken) GreenTone.ink else Paper,
        animationSpec = tween(180),
        label = "doseFill",
    )
    val border by animateColorAsState(
        targetValue = if (taken) GreenTone.ink else SecondaryText,
        animationSpec = tween(180),
        label = "doseBorder",
    )
    val scale by animateFloatAsState(
        targetValue = if (taken) 1f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "doseScale",
    )
    Box(
        modifier = Modifier
            .size(32.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(fill, CircleShape)
            .border(2.dp, border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = taken,
            enter = scaleIn(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ) + fadeIn(tween(140)),
            exit = scaleOut(tween(120)) + fadeOut(tween(120)),
        ) {
            Icon(AppIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}
