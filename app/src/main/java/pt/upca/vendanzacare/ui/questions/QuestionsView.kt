package pt.upca.vendanzacare.ui.questions

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.domain.QuestionMatcher
import pt.upca.vendanzacare.models.Question
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.ConsultationList
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.Header
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.RoundButton
import pt.upca.vendanzacare.ui.components.SectionTitle
import pt.upca.vendanzacare.ui.components.sideStripe
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader
import pt.upca.vendanzacare.ui.util.PreviewTheme

private val AnswerCardBorder = BorderStroke(1.dp, VendanzaBlue.copy(alpha = 0.25f))
private val UncheckedBoxBorder = BorderStroke(2.dp, SecondaryText)

internal fun dictatedQuestion(success: Boolean, matches: List<String>?): String? =
    if (success) matches?.firstOrNull { it.isNotBlank() }?.trim() else null

@Composable
fun QuestionsView(
    questions: List<Question>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val t = LocalAppStrings.current
    var query by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable(t.language) { mutableStateOf("") }
    var showList by remember { mutableStateOf(false) }
    val selectedQuestions = remember(questions, selected) {
        questions.filter { it.id in selected }.map { it.text to "" }
    }
    if (showList) {
        val context = LocalContext.current
        ConsultationList(
            title = t.questionsForProfessionals,
            lines = selectedQuestions,
            onShare = {
                val text = buildString {
                    append(t.questionsForProfessionals)
                    selectedQuestions.forEachIndexed { index, (question, _) ->
                        append("\n\n${index + 1}. $question")
                    }
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, t.questionsForProfessionals)
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                context.startActivity(Intent.createChooser(intent, t.shareQuestionsAction))
            },
            close = { showList = false },
        )
    }

    QuestionsViewContent(
        questions = questions,
        selected = selected,
        query = query,
        answer = answer,
        onQueryChange = { query = it; answer = "" },
        onSearch = {
            val result = QuestionMatcher.search(query, questions)
            answer = result ?: t.noAnswer
        },
        onToggle = onToggle,
        onShowList = { showList = true },
        onClear = onClear,
        onBack = onBack,
    )
}

