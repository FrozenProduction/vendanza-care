package pt.upca.vendanzacare.ui.guides.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.SubtitleCue
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideSection
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.EmptyState
import pt.upca.vendanzacare.ui.components.Header
import pt.upca.vendanzacare.ui.components.HighlightCard
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.RoundButton
import pt.upca.vendanzacare.ui.components.SquareIcon
import pt.upca.vendanzacare.ui.components.guideIcon
import pt.upca.vendanzacare.ui.components.guideTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader
import pt.upca.vendanzacare.ui.util.PreviewTheme

private val TopSectionShape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
private val BottomSectionShape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
private val SingleSectionShape = RoundedCornerShape(14.dp)

/** Local guide, with chapter audio and an optional captioned video. */
@Composable
fun GuideDetailView(
    guide: GuideModule?,
    videoPath: (GuideVideo) -> String?,
    onBack: () -> Unit,
    onOpenQuestions: () -> Unit,
    videoSubtitles: (GuideVideo) -> List<SubtitleCue> = { emptyList() },
    checkedItems: Set<Int> = emptySet(),
    onChecklistChange: (Set<Int>) -> Unit = {},
) {
    val reader = LocalTtsReader.current
    val t = LocalAppStrings.current
    DisposableEffect(guide?.id) {
        onDispose { reader.stop() }
    }

    val video = guide?.video
    val resolvedPath = remember(video, t.language) { video?.let(videoPath) }
    val resolvedSubtitles by produceState<List<SubtitleCue>>(initialValue = emptyList(), video, t.language) {
        value = emptyList()
        if (video != null) {
            value = withContext(Dispatchers.IO) { videoSubtitles(video) }
        }
    }

    GuideDetailViewContent(
        guide = guide,
        videoUri = resolvedPath,
        subtitles = resolvedSubtitles,
        checkedItems = checkedItems,
        onChecklistChange = onChecklistChange,
        onBack = onBack,
        onOpenQuestions = onOpenQuestions,
    )
}

@Composable
fun GuideDetailViewContent(
    guide: GuideModule?,
    videoUri: String?,
    subtitles: List<SubtitleCue>,
    onBack: () -> Unit,
    onOpenQuestions: () -> Unit,
    checkedItems: Set<Int> = emptySet(),
    onChecklistChange: (Set<Int>) -> Unit = {},
) {
    val t = LocalAppStrings.current
    if (guide == null) {
        Column(Modifier.fillMaxWidth()) {
            Header(title = t.topic, onBack = onBack)
            EmptyState(
                title = t.topicMissing,
                detail = t.topicMissingText,
                modifier = Modifier.padding(PageMargin),
            )
        }
        return
    }

    val tone = guideTone(guide.icon)
    val sectionCount = guide.sections.size
    // The lazy list can discard offscreen items when saving state on rotation.
    var answers by rememberQuizAnswers(guide.id, guide.quiz?.questions?.size ?: 0)

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "cover", contentType = "cover") { GuideCover(guide, tone, onBack) }

        if (guide.video != null) {
            item(key = "video", contentType = "video") {
                GuideVideoPlayer(
                    path = videoUri,
                    subtitles = subtitles,
                    modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = 16.dp),
                )
            }
        }

        // Virtualize sections while preserving one continuous rounded reading surface.
        itemsIndexed(
            items = guide.sections,
            key = { i, _ -> "sec-$i" },
            contentType = { _, _ -> "section" },
        ) { i, section ->
            val shape = when {
                sectionCount == 1 -> SingleSectionShape
                i == 0 -> TopSectionShape
                i == sectionCount - 1 -> BottomSectionShape
                else -> RectangleShape
            }
            Column(
                Modifier
                    .padding(
                        start = PageMargin,
                        end = PageMargin,
                        top = if (i == 0) 16.dp else 0.dp,
                    )
                    .clip(shape)
                    .background(Paper),
            ) {
                if (i > 0) {
                    HorizontalDivider(
                        color = DividerColor,
                        modifier = Modifier.padding(horizontal = PageMargin),
                    )
                }
                SectionView(
                    number = i + 1,
                    section = section,
                    key = "${guide.id}-$i",
                    tone = tone,
                    modifier = Modifier.padding(horizontal = PageMargin, vertical = 20.dp),
                )
            }
        }

        guide.checklist?.let { checklist ->
            item(key = "checklist-${guide.id}") {
                GuideChecklistCard(
                    checklist, checkedItems, onChecklistChange,
                    Modifier.padding(start = PageMargin, end = PageMargin, top = 16.dp),
                )
            }
        }

        guide.quiz?.let { quiz ->
            item(key = "quiz-${guide.id}") {
                GuideQuizCard(
                    quiz = quiz,
                    answers = answers,
                    onAnswersChange = { answers = it },
                    modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = 16.dp),
                )
            }
        }

        if (guide.action == "perguntas") {
            item(key = "questions-cta", contentType = "cta") {
                PrimaryButton(
                    text = t.chooseQuestions,
                    onClick = onOpenQuestions,
                    icon = AppIcons.Question,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = PageMargin, end = PageMargin, top = 18.dp),
                )
            }
        }
    }
}

