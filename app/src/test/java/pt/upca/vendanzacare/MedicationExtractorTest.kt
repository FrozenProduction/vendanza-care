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
    private fun readInstruction(vararg lines: String): OcrExtraction =
        MedicationExtractor(mapOf("Brufen" to listOf("ibuprofeno")))
            .extract(listOf(OcrLine("Brufen", 1.0)) + lines.map { OcrLine(it, 1.0) })

    @Test fun neverUsesTheLastNumberOfAFractionOrRangeAsTheDose() {
        for (amount in listOf("1/4", "3/4", "1 / 2", "1/ 2", "1-2", "1 a 2", "0,5 até 1", "1 1/2")) {
            assertEquals(amount, "", readInstruction("Tomar $amount comprimidos").dose.text)
        }
        for (half in listOf("1/2", "meio", "meia")) {
            assertEquals("1/2 comprimido", readInstruction("Tomar $half comprimido").dose.text)
        }
        assertEquals("2,5 ml", readInstruction("Tomar 2.5 ml").dose.text)
        assertEquals("12 gotas", readInstruction("Tomar 12 gotas").dose.text)
    }

    @Test fun negatedInstructionsDoNotSuggestNotesOrMorningAlarms() {
        for (text in listOf("Não tomar em jejum", "Nunca tomar em jejum", "Evitar tomar com água", "Tomar sem jejum")) {
            val result = readInstruction(text)
            assertEquals(text, "", result.note.text)
            assertTrue(text, result.suggestedTimes.isEmpty())
        }
    }

    @Test fun negatedLinesNeverSupplyAnyScheduleFields() {
        for (text in listOf("Não tomar 1 comprimido às 09h", "Não tomar 1 comprimido de 12/12h em jejum durante 7 dias")) {
            val result = readInstruction(text)
            assertEquals(text, "", result.dose.text)
            assertTrue(text, result.suggestedTimes.isEmpty())
            assertNull(text, result.durationDays)
            assertEquals(text, "", result.note.text)
        }
        assertEquals(listOf(1200), readInstruction("Não tomar às 09h", "Tomar às 20h").suggestedTimes)
    }

    @Test fun printedClocksReplaceIntervalDefaultsOnlyWhenCountsAgree() {
        assertEquals(listOf(540, 1260), readInstruction("12/12h às 09h e 21h").suggestedTimes)
        for (text in listOf("12/12h às 09h", "8/8h às 09h e 21h", "12/12h às 09h e 09h")) {
            assertTrue(text, readInstruction(text).suggestedTimes.isEmpty())
        }
    }

    @Test fun checksIntervalSpacingIncludingTheGapAcrossMidnight() {
        assertTrue(readInstruction("12/12h às 08h e 09h").suggestedTimes.isEmpty())
        assertTrue(readInstruction("8/8h às 06h, 12h e 18h").suggestedTimes.isEmpty())
        assertEquals(listOf(480, 1080), readInstruction("12/12h às 18h e 08h").suggestedTimes)
        assertEquals(listOf(480, 780, 1200), readInstruction("3 vezes ao dia às 08h, 13h e 20h").suggestedTimes)
    }

    @Test fun asNeededMarkerOnAnotherLineSuppressesThePrintedSchedule() {
        val instruction = "Tomar 1 comprimido às 09h durante 3 dias com água"
        for (result in listOf(readInstruction(instruction, "S.O.S."), readInstruction("S.O.S.", instruction))) {
            assertEquals("ibuprofeno", result.ingredient.text)
            assertTrue(result.suggestedTimes.isEmpty())
            assertEquals("", result.dose.text)
            assertNull(result.durationDays)
            assertEquals("", result.note.text)
        }
    }

    @Test fun asNeededInstructionsAndPrintingTimesNeverCreateAlarms() {
        for (condition in listOf("S.O.S.", "S. O. S.", "se necessário", "em caso de dor", "quando tiver dor")) {
            assertTrue(condition, readInstruction("Tomar 1 comprimido às 09h $condition").suggestedTimes.isEmpty())
        }
        assertTrue(readInstruction("Impresso 14:30").suggestedTimes.isEmpty())
    }

    @Test fun evaluatesTranscriptsWithProductionExtractor() {
        val json = JsonParser.parseString(File("src/main/assets/medicamentos_pt.json").readText()).asJsonObject
        val extractor = MedicationExtractor(json.entrySet().associate { (brand, p) ->
            brand to p.asJsonArray.map { it.asString }
        })
        val cases = JsonParser.parseString(File("../ai/data/sample_eval.json").readText()).asJsonArray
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
        for (printed in listOf("20\u201340 mg", "20\u201440 mg", "20 a 40 mg", "1.000 UI")) {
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

    @Test fun extractsPrintedPortugueseScheduleAndSkipsPrn() {
        val extractor = MedicationExtractor(
            mapOf(
                "Ben-u-ron" to listOf("paracetamol"),
                "Omeprazol" to listOf("omeprazol"),
            ),
        )

        val every12h = extractor.extract(
            listOf(
                OcrLine("Ben-u-ron 500 mg comprimidos", 0.99),
                OcrLine("Tomar 1 comprimido de 12 em 12 horas", 0.95),
            ),
        )
        assertEquals("1 comprimido", every12h.dose.text)
        assertEquals(listOf(8 * 60, 20 * 60), every12h.suggestedTimes)

        val fasting = extractor.extract(
            listOf(
                OcrLine("Omeprazol 20 mg cápsulas", 0.99),
                OcrLine("Tomar uma cápsula de manhã em jejum", 0.95),
            ),
        )
        assertEquals("1 cápsula", fasting.dose.text)
        assertEquals(listOf(8 * 60), fasting.suggestedTimes)
        assertEquals("em jejum", fasting.note.text)

        val explicitClocks = extractor.extract(
            listOf(
                OcrLine("Ben-u-ron 500 mg comprimidos", 0.99),
                OcrLine("Tomar às 08:30 e às 20:30", 0.95),
            ),
        )
        assertEquals(listOf(8 * 60 + 30, 20 * 60 + 30), explicitClocks.suggestedTimes)

        val prn = extractor.extract(
            listOf(
                OcrLine("Ben-u-ron 500 mg comprimidos", 0.99),
                OcrLine("Tomar 1 comprimido em SOS se dor à noite", 0.95),
            ),
        )
        assertEquals("", prn.dose.text)
        assertTrue(prn.suggestedTimes.isEmpty())
        assertNull(prn.durationDays)
    }

    @Test fun extractsPortugueseGenericComboMicrogramsDurationAndFormModifiers() {
        val extractor = MedicationExtractor(
            mapOf(
                "Lipitor" to listOf("atorvastatina"),
                "Augmentin" to listOf("amoxicilina", "ácido clavulânico"),
                "Clamoxyl" to listOf("amoxicilina"),
                "Eutirox" to listOf("levotiroxina"),
                "Ben-u-ron" to listOf("paracetamol"),
                "Zentiva" to listOf("atorvastatina"),
            ),
        )

        // Generic box with form modifiers and manufacturer lab never leaks lab-only brand.
        val generic = extractor.extract(
            listOf(
                OcrLine("Atorvastatina Zentiva", 0.98),
                OcrLine("20 mg comprimidos revestidos por película", 0.97),
            ),
        )
        assertEquals("", generic.brand.text)
        assertEquals("atorvastatina", generic.ingredient.text)
        assertEquals("20 mg", generic.strength.text)
        assertEquals("comprimidos", generic.form.text)

        // Combination antibiotic subsumes component match and parses dual strength cleanly.
        val combo = extractor.extract(
            listOf(
                OcrLine("Amoxicilina + Ácido Clavulânico Sandoz", 0.98),
                OcrLine("875 mg + 125 mg comprimidos revestidos", 0.97),
                OcrLine("Tomar 1 comp de 12/12h durante 7 dias", 0.95),
            ),
        )
        assertEquals("amoxicilina + ácido clavulânico", combo.ingredient.text)
        assertEquals("875 mg + 125 mg", combo.strength.text)
        assertEquals("comprimidos", combo.form.text)
        assertEquals("1 comprimido", combo.dose.text)
        assertEquals(listOf(8 * 60, 20 * 60), combo.suggestedTimes)
        assertEquals(7, combo.durationDays)

        // Micrograms normalize to mcg, weeks convert to days, and duration ranges abstain.
        val thyroid = extractor.extract(
            listOf(
                OcrLine("Eutirox 50 microgramas", 0.99),
                OcrLine("comprimidos", 0.99),
                OcrLine("Tratamento de 2 semanas", 0.95),
            ),
        )
        assertEquals("Eutirox", thyroid.brand.text)
        assertEquals("levotiroxina", thyroid.ingredient.text)
        assertEquals("50 mcg", thyroid.strength.text)
        assertEquals("comprimidos", thyroid.form.text)
        assertEquals(14, thyroid.durationDays)

        val sachetsRange = extractor.extract(
            listOf(
                OcrLine("Ben-u-ron 1000 mg saquetas", 0.99),
                OcrLine("Tomar 1 saqueta durante 5 a 7 dias", 0.95),
            ),
        )
        assertEquals("saquetas", sachetsRange.form.text)
        assertNull(sachetsRange.durationDays)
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
