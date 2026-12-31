package pt.upca.vendanzacare.services.local

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.EmergencyCardData
import pt.upca.vendanzacare.domain.EmergencyCardFormatter
import pt.upca.vendanzacare.domain.EmergencyCardLabels
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.repositories.EmergencyPdfExporter
import pt.upca.vendanzacare.repositories.QrCodeEncoder

internal fun emergencyPdfFile(exports: File, userId: String): File {
    require(userId.isNotBlank())
    val digest = MessageDigest.getInstance("SHA-256").digest(userId.toByteArray(Charsets.UTF_8))
    val folder = digest.toHexString(0, 8)
    return File(File(exports, folder), "vendanzacare-medicacao.pdf")
}

internal fun clearEmergencyPdfs(exports: File, userId: String, revokeRead: (File) -> Unit): Boolean {
    if (userId.isBlank()) return false
    val outFile = emergencyPdfFile(exports, userId)
    val legacy = File(exports, outFile.name)
    // The cache may have been evicted while a reader still holds a grant.
    runCatching { revokeRead(outFile) }
    if (legacy.exists()) runCatching { revokeRead(legacy) }

    // Remove interrupted writes too, without traversing any other user's directory.
    val userCleared = checkNotNull(outFile.parentFile).deleteRecursively()
    val legacyCleared = !legacy.exists() || legacy.delete()
    return userCleared && legacyCleared
}