@Composable
private fun GuideCover(guide: GuideModule, tone: Tone, onBack: () -> Unit) {
    val t = LocalAppStrings.current
    val fullGuideText = remember(guide) { guideText(guide) }
    Column(Modifier.fillMaxWidth().background(tone.background)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundButton(AppIcons.Back, t.back, onBack)
                ListenButton(fullGuideText, "${guide.id}-tudo", tone = tone, onTinted = true)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!largeText()) {
                    SquareIcon(guideIcon(guide.icon), Tone(Paper, tone.ink), size = 44.dp)
                    Spacer(Modifier.width(14.dp))
                }
                Text(
                    guide.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MidnightBlue,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(guide.summary, style = MaterialTheme.typography.bodyLarge, color = SecondaryText)
        }
        // Close the header with the topic colour.
        Box(Modifier.fillMaxWidth().height(2.dp).background(tone.ink))
    }
}

/** A numbered guide section with a high-contrast chapter marker. */
@Composable
private fun SectionView(number: Int, section: GuideSection, key: String, tone: Tone, modifier: Modifier = Modifier) {
    val speech = remember(section) { spokenText(section) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .sizeIn(minWidth = 34.dp, minHeight = 34.dp)
                    .background(tone.ink, CircleShape)
                    .padding(horizontal = if (largeText()) 8.dp else 0.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$number", style = MaterialTheme.typography.titleSmall, color = Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Text(
                section.title,
                style = MaterialTheme.typography.titleLarge,
                color = MidnightBlue,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 2.dp)
                    .semantics { heading() },
            )
        }
        Spacer(Modifier.height(12.dp))

        if (section.highlight) {
            HighlightCard(section.text)
        } else {
            Text(section.text, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
        }

        if (section.points.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (point in section.points) {
                    Row {
                        Box(
                            Modifier
                                .padding(top = 11.dp)
                                .size(8.dp)
                                .background(tone.ink, CircleShape),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(point, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = DividerColor.copy(alpha = 0.65f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            ListenButton(text = speech, key = key, tone = tone)
        }
    }
}

/** What the phone reads aloud: the title, the body and the bullets, in the order they appear. */
private fun spokenText(section: GuideSection): String = buildString {
    append(section.title).append(". ")
    append(section.text)
    for (point in section.points) append(" ").append(point).append(".")
}

private fun guideText(guide: GuideModule): String = buildString {
    append(guide.title).append(". ").append(guide.summary).append(" ")
    for (s in guide.sections) append(spokenText(s)).append(" ")
}

@Preview(showBackground = true)
@Composable
private fun GuideDetailViewPreview() {
    PreviewTheme {
        GuideDetailViewContent(
            guide = GuideModule(
                id = "identificacao",
                title = "Saber quem é",
                summary = "A pulseira de identificação protege-o durante toda a estadia no hospital.",
                icon = "pessoa",
                sections = listOf(
                    GuideSection(
                        title = "Confirme os seus dados",
                        text = "Antes de qualquer exame ou medicamento, confirme o seu nome completo e data de nascimento.",
                        points = listOf("Verifique se a pulseira está legível.", "Avise a equipa se encontrar algum erro."),
                    ),
                ),
            ),
            videoUri = null,
            subtitles = emptyList(),
            onBack = {},
            onOpenQuestions = {},
        )
    }
}
