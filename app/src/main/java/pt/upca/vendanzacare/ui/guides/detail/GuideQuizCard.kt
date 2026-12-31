package pt.upca.vendanzacare.ui.guides.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.domain.GuideQuizRules
import pt.upca.vendanzacare.models.GuideQuiz
import pt.upca.vendanzacare.models.QuizQuestion
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.SectionTitle
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.GreenTone
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.OchreTone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader

@Composable
internal fun rememberQuizAnswers(guideId: String, count: Int) =
    rememberSaveable(guideId, count) { mutableStateOf(List(count) { -1 }) }

@Composable
internal fun GuideQuizCard(
    quiz: GuideQuiz,
    answers: List<Int>,
    onAnswersChange: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalAppStrings.current
    val reader = LocalTtsReader.current
    val scope = rememberCoroutineScope()
    val start = remember { BringIntoViewRequester() }
    val count = quiz.questions.size

    GroupedCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(quiz.title, Modifier.bringIntoViewRequester(start))
            quiz.questions.forEachIndexed { index, question ->
                HorizontalDivider(color = DividerColor)
                QuestionBlock(question, index, answers[index]) { choice ->
                    reader.stop()
                    onAnswersChange(answers.mapIndexed { i, previous -> if (i == index) choice else previous })
                }
            }
            if (GuideQuizRules.isCompleted(quiz, answers)) {
                val summary = t.quizResult(GuideQuizRules.score(quiz, answers), count)
                Surface(
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                    color = BlueTone.background,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(summary, style = MaterialTheme.typography.titleMedium, color = MidnightBlue)
                        ListenButton(summary, "quiz-result", Modifier.align(Alignment.End))
                    }
                }
                SecondaryButton(t.retry, onClick = {
                    reader.stop()
                    onAnswersChange(List(count) { -1 })
                    scope.launch { start.bringIntoView() }
                })
            }
        }
    }
}

@Composable
private fun QuestionBlock(question: QuizQuestion, index: Int, answer: Int, onChoose: (Int) -> Unit) {
    val t = LocalAppStrings.current
    val answered = answer in question.options.indices
    val correct = answer == question.correctIndex
    val feedback = if (correct) t.correctAnswer else t.incorrectAnswer(question.options[question.correctIndex])
    val prompt = "${index + 1}. ${question.prompt}"
    val speech = buildString {
        appendLine(prompt)
        question.options.forEach { appendLine(it) }
        if (answered) {
            appendLine(feedback)
            append(question.explanation)
        }
    }
    SectionTitle(prompt)
    ListenButton(speech, "quiz-question-$index")
    Column(Modifier.selectableGroup()) {
        question.options.forEachIndexed { option, text ->
            Row(
                Modifier.fillMaxWidth()
                    .selectable(
                        selected = answer == option,
                        enabled = !answered,
                        role = Role.RadioButton,
                        onClick = { onChoose(option) },
                    )
                    .heightIn(min = 56.dp)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(
                    selected = answer == option,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = VendanzaBlue, unselectedColor = MidnightBlue),
                )
                Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
            }
        }
    }
    if (answered) {
        val tone = if (correct) GreenTone else OchreTone
        Surface(
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            color = tone.background,
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (correct) AppIcons.Check else AppIcons.Info, null, Modifier.size(24.dp), tint = tone.ink)
                    Text(feedback, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = tone.ink)
                }
                Text(question.explanation, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
                ListenButton("$feedback ${question.explanation}", "quiz-feedback-$index", Modifier.align(Alignment.End))
            }
        }
    }
}
