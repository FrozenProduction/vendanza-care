package pt.upca.vendanzacare.repositories

import android.content.Context
import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.domain.normalizeTextScale
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.services.local.LocalStoragePaths

class SharedPreferencesRepository(private val context: Context) : PreferencesRepository {

    private fun prefs(userId: String) =
        LocalStoragePaths.preferences(context, FILE_NAME, userId)

    override fun textScale(userId: String): Float =
        normalizeTextScale(prefs(userId).getFloat(SCALE_KEY, NORMAL_TEXT_SCALE))

    override fun saveTextScale(userId: String, value: Float) {
        prefs(userId).edit().putFloat(SCALE_KEY, normalizeTextScale(value)).apply()
    }

    override fun language(userId: String): String =
        AppLanguages.normalize(prefs(userId).getString(LANGUAGE_KEY, AppLanguages.PT))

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

    override fun checkedGuideItems(userId: String, guideId: String): Set<Int> =
        prefs(userId).getStringSet(CHECKLIST_PREFIX + guideId, emptySet()).orEmpty()
            .mapNotNullTo(mutableSetOf()) { it.toIntOrNull()?.takeIf { index -> index >= 0 } }

    override fun saveCheckedGuideItems(userId: String, guideId: String, indices: Set<Int>) {
        val key = CHECKLIST_PREFIX + guideId
        val editor = prefs(userId).edit()
        if (indices.isEmpty()) editor.remove(key)
        else editor.putStringSet(key, indices.mapTo(mutableSetOf()) { it.toString() })
        editor.apply()
    }

    override fun clearGuideChecklists(userId: String): Boolean {
        val preferences = prefs(userId)
        val editor = preferences.edit()
        preferences.all.keys.filter { it.startsWith(CHECKLIST_PREFIX) }.forEach { editor.remove(it) }
        return editor.commit()
    }

    override fun cloudAiEnabled(userId: String): Boolean =
        prefs(userId).getBoolean(CLOUD_AI_KEY, super.cloudAiEnabled(userId))

    override fun saveCloudAiEnabled(userId: String, enabled: Boolean) {
        prefs(userId).edit().putBoolean(CLOUD_AI_KEY, enabled).apply()
    }

    override fun hasGuestSettingsImported(userId: String): Boolean =
        prefs(userId).getBoolean(GUEST_IMPORTED_KEY, false)

    override fun markGuestSettingsImported(userId: String) {
        prefs(userId).edit().putBoolean(GUEST_IMPORTED_KEY, true).apply()
    }

    override fun clearGuestSettingsImported(userId: String) {
        prefs(userId).edit().remove(GUEST_IMPORTED_KEY).apply()
    }

    override fun hasSyncedWithCloud(userId: String): Boolean =
        prefs(userId).getBoolean(SYNCED_KEY, false)

    override fun markSyncedWithCloud(userId: String) {
        prefs(userId).edit().putBoolean(SYNCED_KEY, true).apply()
    }

    override fun clearAll(userId: String): Boolean = prefs(userId).edit().clear().commit()

    private companion object {
        const val FILE_NAME = "vendanzacare_prefs"
        const val SCALE_KEY = "escala_texto"
        const val LANGUAGE_KEY = "idioma"
        const val NAME_KEY = "nome"
        const val BIRTH_DATE_KEY = "nascimento"
        const val QUESTIONS_KEY = "perguntas"
        const val CHECKLIST_PREFIX = "guide_checklist_"
        const val CLOUD_AI_KEY = "ia_nuvem"
        const val GUEST_IMPORTED_KEY = "convidado_importado"
        const val SYNCED_KEY = "synced_with_cloud"
    }
}
