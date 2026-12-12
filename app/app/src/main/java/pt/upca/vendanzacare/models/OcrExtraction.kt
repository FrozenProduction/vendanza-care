package pt.upca.vendanzacare.models

data class TextBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

data class OcrLine(val text: String, val confidence: Double, val bounds: TextBounds? = null)

data class ExtractedField(val text: String = "", val confidence: Double = 0.0)

data class OcrExtraction(
    val brand: ExtractedField = ExtractedField(),
    val ingredient: ExtractedField = ExtractedField(),
    val strength: ExtractedField = ExtractedField(),
    val form: ExtractedField = ExtractedField(),
)
