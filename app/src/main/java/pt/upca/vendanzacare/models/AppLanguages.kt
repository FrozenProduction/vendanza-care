package pt.upca.vendanzacare.models

object AppLanguages {
    const val PT = "pt"
    const val EN = "en"

    fun normalize(code: String?): String = if (code == EN) EN else PT

    fun isSupported(code: String?): Boolean = code == PT || code == EN
}
