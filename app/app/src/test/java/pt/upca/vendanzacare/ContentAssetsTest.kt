package pt.upca.vendanzacare

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentAssetsTest {

    private fun assets(name: String): File {
        val candidates = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name"))
        return candidates.first { it.exists() }
    }

    @Test
    fun containsTwelveGuides() {
        val text = assets("conteudo.json").readText()
        assertEquals(12, Regex("\"id\":\\s*\"").findAll(text).count())
        assertTrue(Regex("\"seccoes\"").findAll(text).count() == 12)
        assertEquals(0, Regex("TODO").findAll(text).count())
    }

    @Test
    fun containsQuestions() {
        val text = assets("perguntas.json").readText()
        assertEquals(17, Regex("\"id\":\\s*\"").findAll(text).count())
        assertTrue(text.contains("\"tema\""))
    }
}
