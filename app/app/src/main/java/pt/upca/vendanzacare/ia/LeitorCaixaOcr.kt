package pt.upca.vendanzacare.ia

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import pt.upca.vendanzacare.dominio.CaixaTexto
import pt.upca.vendanzacare.dominio.LinhaOcr

object LeitorCaixaOcr {
    /** Blocking operation. Call on Dispatchers.IO. The Latin model is bundled. */
    fun ler(context: Context, foto: Uri): List<LinhaOcr> {
        val imagem = InputImage.fromFilePath(context, foto)
        val leitor = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            return Tasks.await(leitor.process(imagem)).textBlocks.flatMap { bloco ->
                bloco.lines.map { linha ->
                    val caixa = linha.boundingBox?.let { CaixaTexto(it.left, it.top, it.right, it.bottom) }
                    val confianca = linha.elements.minOfOrNull { it.confidence } ?: linha.confidence
                    LinhaOcr(linha.text, confianca.toDouble().coerceIn(0.0, 1.0), caixa)
                }
            }
        } finally {
            leitor.close()
        }
    }
}