class EmergencyCardPdfGenerator(
    private val context: Context,
    private val qrCodeEncoder: QrCodeEncoder,
) : EmergencyPdfExporter {

    private val exportMutex = Mutex()
    private val exports get() = File(context.cacheDir, "exports")

    override suspend fun exportPdf(
        userId: String,
        data: EmergencyCardData,
        labels: EmergencyCardLabels,
        qrPayload: String,
    ): String? = withContext(Dispatchers.IO) {
        exportMutex.withLock {
            try {
                val outFile = emergencyPdfFile(exports, userId)
                val qr = qrCodeEncoder.encode(qrPayload, 1024) ?: return@withLock null
                writePdf(outFile, data, labels, qr)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }

    override suspend fun clearForUser(userId: String): Boolean = withContext(Dispatchers.IO) {
        exportMutex.withLock {
            clearEmergencyPdfs(exports, userId) { revokeRead(it) }
        }
    }

    private fun revokeRead(file: File): Uri {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fotos", file)
        context.revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return uri
    }

    private fun writePdf(outFile: File, data: EmergencyCardData, labels: EmergencyCardLabels, qr: Bitmap): String {
        val directory = checkNotNull(outFile.parentFile)
        directory.mkdirs()
        val staging = File.createTempFile("card-", ".tmp", directory)
        try {
            val document = PdfDocument()
            try {
                CardSheet(document, labels).draw(data, qr)
                staging.outputStream().use { document.writeTo(it) }
            } finally {
                document.close()
            }
            val uri = revokeRead(outFile)
            check(staging.renameTo(outFile))
            return uri.toString()
        } finally {
            staging.delete()
        }
    }
}

/** Line tops include the paragraph's final bottom edge. A break at zero moves the entire entry. */
internal fun pdfPageBreaks(lineTops: List<Int>, remaining: Int, capacity: Int): List<Int> = buildList {
    val height = lineTops.last()
    if (height <= remaining) return@buildList
    if (height <= capacity) {
        add(0)
        return@buildList
    }
    var limit = remaining
    for (line in 0 until lineTops.lastIndex) {
        if (lineTops[line + 1] > limit) {
            add(line)
            limit = lineTops[line] + capacity
        }
    }
}

private const val WIDTH = 595
private const val HEIGHT = 842
private const val MARGIN = 36
private const val TEXT_WIDTH = WIDTH - 2 * MARGIN
private const val TOP = 86
private const val QR_SIZE = 144

private class CardSheet(private val document: PdfDocument, private val labels: EmergencyCardLabels) {
    private val blue = Color.rgb(6, 53, 92)
    private val body = paint(12f, Color.rgb(11, 26, 43))
    private val heading = paint(15f, blue, bold = true)
    private val footer = layout(labels.pdfDisclaimer, paint(10.5f, blue))
    private val bottom = HEIGHT - MARGIN - footer.height - 24
    private var page: PdfDocument.Page? = null
    private val canvas get() = checkNotNull(page).canvas
    private var pageNumber = 0
    private var y = TOP

    fun draw(data: EmergencyCardData, qr: Bitmap) {
        try {
            nextPage()
            val right = WIDTH - MARGIN
            canvas.drawBitmap(qr, null, Rect(right - QR_SIZE, TOP, right, TOP + QR_SIZE), Paint(0))
            for (detail in EmergencyCardFormatter.formatPdfDetails(data, labels)) {
                paragraph(layout(detail, body, TEXT_WIDTH - QR_SIZE - 20))
            }
            if (pageNumber == 1) y = maxOf(y, TOP + QR_SIZE)
            section(labels.activeShareHeading, data.activeMedications, finished = false)
            if (data.recentlyFinishedMedications.isNotEmpty()) {
                section(labels.recentShareHeading, data.recentlyFinishedMedications, finished = true)
            }
        } finally {
            finishPage()
        }
    }

    private fun section(title: String, medicines: List<Medication>, finished: Boolean) {
        y += 14
        val titleLayout = layout(title, heading)
        if (y + titleLayout.height + 48 > bottom) nextPage()
        paragraph(titleLayout)
        if (medicines.isEmpty()) paragraph(layout(labels.noneShare, body))
        for (medicine in medicines) {
            val line = EmergencyCardFormatter.formatDetailedMedicationLine(medicine, labels, finished)
            val text = SpannableString("• $line")
            val name = medicine.name.trim()
            if (name.isNotEmpty()) text.setSpan(StyleSpan(Typeface.BOLD), 2, 2 + name.length, 0)
            paragraph(layout(text, body), continuationHeading = titleLayout)
        }
    }

    private fun nextPage() {
        finishPage()
        page = document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, ++pageNumber).create())
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), 64f, Paint().apply { color = blue })
        canvas.drawText(labels.shareHeader, MARGIN.toFloat(), 40f, paint(19f, Color.WHITE, bold = true))
        val number = paint(12f, Color.WHITE).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(pageNumber.toString(), (WIDTH - MARGIN).toFloat(), 39f, number)
        canvas.drawLine(MARGIN.toFloat(), bottom + 12f, (WIDTH - MARGIN).toFloat(), bottom + 12f, heading)
        canvas.save()
        canvas.translate(MARGIN.toFloat(), bottom + 24f)
        footer.draw(canvas)
        canvas.restore()
        y = TOP
    }

    private fun finishPage() {
        page?.let { document.finishPage(it) }
        page = null
    }

    private fun paragraph(text: StaticLayout, continuationHeading: StaticLayout? = null) {
        val tops = (0..text.lineCount).map(text::getLineTop)
        val reserved = continuationHeading?.let { it.height + 8 } ?: 0
        val breaks = pdfPageBreaks(tops, bottom - y, bottom - TOP - reserved)
        var from = 0
        for (end in breaks + text.lineCount) {
            if (end > from) {
                val height = tops[end] - tops[from]
                canvas.save()
                canvas.translate(MARGIN.toFloat(), y.toFloat())
                canvas.clipRect(0, 0, text.width, height)
                canvas.translate(0f, -tops[from].toFloat())
                text.draw(canvas)
                canvas.restore()
                y += height
            }
            if (end < text.lineCount) {
                nextPage()
                if (continuationHeading != null) paragraph(continuationHeading)
            }
            from = end
        }
        y += 8
    }

    private fun layout(text: CharSequence, paint: TextPaint, width: Int = TEXT_WIDTH): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setLineSpacing(2f, 1f)
            .build()

    private fun paint(size: Float, ink: Int, bold: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            color = ink
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
}
