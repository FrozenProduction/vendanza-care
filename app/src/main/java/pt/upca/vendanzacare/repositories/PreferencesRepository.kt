package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.GUEST_UID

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

    fun checkedGuideItems(userId: String, guideId: String): Set<Int> = emptySet()
    fun saveCheckedGuideItems(userId: String, guideId: String, indices: Set<Int>) = Unit
    fun clearGuideChecklists(userId: String): Boolean = true

    fun cloudAiEnabled(userId: String): Boolean = userId != GUEST_UID
    fun saveCloudAiEnabled(userId: String, enabled: Boolean) = Unit

    fun hasSyncedWithCloud(userId: String): Boolean = false
    fun markSyncedWithCloud(userId: String) = Unit

    fun hasGuestSettingsImported(userId: String): Boolean = false
    fun markGuestSettingsImported(userId: String) = Unit
    fun clearGuestSettingsImported(userId: String) = Unit
    fun clearAll(userId: String): Boolean = false

    fun hasCustomPreferences(userId: String): Boolean =
        textScale(userId) != NORMAL_TEXT_SCALE ||
            language(userId) != AppLanguages.PT ||
            selectedQuestions(userId).isNotEmpty() ||
            cloudAiEnabled(userId) != (userId != GUEST_UID)
}
