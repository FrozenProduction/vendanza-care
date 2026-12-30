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
import pt.upca.vendanzacare.domain.WebVttParser
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question
import pt.upca.vendanzacare.repositories.ContentRepository
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.guides.GuidesViewModel
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.domain.MAX_TEXT_SCALE
import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.domain.normalizeTextScale

class ContentAssetsTest {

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
