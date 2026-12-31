package pt.upca.vendanzacare

import com.google.gson.JsonParser
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.GuideQuizRules
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.domain.MAX_TEXT_SCALE
import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.domain.WebVttParser
import pt.upca.vendanzacare.domain.normalizeTextScale
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question
import pt.upca.vendanzacare.repositories.ContentRepository
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.services.local.AssetsContentParser
import pt.upca.vendanzacare.ui.guides.GuidesViewModel
import pt.upca.vendanzacare.ui.questions.dictatedQuestion
import pt.upca.vendanzacare.ui.util.EnglishStrings
import pt.upca.vendanzacare.ui.util.PortugueseStrings

class ContentAssetsTest {

    @Test
    fun dictationUsesOnlyTheFirstUsableMatchFromSuccessfulRecognition() {
        assertEquals("pt-PT", PortugueseStrings.locale)
        assertEquals("en-GB", EnglishStrings.locale)
        assertEquals("How?", dictatedQuestion(true, listOf(" ", " How? ", "Why?")))
        assertEquals(null, dictatedQuestion(false, listOf("Cancelled")))
        assertEquals(null, dictatedQuestion(true, listOf(" ", "")))
        assertEquals(null, dictatedQuestion(true, null))
    }

    private fun modules(file: String) = AssetsContentParser.readGuides(mainFile("assets/$file").readText())
        .associateBy { it.id }

    @Test
    fun malformedOptionalActivitiesDoNotHideTheUnderlyingGuide() {
        val guide = AssetsContentParser.readGuides(
            """
                {"modulos":[{"id":"guide","titulo":"Safety","seccoes":[{"titulo":"Review","texto":"Details"}],
                 "checklist":{"titulo":"Checklist","itens":[""]},"quiz":{"titulo":"Review","perguntas":[null]}}]}
            """.trimIndent(),
        ).single()
        assertEquals("Details", guide.sections.single().text)
        assertEquals(null, guide.checklist)
        assertEquals(null, guide.quiz)
    }

    @Test
    fun parserPreservesAllBundledSectionsVideoFilesAndCaptions() {
        for (file in listOf("conteudo.json", "conteudo_en.json")) {
            val parsed = modules(file)
            assertEquals(12, parsed.size)
            assertEquals(52, parsed.values.sumOf { it.sections.size })
            val source = JsonParser.parseString(mainFile("assets/$file").readText()).asJsonObject
            for (module in source.getAsJsonArray("modulos")) {
                val raw = module.asJsonObject
                val guide = parsed.getValue(raw["id"].asString)
                val video = raw.getAsJsonObject("video")
                assertEquals(video["ficheiro"].asString, guide.video?.file)
                assertEquals(video["legendas"].asString, guide.video?.captions)
                assertEquals(video["duracaoSegundos"].asInt, guide.video?.durationSeconds)
                assertEquals(raw.get("accao")?.asString, guide.action)
                val sections = raw.getAsJsonArray("seccoes")
                assertEquals(sections.size(), guide.sections.size)
                guide.sections.forEachIndexed { index, section ->
                    val original = sections[index].asJsonObject
                    assertEquals(original["titulo"].asString, section.title)
                    assertEquals(original["texto"].asString, section.text)
                    assertEquals(original["destaque"]?.asBoolean ?: false, section.highlight)
                    assertEquals(original.getAsJsonArray("pontos")?.map { it.asString }.orEmpty(), section.points)
                }
            }
        }
    }

    @Test
    fun onlySurgeryAndFallsHaveSixTranslatedChecklistItems() {
        val pt = modules("conteudo.json").filterValues { it.checklist != null }
        val en = modules("conteudo_en.json").filterValues { it.checklist != null }
        assertEquals(setOf("cirurgia", "quedas"), pt.keys)
        assertEquals(pt.keys, en.keys)
        for (id in pt.keys) {
            val original = requireNotNull(pt.getValue(id).checklist)
            val translation = requireNotNull(en.getValue(id).checklist)
            assertTranslated(original.title, translation.title)
            assertEquals(6, original.items.size)
            assertEquals(original.items.size, translation.items.size)
            original.items.zip(translation.items).forEach { (a, b) -> assertTranslated(a, b) }
        }
    }

