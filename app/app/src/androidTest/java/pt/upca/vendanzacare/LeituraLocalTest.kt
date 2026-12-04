package pt.upca.vendanzacare

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import pt.upca.vendanzacare.dados.*
import pt.upca.vendanzacare.dominio.*
import pt.upca.vendanzacare.ia.LeitorCaixaOcr
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LeituraLocalTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun leImagensSinteticasDeCaixaEGuia() {
        Conteudo.ler(context)
        val leitor = ExtratorMedicamento(Dicionario.catalogo.entradas)
        val casos = listOf(
            listOf("Ben-u-ron 500 mg comprimidos") to listOf("paracetamol", "500 mg"),
            listOf("Guia de tratamento", "Omeprazol 20 mg", "Tomar uma cápsula de manhã") to listOf("omeprazol", "20 mg"),
        )
        for ((linhas, esperado) in casos) {
            val imagem = Bitmap.createBitmap(1400, 480, Bitmap.Config.ARGB_8888)
            val pagina = Canvas(imagem)
            pagina.drawColor(Color.WHITE)
            val tinta = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 58f }
            linhas.forEachIndexed { i, linha -> pagina.drawText(linha, 50f, 90f + 115f * i, tinta) }
            val ficheiro = File.createTempFile("ocr-teste-", ".png", context.cacheDir)
            try {
                ficheiro.outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
                val sinais = LeitorCaixaOcr.ler(context, Uri.fromFile(ficheiro))
                assertTrue(sinais.any { it.caixa != null })
                val r = leitor.extrair(sinais)
                assertEquals(esperado, listOf(r.principio.texto, r.dosagem.texto))
            } finally {
                imagem.recycle()
                ficheiro.delete()
            }
        }
    }

    @Test fun migracaoPreservaFotoEEntregaApenasAoConvidado() {
        val raiz = File(context.filesDir, "fotos/teste-${UUID.randomUUID()}")
        val prefixo = raiz.name + "_"
        val preferenciasDeTeste = mutableSetOf<String>()
        val isolado = object : ContextWrapper(context) {
            override fun getFilesDir() = raiz
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                preferenciasDeTeste += prefixo + name
                return baseContext.getSharedPreferences(prefixo + name, mode)
            }
        }
        try {
            val antiga = File(raiz, "fotos/legado.jpg").apply { parentFile!!.mkdirs(); writeText("imagem de teste") }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fotos", antiga)
            val lista = JSONArray().put(JSONObject().put("id", "legado").put("nome", "Exemplo").put("foto", uri.toString()))
            val origem = isolado.getSharedPreferences("vendanzacare_medicacao", 0)
            origem.edit().putString("lista", lista.toString()).commit()
            assertTrue(MedicacaoStore(isolado, "outra_pessoa").listar().isEmpty())
            val med = MedicacaoStore(isolado, EspacoLocal.CONVIDADO).listar().single()
            assertEquals("legado", med.id)
            assertFalse(antiga.exists())
            assertTrue(origem.all.isEmpty())
            val nova = File(raiz, "fotos/local_guest/legado.jpg")
            assertEquals("imagem de teste", nova.readText())
            assertEquals(FileProvider.getUriForFile(context, "${context.packageName}.fotos", nova).toString(), med.foto)
            EspacoLocal.migrar(isolado)
            assertEquals(listOf(med), MedicacaoStore(isolado, EspacoLocal.CONVIDADO).listar())
        } finally {
            preferenciasDeTeste.forEach(context::deleteSharedPreferences)
            raiz.deleteRecursively()
        }
    }

    @Test fun separaListasTomasContactosPerguntasEFotografias() {
        val a = UUID.randomUUID().toString()
        val b = UUID.randomUUID().toString()
        val med = Medicamento("teste", "Exemplo")
        MedicacaoStore(context, a).guardar(med)
        ContactosStore(context, a).guardar(Contacto("c", "Teste", "000"))
        Preferencias(context, a).guardarPerguntas(setOf("p"))
        RegistoTomas(context, a).marcar(RegistoTomas.dia(), listOf("t"), true)
        val foto = Fotos(a).novoDestino(context)
        try {
            assertEquals(listOf(med), MedicacaoStore(context, a).listar())
            assertTrue(MedicacaoStore(context, b).listar().isEmpty())
            assertTrue(ContactosStore(context, b).listar().isEmpty())
            assertTrue(Preferencias(context, b).perguntasEscolhidas().isEmpty())
            assertTrue(RegistoTomas(context, b).tomadas(RegistoTomas.dia()).isEmpty())
            // Model the camera writing an actual image to the granted destination.
            val imagem = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            try {
                context.contentResolver.openOutputStream(foto)!!.use {
                    assertTrue(imagem.compress(Bitmap.CompressFormat.JPEG, 85, it))
                }
            } finally {
                imagem.recycle()
            }
            assertNull(Fotos(b).miniatura(context, foto.toString()))
            assertNull(Fotos(b).confirmar(context, foto.toString()))
            val guardada = Fotos(a).confirmar(context, foto.toString())!!
            assertTrue(guardada.contains("/fotos/$a/"))
            assertNull(Fotos(b).confirmar(context, guardada))
            Fotos(a).apagarSeNossa(context, guardada)
        } finally {
            Fotos(a).apagarSeNossa(context, foto.toString())
            for (uid in listOf(a, b)) {
                for (nome in listOf("medicacao", "prefs", "contactos", "tomas"))
                    context.deleteSharedPreferences("vendanzacare_${nome}_$uid")
            }
        }
    }
}
