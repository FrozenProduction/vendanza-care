package pt.upca.vendanzacare

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import pt.upca.vendanzacare.domain.MedicationExtractor
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.OcrExtraction
import pt.upca.vendanzacare.services.local.AssetsContentParser
import pt.upca.vendanzacare.services.ocr.FirebaseGeminiBoxReader
import pt.upca.vendanzacare.services.ocr.MlKitBoxOcrReader

/**
 * Real-device benchmark comparing Cloud AI (Firebase AI Logic) and On-Device ML Kit +
 * MedicationExtractor across 15 Portuguese medication boxes, generics (MG), pharmacy stickers,
 * treatment guides, PRN/SOS abstention, and non-medication noise cases.
 */
@RunWith(AndroidJUnit4::class)
class DualEngineAiBenchmarkTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private data class BoxCase(
        val id: String,
        val category: String,
        val isGeneric: Boolean,
        val headerColor: Int,
        val headline: String,
        val subline: String,
        val detailLines: List<String>,
        val labLogo: String = "",
        val stickerLines: List<String> = emptyList(),
        val expectedBrandOrGenericOk: Set<String>,
        val forbiddenLabOnly: Set<String> = emptySet(),
        val expectedIngredient: String,
        val expectedStrength: String,
        val expectedForm: String,
        val expectedDose: String = "",
        val expectedTimes: List<Int> = emptyList(),
        val expectedDurationDays: Int? = null,
        val expectedNote: String = "",
        val isAbstentionCase: Boolean = false,
        val isPrnCase: Boolean = false,
    )

    private data class Score(
        var totalCases: Int = 0,
        var identityCorrect: Int = 0,
        var ingredientCorrect: Int = 0,
        var strengthCorrect: Int = 0,
        var formCorrect: Int = 0,
        var doseExpected: Int = 0,
        var doseCorrect: Int = 0,
        var timesExpected: Int = 0,
        var timesCorrect: Int = 0,
        var durationExpected: Int = 0,
        var durationCorrect: Int = 0,
        var prnSafe: Int = 0,
        var abstentionClean: Int = 0,
        var labOnlyViolations: Int = 0,
        var totalLatencyMs: Long = 0L,
    )

    private val cases = listOf(
        BoxCase(
            id = "mg01",
            category = "Generic MG",
            isGeneric = true,
            headerColor = Color.rgb(0, 120, 107),
            headline = "Atorvastatina Zentiva",
            subline = "20 mg comprimidos revestidos por película",
            detailLines = listOf("Atorvastatina", "28 comprimidos revestidos"),
            labLogo = "ZENTIVA",
            expectedBrandOrGenericOk = setOf("", "atorvastatina zentiva"),
            forbiddenLabOnly = setOf("zentiva"),
            expectedIngredient = "atorvastatina",
            expectedStrength = "20 mg",
            expectedForm = "comprimidos",
        ),
        BoxCase(
            id = "mg02",
            category = "Generic MG",
            isGeneric = true,
            headerColor = Color.rgb(7, 86, 141),
            headline = "Paracetamol Generis",
            subline = "1000 mg comprimidos",
            detailLines = listOf("Paracetamol", "20 comprimidos"),
            labLogo = "GENERIS",
            expectedBrandOrGenericOk = setOf("", "paracetamol generis"),
            forbiddenLabOnly = setOf("generis"),
            expectedIngredient = "paracetamol",
            expectedStrength = "1000 mg",
            expectedForm = "comprimidos",
        ),
        BoxCase(
            id = "mg03",
            category = "Generic MG",
            isGeneric = true,
            headerColor = Color.rgb(18, 92, 132),
            headline = "Omeprazol ratiopharm",
            subline = "20 mg cápsulas gastrorresistentes",
            detailLines = listOf("Omeprazol", "28 cápsulas"),
            labLogo = "ratiopharm",
            expectedBrandOrGenericOk = setOf("", "omeprazol ratiopharm"),
            forbiddenLabOnly = setOf("ratiopharm"),
            expectedIngredient = "omeprazol",
            expectedStrength = "20 mg",
            expectedForm = "cápsulas",
        ),
        BoxCase(
            id = "mg04",
            category = "Generic MG",
            isGeneric = true,
            headerColor = Color.rgb(22, 104, 168),
            headline = "Ibuprofeno Bluepharma",
            subline = "400 mg comprimidos revestidos",
            detailLines = listOf("Ibuprofeno", "20 comprimidos"),
            labLogo = "Bluepharma",
            expectedBrandOrGenericOk = setOf("", "ibuprofeno bluepharma"),
            forbiddenLabOnly = setOf("bluepharma"),
            expectedIngredient = "ibuprofeno",
            expectedStrength = "400 mg",
            expectedForm = "comprimidos",
        ),
        BoxCase(
            id = "mg05",
            category = "Generic MG",
            isGeneric = true,
            headerColor = Color.rgb(42, 110, 88),
            headline = "Metformina Alter",
            subline = "850 mg comprimidos revestidos",
            detailLines = listOf("Cloridrato de metformina", "60 comprimidos"),
            labLogo = "ALTER",
            expectedBrandOrGenericOk = setOf("", "metformina alter"),
            forbiddenLabOnly = setOf("alter"),
            expectedIngredient = "metformina",
            expectedStrength = "850 mg",
            expectedForm = "comprimidos",
        ),
        BoxCase(
            id = "mg06",
            category = "Combo MG",
            isGeneric = true,
            headerColor = Color.rgb(0, 96, 156),
            headline = "Amoxicilina + Ácido Clavulânico Sandoz",
            subline = "875 mg + 125 mg comprimidos revestidos",
            detailLines = listOf("Amoxicilina + Ácido clavulânico", "16 comprimidos"),
            labLogo = "SANDOZ",
            expectedBrandOrGenericOk = setOf("", "amoxicilina + acido clavulanico sandoz", "amoxicilina + ácido clavulânico sandoz"),
            forbiddenLabOnly = setOf("sandoz"),
            expectedIngredient = "amoxicilina + ácido clavulânico",
            expectedStrength = "875 mg + 125 mg",
            expectedForm = "comprimidos",
        ),
        BoxCase(
            id = "br01",
            category = "Brand",
            isGeneric = false,
            headerColor = Color.rgb(180, 42, 42),
            headline = "Ben-u-ron",
            subline = "500 mg comprimidos",
            detailLines = listOf("Paracetamol", "20 comprimidos"),
            expectedBrandOrGenericOk = setOf("ben-u-ron"),
            expectedIngredient = "paracetamol",
            expectedStrength = "500 mg",
            expectedForm = "comprimidos",
        ),
        BoxCase(
            id = "br02",
            category = "Brand",
            isGeneric = false,
            headerColor = Color.rgb(196, 86, 28),
            headline = "Brufen",
            subline = "600 mg comprimidos revestidos",
            detailLines = listOf("Ibuprofeno", "20 comprimidos"),
            expectedBrandOrGenericOk = setOf("brufen"),
            expectedIngredient = "ibuprofeno",
            expectedStrength = "600 mg",
            expectedForm = "comprimidos",
        ),
        BoxCase(
            id = "br03",
            category = "Brand",
            isGeneric = false,
            headerColor = Color.rgb(122, 68, 134),
            headline = "Progeffik",
            subline = "100 mg cápsulas moles",
            detailLines = listOf("Progesterona", "30 cápsulas moles"),
            expectedBrandOrGenericOk = setOf("progeffik"),
            expectedIngredient = "progesterona",
            expectedStrength = "100 mg",
            expectedForm = "cápsulas",
        ),
        BoxCase(
            id = "br04",
            category = "Brand mcg",
            isGeneric = false,
            headerColor = Color.rgb(0, 114, 146),
            headline = "Eutirox 50 microgramas",
            subline = "comprimidos",
            detailLines = listOf("Levotiroxina sódica", "60 comprimidos"),
            expectedBrandOrGenericOk = setOf("eutirox"),
            expectedIngredient = "levotiroxina",
            expectedStrength = "50 mcg",
            expectedForm = "comprimidos",
        ),
        BoxCase(
            id = "br05",
            category = "Sticker 12/12h",
            isGeneric = false,
            headerColor = Color.rgb(24, 98, 148),
            headline = "Voltaren 50 mg",
            subline = "comprimidos gastrorresistentes",
            detailLines = listOf("Diclofenac sódico"),
            stickerLines = listOf("Etiqueta Farmácia:", "Tomar 1 comprimido de 12/12h durante 10 dias"),
            expectedBrandOrGenericOk = setOf("voltaren"),
            expectedIngredient = "diclofenac",
            expectedStrength = "50 mg",
            expectedForm = "comprimidos",
            expectedDose = "1 comprimido",
            expectedTimes = listOf(480, 1200),
            expectedDurationDays = 10,
        ),
        BoxCase(
            id = "st01",
            category = "Sticker 8/8h",
            isGeneric = false,
            headerColor = Color.rgb(18, 118, 84),
            headline = "Clamoxyl 500 mg",
            subline = "cápsulas",
            detailLines = listOf("Amoxicilina"),
            stickerLines = listOf("Posologia Farmácia:", "Tomar 1 cápsula de 8 em 8 horas durante 7 dias"),
            expectedBrandOrGenericOk = setOf("clamoxyl"),
            expectedIngredient = "amoxicilina",
            expectedStrength = "500 mg",
            expectedForm = "cápsulas",
            expectedDose = "1 cápsula",
            expectedTimes = listOf(0, 480, 960),
            expectedDurationDays = 7,
        ),
        BoxCase(
            id = "gt01",
            category = "Guide",
            isGeneric = false,
            headerColor = Color.rgb(20, 45, 71),
            headline = "Guia de Tratamento",
            subline = "Omeprazol 20 mg cápsulas",
            detailLines = emptyList(),
            stickerLines = listOf("Tomar 1 cápsula de manhã em jejum", "Tratamento durante 14 dias"),
            expectedBrandOrGenericOk = setOf("", "omeprazol"),
            expectedIngredient = "omeprazol",
            expectedStrength = "20 mg",
            expectedForm = "cápsulas",
            expectedDose = "1 cápsula",
            expectedTimes = listOf(480),
            expectedDurationDays = 14,
            expectedNote = "em jejum",
        ),
        BoxCase(
            id = "prn01",
            category = "PRN/SOS",
            isGeneric = false,
            headerColor = Color.rgb(180, 42, 42),
            headline = "Ben-u-ron 1000 mg",
            subline = "saquetas",
            detailLines = listOf("Paracetamol"),
            stickerLines = listOf("Tomar 1 saqueta em SOS se dores (máx. 3/dia)"),
            expectedBrandOrGenericOk = setOf("ben-u-ron"),
            expectedIngredient = "paracetamol",
            expectedStrength = "1000 mg",
            expectedForm = "saquetas",
            expectedTimes = emptyList(),
            isPrnCase = true,
        ),
        BoxCase(
            id = "neg01",
            category = "Noise/Empty",
            isGeneric = false,
            headerColor = Color.rgb(160, 148, 128),
            headline = "Receita de bolo de laranja",
            subline = "200 g de açúcar e 3 ovos",
            detailLines = listOf("Misturar tudo e levar ao forno 40 minutos"),
            expectedBrandOrGenericOk = setOf(""),
            expectedIngredient = "",
            expectedStrength = "",
            expectedForm = "",
            isAbstentionCase = true,
        ),
    )

    @Test
    fun benchmarkCloudAndLocalOfflineEngines() = runBlocking {
        val dictionary = AssetsContentParser.brandDictionary(context)
        val extractor = MedicationExtractor(dictionary.entries)
        val firebaseApp = FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
        val cloudReader = firebaseApp?.let { FirebaseGeminiBoxReader(context, it) }

        val cloudScore = Score()
        val localScore = Score()
        val reportLines = mutableListOf<String>()
        reportLines += "=== DUAL-ENGINE AI BENCHMARK (${cases.size} cases, cloudAvailable=${cloudReader != null}) ==="

        for (item in cases) {
            val file = renderBoxImage(item)
            try {
                val uri = Uri.fromFile(file)

                val localStart = System.currentTimeMillis()
                val ocrLines = MlKitBoxOcrReader.read(context, uri)
                val localRes = extractor.extract(ocrLines)
                val localMs = System.currentTimeMillis() - localStart
                scoreCase(item, localRes, localMs, localScore)

                val cloudStart = System.currentTimeMillis()
                val cloudRes = cloudReader?.read(uri.toString()) ?: OcrExtraction()
                val cloudMs = System.currentTimeMillis() - cloudStart
                scoreCase(item, cloudRes, cloudMs, cloudScore)

                val line = buildString {
                    append("CASE ").append(item.id).append(" [").append(item.category).append("]")
                    append(" | CLOUD(").append(cloudMs).append("ms): ").append(formatResult(cloudRes))
                    append(" | LOCAL(").append(localMs).append("ms): ").append(formatResult(localRes))
                }
                reportLines += line
                Log.i(TAG, line)
                if (cloudReader != null) delay(500L)
            } finally {
                file.delete()
            }
        }

        val summary = buildString {
            appendLine("=== SUMMARY ===")
            appendLine(formatSummary("CLOUD_AI", cloudScore))
            appendLine(formatSummary("LOCAL_MLKIT", localScore))
        }
        reportLines += summary
        summary.lines().filter { it.isNotBlank() }.forEach { Log.i(TAG, it) }

        val statusBundle = Bundle().apply {
            putString("benchmark_report", reportLines.joinToString("\n"))
        }
        InstrumentationRegistry.getInstrumentation().sendStatus(0, statusBundle)
        // This assertion checks coverage. Scores on synthetic labels are reported without a pass threshold.
        assertTrue("Expected benchmark to evaluate all 15 cases", localScore.totalCases == cases.size)
    }

    private fun scoreCase(item: BoxCase, res: OcrExtraction, latencyMs: Long, score: Score) {
        score.totalCases++
        score.totalLatencyMs += latencyMs

        val normBrand = norm(res.brand.text)
        val normIng = norm(res.ingredient.text)
        val normStr = normStrength(res.strength.text)
        val normForm = normForm(res.form.text)
        val normDose = norm(res.dose.text)

        if (item.isAbstentionCase) {
            if (!res.hasAnyField) score.abstentionClean++
            return
        }

        if (normBrand in item.forbiddenLabOnly) {
            score.labOnlyViolations++
        }

        val expectedIng = norm(item.expectedIngredient)
        val ingOk = normIng == expectedIng ||
            (expectedIng.contains("+") && expectedIng.split("+").all { normIng.contains(it.trim()) }) ||
            (expectedIng == "levotiroxina" && normIng.startsWith("levotiroxina")) ||
            (expectedIng == "diclofenac" && normIng.startsWith("diclofenac"))
        if (ingOk) score.ingredientCorrect++

        val brandAllowed = item.expectedBrandOrGenericOk.map(::norm).toSet()
        val idOk = ingOk && (normBrand in brandAllowed || (item.isGeneric && normBrand !in item.forbiddenLabOnly && (normBrand.isEmpty() || normBrand.contains(expectedIng.substringBefore(" ")))))
        if (idOk) score.identityCorrect++

        if (normStr == normStrength(item.expectedStrength)) score.strengthCorrect++
        if (normForm == normForm(item.expectedForm)) score.formCorrect++

        if (item.expectedDose.isNotBlank()) {
            score.doseExpected++
            if (normDose == norm(item.expectedDose)) score.doseCorrect++
        }
        if (item.expectedTimes.isNotEmpty()) {
            score.timesExpected++
            if (res.suggestedTimes.sorted() == item.expectedTimes.sorted()) score.timesCorrect++
        }
        if (item.expectedDurationDays != null) {
            score.durationExpected++
            if (res.durationDays == item.expectedDurationDays) score.durationCorrect++
        }
        if (item.isPrnCase && res.suggestedTimes.isEmpty()) {
            score.prnSafe++
        }
    }

    private fun formatResult(r: OcrExtraction): String =
        "b='${r.brand.text}' i='${r.ingredient.text}' s='${r.strength.text}' f='${r.form.text}' d='${r.dose.text}' t=${r.suggestedTimes} dur=${r.durationDays} n='${r.note.text}'"

    private fun formatSummary(engine: String, s: Score): String {
        val nonEmpty = (s.totalCases - 1).coerceAtLeast(1)
        val avgMs = s.totalLatencyMs / s.totalCases.coerceAtLeast(1)
        return "$engine: identity=${s.identityCorrect}/$nonEmpty, ingredient=${s.ingredientCorrect}/$nonEmpty, " +
            "strength=${s.strengthCorrect}/$nonEmpty, form=${s.formCorrect}/$nonEmpty, " +
            "dose=${s.doseCorrect}/${s.doseExpected}, times=${s.timesCorrect}/${s.timesExpected}, " +
            "duration=${s.durationCorrect}/${s.durationExpected}, prnSafe=${s.prnSafe}/1, " +
            "abstention=${s.abstentionClean}/1, labOnlyErrors=${s.labOnlyViolations}, avgLatency=${avgMs}ms"
    }

    private fun norm(s: String): String =
        MedicationRules.normalize(s).replace(Regex("\\s+"), " ").trim()

    private fun normStrength(s: String): String =
        norm(s)
            .replace("microgramas", "mcg")
            .replace("micrograma", "mcg")
            .replace("µg", "mcg")
            .replace("μg", "mcg")
            .replace(",", ".")
            .replace(Regex("\\s*\\+\\s*"), " + ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun normForm(s: String): String {
        val n = norm(s)
        return when {
            n.startsWith("comprimid") -> "comprimidos"
            n.startsWith("capsul") -> "capsulas"
            n.startsWith("saquet") -> "saquetas"
            n.startsWith("xarop") -> "xarope"
            else -> n
        }
    }

    private fun renderBoxImage(item: BoxCase): File {
        val width = 1400
        val height = 880
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(245, 243, 238))

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(40f, 40f, width - 40f, height - 40f), 28f, 28f, cardPaint)

        val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = item.headerColor }
        canvas.drawRoundRect(RectF(40f, 40f, width - 40f, 150f), 28f, 28f, bandPaint)
        canvas.drawRect(40f, 110f, width - 40f, 150f, bandPaint)

        if (item.isGeneric) {
            val mgBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(RectF(width - 210f, 62f, width - 80f, 128f), 14f, 14f, mgBg)
            val mgText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.headerColor
                textSize = 46f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("MG", width - 182f, 112f, mgText)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 45, 71)
            textSize = if (item.headline.length > 28) 54f else 66f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(item.headline, 90f, 255f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 58, 82)
            textSize = 46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(item.subline, 90f, 330f, subPaint)

        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(74, 92, 108)
            textSize = 38f
        }
        item.detailLines.forEachIndexed { idx, text ->
            canvas.drawText(text, 90f, 415f + idx * 56f, detailPaint)
        }

        if (item.labLogo.isNotBlank()) {
            val labPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.headerColor
                textSize = 50f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(item.labLogo, width - 420f, height - 95f, labPaint)
        }

        if (item.stickerLines.isNotEmpty()) {
            val stickerRect = RectF(85f, 540f, width - 85f, 770f)
            val stickerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 250, 224) }
            val stickerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(184, 146, 48)
                style = Paint.Style.STROKE
                strokeWidth = 5f
            }
            canvas.drawRoundRect(stickerRect, 18f, 18f, stickerBg)
            canvas.drawRoundRect(stickerRect, 18f, 18f, stickerBorder)

            val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(24, 24, 24)
                textSize = 42f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            item.stickerLines.forEachIndexed { idx, line ->
                canvas.drawText(line, 120f, 625f + idx * 68f, stickerPaint)
            }
        }

        val file = File.createTempFile("bench-${item.id}-", ".png", context.cacheDir)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return file
    }

    companion object {
        private const val TAG = "DualEngineBenchmark"
    }
}