    private fun assertTranslated(original: String, translation: String) {
        assertTrue(original.isNotBlank())
        assertTrue(translation.isNotBlank())
        assertNotEquals(original.trim(), translation.trim())
    }

    @Test
    fun onlyErrorsAndPreventionHaveValidTranslatedQuizzesWithMatchingAnswerKeys() {
        val counts = mapOf("erros" to 4, "prevencao" to 5)
        val pt = modules("conteudo.json").filterValues { it.quiz != null }
        val en = modules("conteudo_en.json").filterValues { it.quiz != null }
        assertEquals(counts.keys, pt.keys)
        assertEquals(pt.keys, en.keys)
        for ((id, count) in counts) {
            val original = requireNotNull(pt.getValue(id).quiz)
            val translation = requireNotNull(en.getValue(id).quiz)
            assertTrue(GuideQuizRules.isValid(original))
            assertTrue(GuideQuizRules.isValid(translation))
            assertTranslated(original.title, translation.title)
            assertEquals(count, original.questions.size)
            assertEquals(count, translation.questions.size)
            original.questions.zip(translation.questions).forEach { (a, b) ->
                assertTranslated(a.prompt, b.prompt)
                assertTranslated(a.explanation, b.explanation)
                assertEquals(a.correctIndex, b.correctIndex)
                assertTrue(a.options.size >= 2)
                assertEquals(a.options.size, b.options.size)
                a.options.zip(b.options).forEach { (first, second) -> assertTranslated(first, second) }
            }
        }
    }

    @Test
    fun beforeSurgeryAdviceRefersMedicationChangesToTheClinicalTeam() {
        for ((language, file, phrase) in listOf(
            Triple("pt", "conteudo.json", "equipa clínica"),
            Triple("en", "conteudo_en.json", "clinical team"),
        )) {
            val modules = JsonParser.parseString(mainFile("assets/$file").readText()).asJsonObject["modulos"].asJsonArray
            val surgery = modules.single { it.asJsonObject["id"].asString == "cirurgia" }.asJsonObject
            val advice = surgery["seccoes"].asJsonArray.first().asJsonObject["texto"].asString
            val subtitles = "assets/subtitles/$language/cirurgia.vtt"
            val cues = WebVttParser.parse(mainFile(subtitles).readText())
            val captionText = cues.joinToString(" ") { it.text }
            assertEquals(subtitles, advice, cues[1].text.substringAfterLast('\n') + " " + cues[2].text)
            for ((source, text) in listOf(file to advice, subtitles to captionText)) {
                assertTrue(source, phrase in text)
                assertTrue(source, "têm de ser suspensos" !in text && "need to be paused" !in text)
            }
        }
    }

    private fun mainFile(relative: String): File {
        val candidates = listOf(File("src/main/$relative"), File("app/src/main/$relative"))
        return candidates.first { it.exists() }
    }

