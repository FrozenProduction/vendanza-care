package pt.upca.vendanzacare.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.util.AppStrings

@Composable
internal fun BottomNavBar(route: String, strings: AppStrings, onChange: (String) -> Unit) {
    val items = remember(strings) {
        listOf(
            Triple(Screen.Home.route, AppIcons.Home, strings.start),
            Triple(Screen.Guides.route, AppIcons.Guides, strings.guides),
            Triple(Screen.Medications.route, AppIcons.Pill, strings.medication),
            Triple(Screen.Settings.route, AppIcons.Controls, strings.settings),
        )
    }
    val scale = LocalDensity.current.fontScale
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val columns = if (scale >= LARGE_TEXT_SCALE || screenWidthDp < 300) 2 else items.size
    val rows = remember(items, columns) { items.chunked(columns) }
    Surface(color = Paper) {
        Column {
            HorizontalDivider(color = DividerColor)
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .selectableGroup()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                for (line in rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for ((destination, icon, label) in line) {
                            BottomNavItem(
                                compact = columns == 2,
                                selected = route == destination,
                                icon = icon,
                                label = label,
                                onClick = { onChange(destination) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    compact: Boolean,
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = if (selected) VendanzaBlue else SecondaryText
    val background by animateColorAsState(if (selected) BlueTone.background else Color.Transparent, label = "tabBackground")
    val target = modifier.heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium)
        .selectable(selected = selected, onClick = onClick, role = Role.Tab)
    val caption: @Composable () -> Unit = {
        BasicText(label, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(color = color, textAlign = TextAlign.Center,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold))
    }
    if (compact) {
        Row(target.background(background).padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            caption()
        }
    } else {
        Column(target.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp, 30.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
            }
            caption()
        }
    }
}
