package pt.upca.vendanzacare

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import pt.upca.vendanzacare.dominio.*
import java.io.File

class ExtracaoTest {
    @Test fun avaliarTranscricoesComOExtratorDaAplicacao() {
        val json = JsonParser.parseString(File("src/main/assets/medicamentos_pt.json").readText()).asJsonObject
        val extrator = ExtratorMedicamento(json.entrySet().associate { (marca, p) ->
            marca to p.asJsonArray.map { it.asString }
        })
        val casos = JsonParser.parseString(File("../../ai/data/sample_eval.json").readText()).asJsonArray
        val previsoes = JsonObject()
        for (caso in casos.map { it.asJsonObject }) {
            val linhas = caso["linhas"].asJsonArray.map { it.asJsonObject }.map {
                LinhaOcr(it["texto"].asString, it["confianca"].asDouble)
            }
            val r = extrator.extrair(linhas)
            val campos = JsonObject().apply {
                addProperty("marca", r.marca.texto)
                addProperty("principio", r.principio.texto)
                addProperty("dosagem", r.dosagem.texto)
                addProperty("forma", r.forma.texto)
            }
            previsoes.add(caso["id"].asString, campos)
        }
        File("build/reports/ocr/predictions.json").apply { requireNotNull(parentFile).mkdirs(); writeText(previsoes.toString()) }
        for (caso in casos.map { it.asJsonObject })
            assertEquals(caso["id"].asString, caso["esperado"], previsoes[caso["id"].asString])
    }

    @Test fun recusaIntervalosEMisturasIncompletas() {
        val extrator = ExtratorMedicamento(mapOf("Brufen" to listOf("ibuprofeno")))
        for (impressa in listOf("20–40 mg", "20 a 40 mg", "1.000 UI")) {
            assertEquals("", extrator.extrair(listOf(LinhaOcr("Brufen $impressa", 1.0))).dosagem.texto)
        }
        assertEquals(Extracao(), extrator.extrair(listOf(LinhaOcr("ibuprofeno + outra substância", 1.0))))
        for (impressa in listOf("5 ml", "100 UI", "0,5 g")) {
            assertEquals(impressa, extrator.extrair(listOf(LinhaOcr("Brufen $impressa", 1.0))).dosagem.texto)
        }
    }

    @Test fun naoAssociaDosagemDeOutraColuna() {
        val leitor = ExtratorMedicamento(mapOf("Brufen" to listOf("ibuprofeno")))
        val r = leitor.extrair(listOf(LinhaOcr("Brufen", 0.99, CaixaTexto(0, 0, 120, 25)),
            LinhaOcr("400 mg", 0.99, CaixaTexto(500, 60, 630, 85))))
        assertEquals("ibuprofeno", r.principio.texto)
        assertEquals("", r.dosagem.texto)
    }

    @Test fun perguntarExigeValidacaoERecusaEmpates() {
        val p = Pergunta("x", "Quais são os riscos?", "Consulta")
        assertEquals(Perguntar.SEM_RESPOSTA, Perguntar.procurar(p.texto, listOf(p)))
        val validada = p.copy(validadaULSBE = true, resposta = "Texto de ensaio")
        assertEquals(Perguntar.SEM_RESPOSTA, Perguntar.procurar(p.texto, listOf(p.copy(validadaULSBE = true))))
        assertEquals("Texto de ensaio", Perguntar.procurar("QUAIS são os riscos", listOf(validada)))
        assertEquals(Perguntar.SEM_RESPOSTA, Perguntar.procurar("outra pergunta", listOf(validada)))
        assertEquals(Perguntar.SEM_RESPOSTA, Perguntar.procurar(p.texto, listOf(validada, validada)))
    }
}
