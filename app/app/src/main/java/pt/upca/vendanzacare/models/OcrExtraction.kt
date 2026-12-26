package pt.upca.vendanzacare.models

data class TextBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

data class OcrLine(val text: String, val confidence: Double, val bounds: TextBounds? = null)

data class ExtractedField(val text: String = "", val confidence: Double = 0.0)

enum class ReadingSource {
    CLOUD_AI,
    ON_DEVICE_OCR,
}

data class OcrExtraction(
    val brand: ExtractedField = ExtractedField(),
    val ingredient: ExtractedField = ExtractedField(),
    val strength: ExtractedField = ExtractedField(),
    val form: ExtractedField = ExtractedField(),
    val dose: ExtractedField = ExtractedField(),
    val suggestedTimes: List<Int> = emptyList(),
    val note: ExtractedField = ExtractedField(),
    val durationDays: Int? = null,
) {
    val hasIdentity: Boolean
        get() = brand.text.isNotBlank() || ingredient.text.isNotBlank()

    val hasAnyField: Boolean
        get() = hasIdentity || strength.text.isNotBlank() || form.text.isNotBlank() ||
            dose.text.isNotBlank() || suggestedTimes.isNotEmpty() || note.text.isNotBlank() ||
            durationDays != null
}
