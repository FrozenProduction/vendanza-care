package pt.upca.vendanzacare.services.cloud

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.tasks.await
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.CloudContact
import pt.upca.vendanzacare.models.CloudDose
import pt.upca.vendanzacare.models.CloudMedication
import pt.upca.vendanzacare.models.CloudPreferences
import pt.upca.vendanzacare.models.CloudSyncIds
import pt.upca.vendanzacare.models.FirestoreSchema
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.repositories.CloudSyncGateway
import pt.upca.vendanzacare.repositories.CloudUnavailableException

internal fun cloudSchedule(values: List<*>?): List<Int> =
    MedicationRules.validMinutes(values.orEmpty().filterIsInstance<Number>())

/** Real-time Cloud Firestore gateway. Guest sessions stay strictly local. */
class FirestoreSyncGateway(
    private val firestore: FirebaseFirestore,
) : CloudSyncGateway {

    override val enabled: Boolean = true

    private fun userDoc(userId: String) = firestore.collection(FirestoreSchema.USERS).document(userId)

    override fun observePreferences(userId: String): Flow<CloudPreferences> {
        if (userId == GUEST_UID) return emptyFlow()
        return callbackFlow {
            val registration = userDoc(userId).addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) return@addSnapshotListener
                val language = doc.getString(FirestoreSchema.FIELD_LANGUAGE)?.takeIf(AppLanguages::isSupported)
                val textScale = (doc.get(FirestoreSchema.FIELD_TEXT_SCALE) as? Number)?.toFloat()
                val selectedQuestions = (doc.get(FirestoreSchema.FIELD_SELECTED_QUESTIONS) as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toSet()
                val cloudAiEnabled = doc.getBoolean(FirestoreSchema.FIELD_CLOUD_AI_ENABLED)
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
            // A cache miss is not evidence that the remote collection is empty.
            val registration = userDoc(userId).collection(FirestoreSchema.MEDICATIONS).addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                if (error != null || snap == null || snap.metadata.isFromCache) return@addSnapshotListener
                val list = snap.documents.mapNotNull { doc ->
                    val name = doc.getString(FirestoreSchema.FIELD_NAME)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val times = cloudSchedule(doc.get(FirestoreSchema.FIELD_TIMES) as? List<*>)
                    CloudMedication(
                        id = doc.getString(FirestoreSchema.FIELD_ID)?.takeIf { it.isNotBlank() } ?: doc.id,
                        name = name,
                        dose = doc.getString(FirestoreSchema.FIELD_DOSE).orEmpty(),
                        times = times,
                        note = doc.getString(FirestoreSchema.FIELD_NOTE).orEmpty(),
                        activeIngredient = doc.getString(FirestoreSchema.FIELD_ACTIVE_INGREDIENT).orEmpty(),
                        strength = doc.getString(FirestoreSchema.FIELD_STRENGTH).orEmpty(),
                        form = doc.getString(FirestoreSchema.FIELD_FORM).orEmpty(),
                        photoBase64 = doc.getString(FirestoreSchema.FIELD_PHOTO_BASE64)?.takeIf { it.isNotBlank() },
                        endDate = doc.getString(FirestoreSchema.FIELD_END_DATE).orEmpty(),
                        updatedAt = doc.getLong(FirestoreSchema.FIELD_UPDATED_AT) ?: 0L,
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
            FirestoreSchema.FIELD_ID to medication.id,
            FirestoreSchema.FIELD_NAME to medication.name,
            FirestoreSchema.FIELD_DOSE to medication.dose,
            FirestoreSchema.FIELD_TIMES to medication.times,
            FirestoreSchema.FIELD_NOTE to medication.note,
            FirestoreSchema.FIELD_ACTIVE_INGREDIENT to medication.activeIngredient,
            FirestoreSchema.FIELD_STRENGTH to medication.strength,
            FirestoreSchema.FIELD_FORM to medication.form,
            FirestoreSchema.FIELD_END_DATE to medication.endDate,
            FirestoreSchema.FIELD_UPDATED_AT to medication.updatedAt,
        )
        if (includePhotoField) {
            payload[FirestoreSchema.FIELD_PHOTO_BASE64] = medication.photoBase64
        }
        userDoc(userId)
            .collection(FirestoreSchema.MEDICATIONS)
            .document(medication.id)
            .set(payload, SetOptions.merge())
            .await()
    }

    override suspend fun deleteMedication(userId: String, medicationId: String) {
        if (userId == GUEST_UID) return
        userDoc(userId).collection(FirestoreSchema.MEDICATIONS).document(medicationId).delete().await()
    }

    override fun observeDoses(userId: String, cutoffDay: String): Flow<List<CloudDose>> {
        if (userId == GUEST_UID) return emptyFlow()
        return callbackFlow {
            val registration = userDoc(userId)
                .collection(FirestoreSchema.DOSES)
                .whereGreaterThanOrEqualTo(FirestoreSchema.FIELD_DAY, cutoffDay)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                    if (error != null || snap == null || snap.metadata.isFromCache) return@addSnapshotListener
                    val list = snap.documents.mapNotNull { doc ->
                        val day = doc.getString(FirestoreSchema.FIELD_DAY)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val doseKey = doc.getString(FirestoreSchema.FIELD_DOSE_KEY)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val minute = doseKey.substringAfterLast('@', "").toIntOrNull() ?: return@mapNotNull null
                        if (minute !in 0 until MedicationRules.MINUTES_PER_DAY) return@mapNotNull null
                        CloudDose(
                            day = day,
                            doseKey = doseKey,
                            taken = doc.getBoolean(FirestoreSchema.FIELD_TAKEN) ?: true,
                            updatedAt = doc.getLong(FirestoreSchema.FIELD_UPDATED_AT) ?: 0L,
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
            FirestoreSchema.FIELD_DAY to dose.day,
            FirestoreSchema.FIELD_DOSE_KEY to dose.doseKey,
            FirestoreSchema.FIELD_TAKEN to dose.taken,
            FirestoreSchema.FIELD_UPDATED_AT to dose.updatedAt,
        )
        userDoc(userId).collection(FirestoreSchema.DOSES).document(docId).set(payload).await()
    }

    override suspend fun deleteDose(userId: String, day: String, doseKey: String) {
        if (userId == GUEST_UID) return
        val docId = CloudSyncIds.doseDocId(day, doseKey)
        userDoc(userId).collection(FirestoreSchema.DOSES).document(docId).delete().await()
    }

    override fun observeContacts(userId: String): Flow<List<CloudContact>> {
        if (userId == GUEST_UID) return emptyFlow()
        return callbackFlow {
            val registration = userDoc(userId).collection(FirestoreSchema.CONTACTS).addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                if (error != null || snap == null || snap.metadata.isFromCache) return@addSnapshotListener
                val list = snap.documents.mapNotNull { doc ->
                    val name = doc.getString(FirestoreSchema.FIELD_NAME)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val phone = doc.getString(FirestoreSchema.FIELD_PHONE)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    CloudContact(
                        id = doc.getString(FirestoreSchema.FIELD_ID)?.takeIf { it.isNotBlank() } ?: doc.id,
                        name = name,
                        phone = phone,
                        updatedAt = doc.getLong(FirestoreSchema.FIELD_UPDATED_AT) ?: 0L,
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
            FirestoreSchema.FIELD_ID to contact.id,
            FirestoreSchema.FIELD_NAME to contact.name,
            FirestoreSchema.FIELD_PHONE to contact.phone,
            FirestoreSchema.FIELD_UPDATED_AT to contact.updatedAt,
        )
        userDoc(userId).collection(FirestoreSchema.CONTACTS).document(contact.id).set(payload).await()
    }

    override suspend fun deleteContact(userId: String, contactId: String) {
        if (userId == GUEST_UID) return
        userDoc(userId).collection(FirestoreSchema.CONTACTS).document(contactId).delete().await()
    }

    override suspend fun deleteAllUserData(userId: String, includeProfile: Boolean) {
        if (userId == GUEST_UID) return
        try {
            val root = userDoc(userId)
            val profileSnap = root.get(Source.SERVER).await()
            val medsSnap = root.collection(FirestoreSchema.MEDICATIONS).get(Source.SERVER).await()
            val dosesSnap = root.collection(FirestoreSchema.DOSES).get(Source.SERVER).await()
            val contactsSnap = root.collection(FirestoreSchema.CONTACTS).get(Source.SERVER).await()

            val refs = mutableListOf<DocumentReference>()
            medsSnap.documents.mapTo(refs) { it.reference }
            dosesSnap.documents.mapTo(refs) { it.reference }
            contactsSnap.documents.mapTo(refs) { it.reference }
            if (includeProfile && profileSnap.exists()) {
                refs += root
            }

            for (chunk in refs.chunked(MAX_BATCH_DELETES)) {
                val batch = firestore.batch()
                for (ref in chunk) batch.delete(ref)
                batch.commit().await()
            }

            if (!includeProfile && profileSnap.exists()) {
                root.update(mapOf(FirestoreSchema.FIELD_SELECTED_QUESTIONS to emptyList<String>())).await()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: FirebaseFirestoreException) {
            if (error.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) {
                throw CloudUnavailableException(error)
            }
            throw error
        } catch (error: FirebaseNetworkException) {
            throw CloudUnavailableException(error)
        }
    }

    private companion object {
        const val MAX_BATCH_DELETES = 400
    }
}
