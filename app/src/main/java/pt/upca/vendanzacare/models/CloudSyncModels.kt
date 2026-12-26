package pt.upca.vendanzacare.models

import java.security.MessageDigest

/** Collection and field names shared by Cloud Firestore adapters and ViewModels. */
object FirestoreSchema {
    const val USERS = "users"
    const val MEDICATIONS = "medications"
    const val DOSES = "doses"
    const val CONTACTS = "contacts"

    const val FIELD_DISPLAY_NAME = "nomeUtilizador"
    const val FIELD_BIRTH_DATE = "dataNascimento"
    const val FIELD_EMAIL = "email"
    const val FIELD_CREATED_AT = "createdAt"

    const val FIELD_LANGUAGE = "language"
    const val FIELD_TEXT_SCALE = "textScale"
    const val FIELD_SELECTED_QUESTIONS = "selectedQuestions"
    const val FIELD_CLOUD_AI_ENABLED = "cloudAiEnabled"

    const val FIELD_ID = "id"
    const val FIELD_NAME = "name"
    const val FIELD_DOSE = "dose"
    const val FIELD_TIMES = "times"
    const val FIELD_NOTE = "note"
    const val FIELD_ACTIVE_INGREDIENT = "activeIngredient"
    const val FIELD_STRENGTH = "strength"
    const val FIELD_FORM = "form"
    const val FIELD_PHOTO_BASE64 = "photoBase64"
    const val FIELD_END_DATE = "endDate"
    const val FIELD_UPDATED_AT = "updatedAt"
    const val FIELD_DAY = "day"
    const val FIELD_DOSE_KEY = "doseKey"
    const val FIELD_TAKEN = "taken"
    const val FIELD_PHONE = "phone"
}

/** Optional user preferences synced on `users/{uid}` alongside the 4 core profile fields. */
data class CloudPreferences(
    val language: String? = null,
    val textScale: Float? = null,
    val selectedQuestions: Set<String>? = null,
    val cloudAiEnabled: Boolean? = null,
)

/** Firestore representation of `users/{uid}/medications/{medId}`. */
data class CloudMedication(
    val id: String,
    val name: String,
    val dose: String = "",
    val times: List<Int> = emptyList(),
    val note: String = "",
    val activeIngredient: String = "",
    val strength: String = "",
    val form: String = "",
    val photoBase64: String? = null,
    val endDate: String = "",
    val updatedAt: Long = 0L,
)

/** Firestore representation of `users/{uid}/doses/{day_doseKey}`. */
data class CloudDose(
    val day: String,
    val doseKey: String,
    val taken: Boolean = true,
    val updatedAt: Long = 0L,
)

/** Firestore representation of `users/{uid}/contacts/{contactId}`. */
data class CloudContact(
    val id: String,
    val name: String,
    val phone: String,
    val updatedAt: Long = 0L,
)

/** Deterministic IDs and content hashes shared between local storage and Firestore sync. */
object CloudSyncIds {
    fun doseDocId(day: String, doseKey: String): String = "${day}_${doseKey}"

    fun sanitizeId(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "item" }

    fun shortHash(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02x".format(it) }
    }
}
