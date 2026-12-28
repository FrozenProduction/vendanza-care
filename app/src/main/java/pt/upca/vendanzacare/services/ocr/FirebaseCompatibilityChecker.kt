package pt.upca.vendanzacare.services.ocr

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
import pt.upca.vendanzacare.domain.CompatibilitySanitizer
import pt.upca.vendanzacare.models.CompatibilityMedicationInput
import pt.upca.vendanzacare.models.CompatibilityNote
import pt.upca.vendanzacare.repositories.CompatibilityChecker

/** Cloud compatibility and timing checker using sanitized medication fields only. */
class FirebaseCompatibilityChecker(
    private val app: FirebaseApp,
) : CompatibilityChecker {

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

    override suspend fun check(
        medications: List<CompatibilityMedicationInput>,
        language: String,
    ): List<CompatibilityNote>? {
        if (medications.size < 2) return emptyList()
        val prompt = CompatibilitySanitizer.buildSafeUserPrompt(medications, language)
        return try {
            val response = withTimeoutOrNull(CloudAiConfig.TIMEOUT_MS) {
                model.generateContent(content { text(prompt) })
            }
            if (response == null) {
                Log.w(TAG, "Compatibility AI timed out after ${CloudAiConfig.TIMEOUT_MS}ms (${CloudAiConfig.MODEL_NAME})")
                return null
            }
            val raw = response.text?.trim().orEmpty()
            if (raw.isEmpty()) {
                Log.w(TAG, "Compatibility AI returned empty text (${CloudAiConfig.MODEL_NAME})")
                null
            } else {
                CompatibilitySanitizer.parseResponseJson(raw).also { parsed ->
                    if (parsed == null) Log.w(TAG, "Compatibility AI returned invalid JSON (${CloudAiConfig.MODEL_NAME})")
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Log.w(TAG, "Compatibility AI failed (${CloudAiConfig.MODEL_NAME}): ${error::class.java.simpleName}: ${error.message}", error)
            null
        }
    }

    companion object {
        private const val TAG = "FirebaseCompatChecker"

        private val RESPONSE_SCHEMA = Schema.obj(
            properties = mapOf(
                "notes" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "severity" to Schema.string("Either 'attention' for well-known class overlaps or timing conflicts, or 'info' for helpful timing reminders."),
                            "title" to Schema.string("Short, plain-language heading."),
                            "detail" to Schema.string("Brief, reassuring guidance in plain language without diagnosing or telling the patient to stop any medicine."),
                            "medications" to Schema.array(
                                Schema.string("Names of the involved medications from the provided list."),
                            ),
                        ),
                    ),
                ),
            ),
        )

        private const val SAFETY_PROMPT = """
You are a patient-safety medication literacy assistant reviewing a list of active medicines.
STRICT CLINICAL SAFETY RULES:
1. NEVER diagnose a condition, prescribe, or tell the patient to stop or change any medication.
2. Flag ONLY well-established, clinically recognised issues:
   - Duplicate active ingredients or well-known therapeutic class overlaps (e.g., two NSAIDs such as Ibuprofeno + Ácido Acetilsalicílico / Naproxeno).
   - Well-established high-alert drug-class interactions (e.g., oral anticoagulants such as apixabano, varfarina, rivaroxabano, or dabigatrano combined with SSRIs such as sertralina, fluoxetina, or escitalopram, or combined with NSAIDs or antiplatelets, which can increase bleeding risk; potassium-sparing diuretics with ACE inhibitors/ARBs or potassium supplements).
   - Well-known administration timing cautions based on the listed schedule (e.g., Levotiroxina taken at the same time as calcium, iron, or antacids instead of fasting/separated; bisphosphonates with meals; loop or thiazide diuretics taken late in the evening/bedtime; spacing conflicts).
3. If there are no clear well-known overlaps, high-alert interactions, or timing cautions, return {"notes": []}. Never invent minor or speculative interactions.
4. Write every title and detail in the requested language:
   - For European Portuguese (PT-PT): warm, respectful, plain 3rd-person formal Portuguese (zero Brazilian Portuguese).
   - For English: clear, accessible plain English.
5. End each note with a brief, calm declarative reminder to confirm with a doctor or pharmacist before making any changes (never end with a question to the user, because this screen is an informational notice with only a Close button).
6. Return strictly valid JSON matching the schema with no markdown or extra text.
"""
    }
}
