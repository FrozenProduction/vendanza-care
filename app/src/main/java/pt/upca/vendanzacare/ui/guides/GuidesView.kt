package pt.upca.vendanzacare.ui.guides

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.EmptyState
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.SquareIcon
import pt.upca.vendanzacare.ui.components.guideIcon
import pt.upca.vendanzacare.ui.components.guideTone
import pt.upca.vendanzacare.ui.components.sideStripe
import pt.upca.vendanzacare.ui.theme.CareTeal
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.SecondaryTextOnDark
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.PreviewTheme

@Composable
fun GuidesViewContent(guides: List<GuideModule>, onOpen: (String) -> Unit) {
    val t = LocalAppStrings.current
    val listenText = remember(t.guidesIntro, guides) {
        (listOf(t.guidesIntro) + guides.map { it.title }).joinToString(". ")
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "header", contentType = "header") {
            EditorialHeader(
                title = t.guidesTitle,
                subtitle = t.guidesIntro,
                onListen = {
                    ListenButton(listenText, "guias", onDark = true)
                },
            )
        }
        if (guides.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                EmptyState(
                    t.contentUnavailable,
                    t.contentUnavailableText,
                    modifier = Modifier.padding(horizontal = PageMargin, vertical = 24.dp),
                )
            }
        } else {
            // Virtualize each guide item so off-screen rows recycle smoothly during 120 Hz scrolls.
            itemsIndexed(
                items = guides,
                key = { _, guide -> guide.id },
                contentType = { _, _ -> "guide" },
            ) { index, guide ->
                GuideRow(
                    guide = guide,
                    onOpen = { onOpen(guide.id) },
                    modifier = Modifier.padding(
                        start = PageMargin,
                        end = PageMargin,
                        top = if (index == 0) 18.dp else 10.dp,
                    ),
                )
            }
        }
    }
}

/** Guide header with a high-contrast subtitle and a separate listening action. */
@Composable
private fun EditorialHeader(title: String, subtitle: String, onListen: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MidnightBlue)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 22.dp)) {
            // Move the action above the title at large text sizes.
            if (largeText()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { onListen() }
                Spacer(Modifier.height(10.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() },
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    Spacer(Modifier.width(10.dp))
                    onListen()
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SecondaryTextOnDark)
        }
        Spacer(Modifier.fillMaxWidth().height(3.dp).background(CareTeal))
    }
}

/** The entire row opens the guide. Hide the badge at large text sizes to leave space for the title. */
@Composable
private fun GuideRow(
    guide: GuideModule,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = guideTone(guide.icon)
    Surface(
        onClick = onOpen,
        color = Paper,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, DividerColor),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sideStripe(tone.ink, 5.dp)
                .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!largeText()) {
                SquareIcon(guideIcon(guide.icon), tone, size = 44.dp)
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(guide.title, style = MaterialTheme.typography.titleMedium, color = MidnightBlue)
                Spacer(Modifier.height(2.dp))
                Text(
                    guide.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(AppIcons.Next, contentDescription = null, tint = tone.ink, modifier = Modifier.size(18.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GuidesViewPreview() {
    PreviewTheme {
        GuidesViewContent(listOf(GuideModule("sample", "A consulta", "", "info", emptyList())), {})
    }
}
