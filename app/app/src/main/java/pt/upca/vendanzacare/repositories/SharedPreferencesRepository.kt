package pt.upca.vendanzacare.repositories

import android.content.Context
import pt.upca.vendanzacare.services.local.LocalStoragePaths
import pt.upca.vendanzacare.ui.theme.MAX_TEXT_SCALE

class SharedPreferencesRepository(private val context: Context) : PreferencesRepository {

    private fun prefs(userId: String) =
        LocalStoragePaths.preferences(context, FILE_NAME, userId)

    override fun textScale(userId: String): Float =
        prefs(userId).getFloat(SCALE_KEY, 1f).coerceIn(1f, MAX_TEXT_SCALE)

    override fun saveTextScale(userId: String, value: Float) {
        prefs(userId).edit().putFloat(SCALE_KEY, value.coerceIn(1f, MAX_TEXT_SCALE)).apply()
    }

    override fun language(userId: String): String = prefs(userId).getString(LANGUAGE_KEY, "pt") ?: "pt"

    override fun saveLanguage(userId: String, value: String) {
        prefs(userId).edit().putString(LANGUAGE_KEY, value).apply()
    }

    override fun name(userId: String): String = prefs(userId).getString(NAME_KEY, "").orEmpty()

    override fun saveName(userId: String, value: String) {
        prefs(userId).edit().putString(NAME_KEY, value.trim()).apply()
    }

    override fun dateOfBirth(userId: String): String = prefs(userId).getString(BIRTH_DATE_KEY, "").orEmpty()

    override fun saveBirthDate(userId: String, value: String) {
        prefs(userId).edit().putString(BIRTH_DATE_KEY, value).apply()
    }

    override fun selectedQuestions(userId: String): Set<String> =
        prefs(userId).getStringSet(QUESTIONS_KEY, emptySet()) ?: emptySet()

    override fun saveSelectedQuestions(userId: String, ids: Set<String>) {
        // a fresh HashSet: SharedPreferences keeps the reference and mutating it afterwards is undefined
        prefs(userId).edit().putStringSet(QUESTIONS_KEY, HashSet(ids)).apply()
    }

    private companion object {
        const val FILE_NAME = "vendanzacare_prefs"
        const val MAX_TEXT_SCALE = 2f
        const val SCALE_KEY = "escala_texto"
        const val LANGUAGE_KEY = "idioma"
        const val NAME_KEY = "nome"
        const val BIRTH_DATE_KEY = "nascimento"
        const val QUESTIONS_KEY = "perguntas"
    }
}
