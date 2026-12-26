package pt.upca.vendanzacare.services.ocr

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import pt.upca.vendanzacare.models.OcrLine
import pt.upca.vendanzacare.models.TextBounds

object MlKitBoxOcrReader {
    /** Runs the bundled Latin recognizer synchronously. Call from an IO dispatcher. */
    fun read(context: Context, photo: Uri): List<OcrLine> {
        val image = InputImage.fromFilePath(context, photo)
        val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            return Tasks.await(reader.process(image)).textBlocks.flatMap { block ->
                block.lines.map { line ->
                    val bounds = line.boundingBox?.let { TextBounds(it.left, it.top, it.right, it.bottom) }
                    val elements = line.elements
                    val confidence = when {
                        elements.isEmpty() -> line.confidence
                        elements.size <= 2 -> elements.minOf { it.confidence }
                        else -> minOf(line.confidence, elements.map { it.confidence }.average().toFloat())
                    }
                    OcrLine(line.text, confidence.toDouble().coerceIn(0.0, 1.0), bounds)
                }
            }
        } finally {
            reader.close()
        }
    }
}
