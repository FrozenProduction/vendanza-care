package pt.upca.vendanzacare.models

import java.security.MessageDigest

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
