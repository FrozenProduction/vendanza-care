package pt.upca.vendanzacare.repositories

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
}
