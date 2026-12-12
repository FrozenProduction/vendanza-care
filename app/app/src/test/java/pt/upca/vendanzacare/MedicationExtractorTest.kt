package pt.upca.vendanzacare

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import pt.upca.vendanzacare.domain.MedicationExtractor
import pt.upca.vendanzacare.domain.QuestionMatcher
import pt.upca.vendanzacare.models.OcrExtraction
import pt.upca.vendanzacare.models.OcrLine
import pt.upca.vendanzacare.models.Question
import pt.upca.vendanzacare.models.TextBounds

class MedicationExtractorTest {
    @Test fun evaluatesTranscriptsWithProductionExtractor() {
        val json = JsonParser.parseString(File("src/main/assets/medicamentos_pt.json").readText()).asJsonObject
        val extractor = MedicationExtractor(json.entrySet().associate { (brand, p) ->
            brand to p.asJsonArray.map { it.asString }
        })
        val cases = JsonParser.parseString(File("../../ai/data/sample_eval.json").readText()).asJsonArray
        val predictions = JsonObject()
        for (sampleCase in cases.map { it.asJsonObject }) {
            val lines = sampleCase["linhas"].asJsonArray.map { it.asJsonObject }.map {
                OcrLine(it["texto"].asString, it["confianca"].asDouble)
            }
            val r = extractor.extract(lines)
            val fields = JsonObject().apply {
                addProperty("marca", r.brand.text)
                addProperty("principio", r.ingredient.text)
                addProperty("dosagem", r.strength.text)
                addProperty("forma", r.form.text)
            }
            predictions.add(sampleCase["id"].asString, fields)
        }
        File("build/reports/ocr/predictions.json").apply { requireNotNull(parentFile).mkdirs(); writeText(predictions.toString()) }
        for (sampleCase in cases.map { it.asJsonObject })
            assertEquals(sampleCase["id"].asString, sampleCase["esperado"], predictions[sampleCase["id"].asString])
    }

    @Test fun rejectsRangesAndIncompleteMixtures() {
        val extractor = MedicationExtractor(mapOf("Brufen" to listOf("ibuprofeno")))
        for (printed in listOf("20–40 mg", "20 a 40 mg", "1.000 UI")) {
            assertEquals("", extractor.extract(listOf(OcrLine("Brufen $printed", 1.0))).strength.text)
        }
        assertEquals(OcrExtraction(), extractor.extract(listOf(OcrLine("ibuprofeno + outra substância", 1.0))))
        for (printed in listOf("5 ml", "100 UI", "0,5 g")) {
            assertEquals(printed, extractor.extract(listOf(OcrLine("Brufen $printed", 1.0))).strength.text)
        }
    }

    @Test fun rejectsStrengthFromAnotherColumn() {
        val reader = MedicationExtractor(mapOf("Brufen" to listOf("ibuprofeno")))
        val r = reader.extract(listOf(OcrLine("Brufen", 0.99, TextBounds(0, 0, 120, 25)),
            OcrLine("400 mg", 0.99, TextBounds(500, 60, 630, 85))))
        assertEquals("ibuprofeno", r.ingredient.text)
        assertEquals("", r.strength.text)
    }

    @Test fun requiresValidationAndRejectsTies() {
        val p = Question("x", "Quais são os riscos?", "Consulta")
        assertNull(QuestionMatcher.search(p.text, listOf(p)))
        val approved = p.copy(approvedByULSBE = true, answer = "Texto de ensaio")
        assertNull(QuestionMatcher.search(p.text, listOf(p.copy(approvedByULSBE = true))))
        assertEquals("Texto de ensaio", QuestionMatcher.search("QUAIS são os riscos", listOf(approved)))
        assertNull(QuestionMatcher.search("outra pergunta", listOf(approved)))
        assertNull(QuestionMatcher.search(p.text, listOf(approved, approved)))
    }
}