    @Test
    fun containsTwelveGuidesWithPtEnParity() {
        val ptRoot = JsonParser.parseString(mainFile("assets/conteudo.json").readText()).asJsonObject
        val enRoot = JsonParser.parseString(mainFile("assets/conteudo_en.json").readText()).asJsonObject
        val ptModules = ptRoot.getAsJsonArray("modulos")
        val enModules = enRoot.getAsJsonArray("modulos")

        assertEquals(12, ptModules.size())
        assertEquals(12, enModules.size())
        assertEquals(0, Regex("TODO").findAll(mainFile("assets/conteudo.json").readText()).count())
        assertEquals(0, Regex("TODO").findAll(mainFile("assets/conteudo_en.json").readText()).count())

        var totalSections = 0
        for (i in 0 until ptModules.size()) {
            val pt = ptModules[i].asJsonObject
            val en = enModules[i].asJsonObject
            assertEquals(pt["id"].asString, en["id"].asString)
            assertEquals(pt["icone"].asString, en["icone"].asString)
            assertEquals(pt.get("accao")?.asString, en.get("accao")?.asString)
            assertTrue(en["titulo"].asString.isNotBlank())
            assertTrue(en["resumo"].asString.isNotBlank())
            assertNotEquals(pt["titulo"].asString, en["titulo"].asString)

            val ptSections = pt.getAsJsonArray("seccoes")
            val enSections = en.getAsJsonArray("seccoes")
            assertEquals("Section count mismatch for ${pt["id"].asString}", ptSections.size(), enSections.size())
            totalSections += ptSections.size()

            val ptVideo = pt.getAsJsonObject("video")
            val enVideo = en.getAsJsonObject("video")
            assertTrue("Missing video metadata for ${pt["id"].asString}", ptVideo != null && enVideo != null)
            assertEquals(ptVideo["ficheiro"].asString, enVideo["ficheiro"].asString)
            assertEquals(ptVideo["legendas"].asString, enVideo["legendas"].asString)
            assertEquals(ptVideo["duracaoSegundos"].asInt, enVideo["duracaoSegundos"].asInt)
            assertTrue(ptVideo["duracaoSegundos"].asInt > 0)

            for (j in 0 until ptSections.size()) {
                val ps = ptSections[j].asJsonObject
                val es = enSections[j].asJsonObject
                assertTrue(es["titulo"].asString.isNotBlank())
                assertTrue(es["texto"].asString.isNotBlank())
                assertEquals(ps.get("destaque")?.asBoolean ?: false, es.get("destaque")?.asBoolean ?: false)
                val ptPoints = ps.getAsJsonArray("pontos")?.size() ?: 0
                val enPoints = es.getAsJsonArray("pontos")?.size() ?: 0
                assertEquals(ptPoints, enPoints)
            }
        }
        assertEquals(52, totalSections)
    }

    @Test
    fun containsSeventeenQuestionsWithPtEnParity() {
        val ptList = JsonParser.parseString(mainFile("assets/perguntas.json").readText()).asJsonObject.getAsJsonArray("perguntas")
        val enList = JsonParser.parseString(mainFile("assets/perguntas_en.json").readText()).asJsonObject.getAsJsonArray("perguntas")

        assertEquals(17, ptList.size())
        assertEquals(17, enList.size())

        val ptTopics = mutableSetOf<String>()
        val enTopics = mutableSetOf<String>()
        for (i in 0 until ptList.size()) {
            val pt = ptList[i].asJsonObject
            val en = enList[i].asJsonObject
            assertEquals(pt["id"].asString, en["id"].asString)
            assertTrue(en["tema"].asString.isNotBlank())
            assertTrue(en["texto"].asString.isNotBlank())
            assertNotEquals(pt["texto"].asString, en["texto"].asString)
            ptTopics += pt["tema"].asString
            enTopics += en["tema"].asString
        }
        assertEquals(4, ptTopics.size)
        assertEquals(4, enTopics.size)
    }

