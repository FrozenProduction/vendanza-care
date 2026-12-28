package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.models.AppLanguages

interface PreferencesRepository {
    fun textScale(userId: String): Float
    fun saveTextScale(userId: String, value: Float)

    fun language(userId: String): String
    fun saveLanguage(userId: String, value: String)

    fun name(userId: String): String
    fun saveName(userId: String, value: String)

    fun dateOfBirth(userId: String): String
    fun saveBirthDate(userId: String, value: String)

    fun selectedQuestions(userId: String): Set<String>
    fun saveSelectedQuestions(userId: String, ids: Set<String>)

    fun cloudAiEnabled(userId: String): Boolean = true
    fun saveCloudAiEnabled(userId: String, enabled: Boolean) = Unit

    fun hasGuestSettingsImported(userId: String): Boolean = false
    fun markGuestSettingsImported(userId: String) = Unit
    fun clearGuestSettingsImported(userId: String) = Unit
    fun clearAll(userId: String) = Unit

    fun hasCustomPreferences(userId: String): Boolean =
        textScale(userId) != NORMAL_TEXT_SCALE ||
            language(userId) != AppLanguages.PT ||
            selectedQuestions(userId).isNotEmpty() ||
            !cloudAiEnabled(userId)
}
