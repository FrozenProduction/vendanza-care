package pt.upca.vendanzacare.services.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.ExtractedField
import pt.upca.vendanzacare.models.OcrExtraction
import pt.upca.vendanzacare.repositories.CloudMedicationReader

/** Cloud medication box and guide reader powered by Firebase AI Logic. */
class FirebaseGeminiBoxReader(
    private val context: Context,
    private val app: FirebaseApp,
) : CloudMedicationReader {

    private val model by lazy {
        Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = CloudAiConfig.MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0f
                responseMimeType = "application/json"
                responseSchema = RESPONSE_SCHEMA
            },
            systemInstruction = content { text(SAFETY_PROMPT) },
        )
    }

    override suspend fun read(photoUri: String): OcrExtraction? {
        val uri = runCatching { Uri.parse(photoUri) }.getOrNull() ?: return null
        val bitmap = decodeBitmap(uri) ?: return null
        return try {
            val response = withTimeoutOrNull(CloudAiConfig.TIMEOUT_MS) {
                model.generateContent(
                    content {
                        image(bitmap)
                        text(USER_PROMPT)
                    },
                )
            }
            if (response == null) {
                Log.w(TAG, "Cloud AI timed out after ${CloudAiConfig.TIMEOUT_MS}ms (${CloudAiConfig.MODEL_NAME})")
                return null
            }
            val raw = response.text?.trim().orEmpty()
            if (raw.isEmpty()) {
                Log.w(TAG, "Cloud AI returned empty text (${CloudAiConfig.MODEL_NAME})")
                null
            } else {
                parseResponse(raw).also { parsed ->
                    if (parsed == null) Log.w(TAG, "Cloud AI JSON parsed to empty extraction")
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Log.w(TAG, "Cloud AI failed (${CloudAiConfig.MODEL_NAME}): ${error::class.java.simpleName}: ${error.message}", error)
            null
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeBitmap(uri: Uri): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE_PX) sample *= 2
        resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }.getOrNull()

    companion object {
        private const val TAG = "FirebaseGeminiBoxReader"
        private const val MAX_SIDE_PX = 1280
        private const val MAX_SUGGESTED_TIMES = 6
        private const val MAX_DURATION_DAYS = 365
        private const val CLOUD_CONFIDENCE = 0.95

        private val RESPONSE_SCHEMA = Schema.obj(
            properties = mapOf(
                "brand" to Schema.string("Commercial brand name explicitly printed (never a generic manufacturer logo alone), or empty string."),
                "ingredient" to Schema.string("Active ingredient / INN (DCI) ONLY if those exact ingredient words are visibly printed and readable in the photo. If covered by a pharmacy sticker, thumb, shadow, or crop, MUST return empty string; never infer or recall from brand name."),
                "strength" to Schema.string("Printed strength with unit (e.g. '500 mg', '25 mcg'), or empty string."),
                "form" to Schema.string("Printed pharmaceutical form in Portuguese (e.g. 'comprimidos', 'cápsulas', 'xarope'), or empty string."),
                "dose" to Schema.string("Dose to take ONLY if explicitly written on a pharmacy sticker or treatment guide, otherwise empty string."),
                "suggestedTimes" to Schema.array(
                    Schema.integer("Minute of day 0..1439 (e.g. 480 for 08:00, 1200 for 20:00) ONLY if schedule is explicitly written; empty array otherwise."),
                ),
                "note" to Schema.string("Short administration instruction ONLY if explicitly written (e.g. 'em jejum', 'ao deitar'), otherwise empty string."),
                "durationDays" to Schema.integer("Treatment duration in days (1..365) ONLY if explicitly printed on a pharmacy sticker or treatment guide (e.g. 'durante 7 dias' -> 7), otherwise 0."),
            ),
        )

        private const val SAFETY_PROMPT = """
You are a clinical-safety OCR extractor for Portuguese medication boxes, blisters, pharmacy stickers, and treatment guides (guias de tratamento).
STRICT RULES:
1. Extract ONLY text that is explicitly printed or handwritten in the image.
2. NEVER guess, infer, recall from memory, or invent a dose, active ingredient, strength, duration, or schedule from medical knowledge or from a commercial brand name. If a pharmacy sticker, thumb, shadow, glare, or crop hides the printed active ingredient, you MUST return "" for "ingredient".
3. If a field is not explicitly printed, is illegible, or is uncertain, return "" (or [] for suggestedTimes, 0 for durationDays).
4. If the image clearly shows two or more different medicines and it is ambiguous which one is targeted, return all fields empty ("", [], 0).
5. PORTUGUESE GENERICS (MG): If the packaging is a Portuguese generic (marked "MG") or the prominent brand/logo is only a generic manufacturer name (Zentiva, Generis, Ciclum, Mylan, Ratiopharm, Teva, Bluepharma, Sandoz, KRKA, Alter, Farmoz, Labesfal, Tolife, Basi, Aurovitas, Viatris, Stada, Cinfa), NEVER return the manufacturer name alone as "brand". Either return "" for "brand" (so the active ingredient becomes the display name) or return "<Active Ingredient> <Lab>" (e.g. "Paracetamol Zentiva").
6. ACTIVE INGREDIENT & UNITS: Copy "ingredient" ONLY if those exact active ingredient (DCI/INN) words are visibly printed and readable in the photo. If a pharmacy sticker, thumb, shadow, or crop hides the active ingredient, you MUST return "" and NEVER infer or recall an ingredient from the commercial brand name. When visibly printed on the box, return the clean base Portuguese INN/DCI without redundant salt prefixes/suffixes when clear (e.g. "metformina" instead of "cloridrato de metformina", "levotiroxina" instead of "levotiroxina sódica", "diclofenac" instead of "diclofenac sódico"). For combinations, join with " + " (e.g. "amoxicilina + ácido clavulânico", strength "875 mg + 125 mg"). Normalize "microgramas" / "µg" to "mcg" in "strength" (e.g. "50 mcg").
7. Only populate dose, suggestedTimes, and durationDays if a pharmacy label, sticker, or treatment guide explicitly states how much, when, or for how many days to take it (e.g. "durante 7 dias" -> 7, "10 dias" -> 10). Never invent a duration; return 0 if not explicitly printed. Never populate suggestedTimes for PRN / SOS / "se necessário" instructions.
8. When explicit times or meal/period schedules are written, convert them to minutes of day (0..1439): manhã/pequeno-almoço/jejum -> 480, almoço -> 780, jantar -> 1200, deitar/noite -> 1320, 12/12h -> [480, 1200], 8/8h -> [0, 480, 960].
9. Return strictly valid JSON matching the schema with no markdown or extra commentary.
"""

        private const val USER_PROMPT =
            "Extract only the explicitly printed medication fields from this image as JSON."

        internal fun parseResponse(rawJson: String): OcrExtraction? = runCatching {
            val json = JSONObject(rawJson)
            val brand = MedicationRules.formatBrandCasing(sanitizeGenericBrand(cleanField(json.optString("brand", ""))))
            val ingredient = cleanField(json.optString("ingredient", ""))
            val strength = cleanField(json.optString("strength", ""))
            val form = cleanField(json.optString("form", ""))
            val dose = cleanField(json.optString("dose", ""))
            val note = cleanField(json.optString("note", ""))
            val durationDays = normalizeDurationDays(json.optInt("durationDays", 0))

            val timesArray = json.optJSONArray("suggestedTimes")
            val times = buildList {
                if (timesArray != null) {
                    for (i in 0 until timesArray.length()) {
                        val minute = timesArray.optInt(i, -1)
                        if (minute in 0 until MedicationRules.MINUTES_PER_DAY) add(minute)
                    }
                }
            }.distinct().sorted().take(MAX_SUGGESTED_TIMES)

            val extraction = OcrExtraction(
                brand = field(brand),
                ingredient = field(ingredient),
                strength = field(strength),
                form = field(form),
                dose = field(dose),
                suggestedTimes = times,
                note = field(note),
                durationDays = durationDays,
            )
            extraction.takeIf { it.hasAnyField }
        }.getOrNull()

        /** Delegates to pure-domain Portuguese generic manufacturer sanitizer. */
        internal fun sanitizeGenericBrand(brand: String): String =
            MedicationRules.sanitizeGenericBrand(brand)

        internal fun normalizeDurationDays(raw: Int): Int? = raw.takeIf { it in 1..MAX_DURATION_DAYS }

        private fun cleanField(raw: String): String {
            val trimmed = raw.trim()
            return if (trimmed.equals("null", ignoreCase = true) ||
                trimmed.equals("n/a", ignoreCase = true) ||
                trimmed.equals("none", ignoreCase = true)
            ) {
                ""
            } else {
                trimmed
            }
        }

        private fun field(text: String) = if (text.isBlank()) ExtractedField() else ExtractedField(text, CLOUD_CONFIDENCE)
    }
}