@Composable
fun QuestionsViewContent(
    questions: List<Question>,
    selected: Set<String>,
    query: String,
    answer: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onToggle: (String) -> Unit,
    onShowList: () -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val t = LocalAppStrings.current
    val keyboard = LocalSoftwareKeyboardController.current
    val reader = LocalTtsReader.current
    var dictationUnavailable by rememberSaveable { mutableStateOf(false) }
    val dictation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        dictatedQuestion(
            result.resultCode == Activity.RESULT_OK,
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS),
        )?.let(onQueryChange)
    }
    val startDictation = {
        keyboard?.hide()
        reader.stop()
        dictationUnavailable = false
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, t.locale)
            putExtra(RecognizerIntent.EXTRA_PROMPT, t.dictationPrompt)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        try {
            dictation.launch(intent)
        } catch (_: ActivityNotFoundException) {
            dictationUnavailable = true
        } catch (_: SecurityException) {
            dictationUnavailable = true
        }
    }
    val submitSearch = {
        keyboard?.hide()
        onSearch()
    }
    val groups = remember(questions) { questions.groupBy { it.topic } }
    val listenText = remember(t, query, answer, questions) {
        val search = listOf(t.searchAnswers, t.dictateQuestion, query, t.search, answer, t.questionsIntro)
        (search + questions.map { it.text }).filter(String::isNotBlank).joinToString(". ")
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header", contentType = "header") {
                Header(t.questions, onBack) {
                    ListenButton(listenText, "perguntas")
                }
            }
            item(key = "search", contentType = "search") {
                GroupedCard(
                    modifier = Modifier.padding(horizontal = PageMargin),
                    color = BlueTone.background,
                    borderColor = VendanzaBlue.copy(alpha = 0.25f),
                ) {
                    Column(Modifier.padding(18.dp)) {
                        SectionTitle(t.searchAnswers)
                        Spacer(Modifier.height(12.dp))
                        val large = largeText()
                        if (large) Text(t.questionField, style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            value = query,
                            onValueChange = {
                                dictationUnavailable = false
                                onQueryChange(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = !large,
                            maxLines = if (large) 4 else 1,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            label = if (large) null else ({ Text(t.questionField, style = MaterialTheme.typography.bodyMedium) }),
                            trailingIcon = {
                                RoundButton(AppIcons.Microphone, t.dictateQuestion, startDictation, ink = VendanzaBlue)
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) submitSearch() }),
                            // Keep the input distinct from the tinted header.
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = Paper,
                                focusedContainerColor = Paper,
                            ),
                        )
                        if (dictationUnavailable) {
                            Text(
                                t.dictationUnavailable,
                                modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            ListenButton(t.dictationUnavailable, "dictation-unavailable")
                        }
                        Spacer(Modifier.height(10.dp))
                        PrimaryButton(
                            text = t.search,
                            onClick = submitSearch,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = query.isNotBlank(),
                        )
                        AnimatedVisibility(
                            visible = answer.isNotBlank(),
                            enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(150)),
                        ) {
                            Column {
                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    color = Paper,
                                    shape = MaterialTheme.shapes.small,
                                    border = AnswerCardBorder,
                                ) {
                                    Column(
                                        Modifier.fillMaxWidth().padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(t.answerTitle, style = MaterialTheme.typography.titleSmall, color = BlueTone.ink)
                                        Text(answer, style = MaterialTheme.typography.bodyLarge)
                                        HorizontalDivider(color = DividerColor.copy(alpha = 0.65f))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            ListenButton(answer, "resposta")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item(key = "consultation-header", contentType = "section-header") {
                Column(Modifier.padding(start = PageMargin, end = PageMargin, top = 8.dp)) {
                    SectionTitle(t.consultationTitle)
                    Text(t.questionsIntro, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                }
            }
            for ((topic, list) in groups) {
                item(key = "tema-$topic", contentType = "topic-title") {
                    Text(topic, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = PageMargin))
                }
                item(key = "lista-$topic", contentType = "topic-group") {
                    GroupedCard(Modifier.padding(horizontal = PageMargin)) {
                        list.forEachIndexed { i, question ->
                            if (i > 0) HorizontalDivider(color = DividerColor)
                            QuestionRow(
                                text = question.text,
                                chosen = question.id in selected,
                                onToggle = { onToggle(question.id) },
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = selected.isNotEmpty(),
            enter = slideInVertically(tween(220)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(150)),
        ) {
            Surface(color = Paper) {
                Column {
                    HorizontalDivider(color = DividerColor)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PrimaryButton(t.questionCount(selected.size), onShowList, Modifier.weight(1f))
                        TextButton(onClick = onClear, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(t.clearList, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

/** A full-width, checkable question row with a side stripe for the selected state. */
@Composable
private fun QuestionRow(text: String, chosen: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (chosen) Modifier.background(BlueTone.background) else Modifier)
            .then(if (chosen) Modifier.sideStripe(VendanzaBlue, 4.dp) else Modifier)
            .toggleable(value = chosen, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = 60.dp)
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = if (chosen) BlueTone.ink else Paper,
            border = if (chosen) null else UncheckedBoxBorder,
            modifier = Modifier.size(28.dp),
        ) {
            if (chosen) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Check, contentDescription = null, tint = Paper, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue, modifier = Modifier.weight(1f))
    }
}

@Preview(showBackground = true)
@Composable
private fun QuestionsViewPreview() {
    PreviewTheme {
        QuestionsViewContent(
            questions = listOf(
                Question("q1", "Para que serve este medicamento?", "Medicação"),
                Question("q2", "Quais são os sinais de alarme?", "No dia a dia"),
            ),
            selected = setOf("q1"),
            query = "",
            answer = "",
            onQueryChange = {},
            onSearch = {},
            onToggle = {},
            onShowList = {},
            onClear = {},
            onBack = {},
        )
    }
}
