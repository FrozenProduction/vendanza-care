package pt.upca.vendanzacare.services.cloud

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.tasks.await
import pt.upca.vendanzacare.models.CloudContact
import pt.upca.vendanzacare.models.CloudDose
import pt.upca.vendanzacare.models.CloudMedication
import pt.upca.vendanzacare.models.CloudPreferences
import pt.upca.vendanzacare.models.CloudSyncIds
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.repositories.CloudSyncGateway

/**
 * Real-time Cloud Firestore gateway using `callbackFlow` + `addSnapshotListener` + `awaitClose`.
 * Guest mode (`GUEST_UID`) is blocked at every entry point so guest sessions stay 100% local.
 */
class FirestoreSyncGateway(
    private val firestore: FirebaseFirestore,
) : CloudSyncGateway {

    override val enabled: Boolean = true

    private fun userDoc(userId: String) = firestore.collection(USERS).document(userId)

    override fun observePreferences(userId: String): Flow<CloudPreferences> {
        if (userId == GUEST_UID) return emptyFlow()
        return callbackFlow {
            val registration = userDoc(userId).addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) return@addSnapshotListener
                val language = doc.getString("language")?.takeIf { it == "pt" || it == "en" }
                val textScale = (doc.get("textScale") as? Number)?.toFloat()
                val selectedQuestions = (doc.get("selectedQuestions") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toSet()
                val cloudAiEnabled = doc.getBoolean("cloudAiEnabled")
                trySend(CloudPreferences(language, textScale, selectedQuestions, cloudAiEnabled))
            }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun updatePreferences(userId: String, fields: Map<String, Any>) {
        if (userId == GUEST_UID || fields.isEmpty()) return
        userDoc(userId).update(fields).await()
    }

    override fun observeMedications(userId: String): Flow<List<CloudMedication>> {
        if (userId == GUEST_UID) return emptyFlow()
        return callbackFlow {
            val registration = userDoc(userId).collection(MEDICATIONS).addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                val list = snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val times = (doc.get("times") as? List<*>)
                        ?.mapNotNull { (it as? Number)?.toInt() }
                        ?.distinct()
                        ?.sorted()
                        .orEmpty()
                    CloudMedication(
                        id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id,
                        name = name,
                        dose = doc.getString("dose").orEmpty(),
                        times = times,
                        note = doc.getString("note").orEmpty(),
                        activeIngredient = doc.getString("activeIngredient").orEmpty(),
                        strength = doc.getString("strength").orEmpty(),
                        form = doc.getString("form").orEmpty(),
                        photoBase64 = doc.getString("photoBase64")?.takeIf { it.isNotBlank() },
                        endDate = doc.getString("endDate").orEmpty(),
                        updatedAt = doc.getLong("updatedAt") ?: 0L,
                    )
                }
                trySend(list)
            }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun upsertMedication(
        userId: String,
        medication: CloudMedication,
        includePhotoField: Boolean,
    ) {
        if (userId == GUEST_UID) return
        val payload = linkedMapOf<String, Any?>(
            "id" to medication.id,
            "name" to medication.name,
            "dose" to medication.dose,
            "times" to medication.times,
            "note" to medication.note,
            "activeIngredient" to medication.activeIngredient,
            "strength" to medication.strength,
            "form" to medication.form,
            "endDate" to medication.endDate,
            "updatedAt" to medication.updatedAt,
        )
        if (includePhotoField) {
            payload["photoBase64"] = medication.photoBase64
        }
        userDoc(userId)
            .collection(MEDICATIONS)
            .document(medication.id)
            .set(payload, SetOptions.merge())
            .await()
    }

    override suspend fun deleteMedication(userId: String, medicationId: String) {
        if (userId == GUEST_UID) return
        userDoc(userId).collection(MEDICATIONS).document(medicationId).delete().await()
    }

    override fun observeDoses(userId: String, cutoffDay: String): Flow<List<CloudDose>> {
        if (userId == GUEST_UID) return emptyFlow()
        return callbackFlow {
            val registration = userDoc(userId)
                .collection(DOSES)
                .whereGreaterThanOrEqualTo("day", cutoffDay)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null) return@addSnapshotListener
                    val list = snap.documents.mapNotNull { doc ->
                        val day = doc.getString("day")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val doseKey = doc.getString("doseKey")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        CloudDose(
                            day = day,
                            doseKey = doseKey,
                            taken = doc.getBoolean("taken") ?: true,
                            updatedAt = doc.getLong("updatedAt") ?: 0L,
                        )
                    }
                    trySend(list)
                }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun upsertDose(userId: String, dose: CloudDose) {
        if (userId == GUEST_UID) return
        val docId = CloudSyncIds.doseDocId(dose.day, dose.doseKey)
        val payload = mapOf(
            "day" to dose.day,
            "doseKey" to dose.doseKey,
            "taken" to dose.taken,
            "updatedAt" to dose.updatedAt,
        )
        userDoc(userId).collection(DOSES).document(docId).set(payload).await()
    }

    override suspend fun deleteDose(userId: String, day: String, doseKey: String) {
        if (userId == GUEST_UID) return
        val docId = CloudSyncIds.doseDocId(day, doseKey)
        userDoc(userId).collection(DOSES).document(docId).delete().await()
    }

    override fun observeContacts(userId: String): Flow<List<CloudContact>> {
        if (userId == GUEST_UID) return emptyFlow()
        return callbackFlow {
            val registration = userDoc(userId).collection(CONTACTS).addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                val list = snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val phone = doc.getString("phone")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    CloudContact(
                        id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id,
                        name = name,
                        phone = phone,
                        updatedAt = doc.getLong("updatedAt") ?: 0L,
                    )
                }
                trySend(list)
            }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun upsertContact(userId: String, contact: CloudContact) {
        if (userId == GUEST_UID) return
        val payload = mapOf(
            "id" to contact.id,
            "name" to contact.name,
            "phone" to contact.phone,
            "updatedAt" to contact.updatedAt,
        )
        userDoc(userId).collection(CONTACTS).document(contact.id).set(payload).await()
    }

    override suspend fun deleteContact(userId: String, contactId: String) {
        if (userId == GUEST_UID) return
        userDoc(userId).collection(CONTACTS).document(contactId).delete().await()
    }

    private companion object {
        const val USERS = "users"
        const val MEDICATIONS = "medications"
        const val DOSES = "doses"
        const val CONTACTS = "contacts"
    }
}