    @Test
    fun englishStringResourcesMatchDefaultKeys() {
        val keyRegex = Regex("""name="([^"]+)"""")
        val ptKeys = keyRegex.findAll(mainFile("res/values/strings.xml").readText()).map { it.groupValues[1] }.toSet()
        val enKeys = keyRegex.findAll(mainFile("res/values-en/strings.xml").readText()).map { it.groupValues[1] }.toSet()
        assertEquals(ptKeys, enKeys)
    }

    @Test
    fun normalizesThreeTierAndLegacyTextScales() {
        assertEquals(NORMAL_TEXT_SCALE, normalizeTextScale(0.8f), 0.001f)
        assertEquals(NORMAL_TEXT_SCALE, normalizeTextScale(1.0f), 0.001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.3f), 0.001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.5f), 0.001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(1.6f), 0.001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(2.0f), 0.001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(2.5f), 0.001f)
    }

    @Test
    fun bundledGuideVideosAndBilingualSubtitlesMatchOneToOne() {
        val modules = JsonParser.parseString(mainFile("assets/conteudo.json").readText())
            .asJsonObject
            .getAsJsonArray("modulos")
        assertEquals(12, modules.size())

        for (item in modules) {
            val module = item.asJsonObject
            val id = module["id"].asString
            val video = module.getAsJsonObject("video")
            val rawName = "guia_" + id.replace("-", "_") + ".mp4"
            val mp4 = mainFile("res/raw/$rawName")
            assertTrue("Missing raw video $rawName", mp4.isFile && mp4.length() > 0L)
            assertTrue("Video $rawName exceeds 2.4 MiB gate (${mp4.length()} bytes)", mp4.length() <= 2_516_582L)

            val vttName = video["legendas"].asString
            val ptVtt = mainFile("assets/subtitles/pt/$vttName")
            val enVtt = mainFile("assets/subtitles/en/$vttName")
            assertTrue("Missing PT subtitles for $id", ptVtt.isFile)
            assertTrue("Missing EN subtitles for $id", enVtt.isFile)

            val ptCues = WebVttParser.parse(ptVtt.readText())
            val enCues = WebVttParser.parse(enVtt.readText())
            assertTrue("Empty cues for $id", ptCues.isNotEmpty())
            assertEquals("Cue count mismatch for $id", ptCues.size, enCues.size)

            for (idx in ptCues.indices) {
                assertEquals("Start timestamp mismatch for $id cue ${idx + 1}", ptCues[idx].startMs, enCues[idx].startMs)
                assertEquals("End timestamp mismatch for $id cue ${idx + 1}", ptCues[idx].endMs, enCues[idx].endMs)
                assertTrue("Blank EN cue text for $id cue ${idx + 1}", enCues[idx].text.isNotBlank())
                assertNotEquals("Untranslated EN cue for $id cue ${idx + 1}", ptCues[idx].text, enCues[idx].text)
            }
        }
    }

    @Test
    fun parsesWebVttCuesAndResolvesActiveCaptionByTimestamp() {
        val sample = """
            WEBVTT

            1
            00:00:00.000 --> 00:00:04.500
            Knowing who you are
            Your wristband protects you.

            2
            00:00:04.500 --> 00:00:08.250
            Always confirm your name.
        """.trimIndent()

        val cues = WebVttParser.parse(sample)
        assertEquals(2, cues.size)
        assertEquals(0L, cues[0].startMs)
        assertEquals(4500L, cues[0].endMs)
        assertEquals("Knowing who you are\nYour wristband protects you.", cues[0].text)
        assertEquals("Knowing who you are\nYour wristband protects you.", WebVttParser.activeText(cues, 0L))
        assertEquals("Knowing who you are\nYour wristband protects you.", WebVttParser.activeText(cues, 4499L))
        assertEquals("Always confirm your name.", WebVttParser.activeText(cues, 4500L))
        assertEquals("", WebVttParser.activeText(cues, 8250L))
        assertEquals("", WebVttParser.activeText(cues, -1L))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun guidesViewModelSwitchesContentByLanguage() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val fake = object : ContentRepository {
                override fun videoPath(video: GuideVideo): String? = null
                override fun guides(language: String) = listOf(
                    GuideModule("identificacao", if (language == "en") "Knowing who you are" else "Saber quem é", "", "pessoa", emptyList()),
                )
                override fun guide(id: String, language: String) = guides(language).firstOrNull { it.id == id }
                override fun questions(language: String) = listOf(
                    Question(
                        id = "dia-1",
                        text = if (language == "en") "Could you write that down?" else "Pode escrever isso?",
                        topic = if (language == "en") "Day to day" else "No dia a dia",
                    ),
                )
            }
            val model = GuidesViewModel(fake, dispatcher)
            val ptState = model.state.filterIsInstance<ResultWrapper.Success<GuidesViewModel.UiState>>().first().data
            assertEquals("Saber quem é", ptState.guides.single().title)
            assertEquals("Pode escrever isso?", ptState.questions.single().text)

            model.setLanguage("en")
            val enState = model.state
                .filterIsInstance<ResultWrapper.Success<GuidesViewModel.UiState>>()
                .first { it.data.guides.single().title == "Knowing who you are" }
                .data
            assertEquals("Knowing who you are", enState.guides.single().title)
            assertEquals("Could you write that down?", enState.questions.single().text)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
