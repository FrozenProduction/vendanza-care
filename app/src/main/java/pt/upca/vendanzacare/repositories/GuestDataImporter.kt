package pt.upca.vendanzacare.repositories

import java.util.UUID
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.domain.normalizeTextScale
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.FirestoreSchema
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.GuestImportResult
import pt.upca.vendanzacare.models.GuestImportSummary
import pt.upca.vendanzacare.models.Medication

/** Inspects and explicitly imports local guest-mode records into a signed-in account. */
interface GuestDataImporter {
    suspend fun inspect(targetUserId: String): GuestImportSummary
    suspend fun importToAccount(targetUserId: String): GuestImportResult
}

@Singleton
class DefaultGuestDataImporter internal constructor(
    private val medications: MedicationRepository,
    private val doses: DoseRepository,
    private val contacts: ContactRepository,
    private val preferences: PreferencesRepository,
    private val photos: PhotoRepository.Factory,
    private val sync: CloudSyncCoordinator,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val cutoffDayProvider: () -> String = { CalendarUtils.day(-RoomDoseRepository.RETENTION_DAYS) },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : GuestDataImporter {

    constructor(
        medications: MedicationRepository,
        doses: DoseRepository,
        contacts: ContactRepository,
        preferences: PreferencesRepository,
        photos: PhotoRepository.Factory,
        sync: CloudSyncCoordinator,
    ) : this(
        medications = medications,
        doses = doses,
        contacts = contacts,
        preferences = preferences,
        photos = photos,
        sync = sync,
        ioDispatcher = Dispatchers.IO,
    )

    override suspend fun inspect(targetUserId: String): GuestImportSummary = withContext(ioDispatcher) {
        if (targetUserId == GUEST_UID || targetUserId.isBlank()) return@withContext GuestImportSummary()
        val plan = buildImportPlan(targetUserId)
        GuestImportSummary(
            medicationCount = plan.pendingMedications.size,
            doseCount = plan.pendingDosesByDay.values.sumOf { it.size },
            contactCount = plan.pendingContacts.size,
            hasSettings = plan.shouldImportSettings,
        )
    }

    override suspend fun importToAccount(targetUserId: String): GuestImportResult = withContext(ioDispatcher) {
        require(targetUserId != GUEST_UID && targetUserId.isNotBlank()) {
            "Guest data can only be imported into a signed-in account"
        }

        val plan = buildImportPlan(targetUserId)
        val targetPhotos = photos.forUser(targetUserId)

        var importedMedications = 0
        for (item in plan.pendingMedications) {
            val copiedPhoto = item.source.photo
                ?.takeIf { it.isNotBlank() }
                ?.let { targetPhotos.copyPhotoFromGuest(it) }
            val targetMed = item.source.copy(id = item.targetId, photo = copiedPhoto)
            medications.save(targetUserId, targetMed)
            importedMedications++
        }

        var importedDoses = 0
        for ((day, keys) in plan.pendingDosesByDay.toSortedMap()) {
            if (keys.isEmpty()) continue
            doses.mark(targetUserId, day, keys, taken = true)
            importedDoses += keys.size
        }

        var importedContacts = 0
        for (contact in plan.pendingContacts) {
            contacts.save(targetUserId, contact)
            importedContacts++
        }

        var importedSettings = false
        if (plan.shouldImportSettings) {
            val guestScale = normalizeTextScale(preferences.textScale(GUEST_UID))
            val guestLanguage = AppLanguages.normalize(preferences.language(GUEST_UID))
            val cloudAiEnabled = preferences.cloudAiEnabled(targetUserId) && preferences.cloudAiEnabled(GUEST_UID)
            val mergedQuestions = (preferences.selectedQuestions(targetUserId) + preferences.selectedQuestions(GUEST_UID))
                .sorted()
                .take(MAX_SELECTED_QUESTIONS)
                .toSet()

            preferences.saveTextScale(targetUserId, guestScale)
            preferences.saveLanguage(targetUserId, guestLanguage)
            preferences.saveCloudAiEnabled(targetUserId, cloudAiEnabled)
            preferences.saveSelectedQuestions(targetUserId, mergedQuestions)

            sync.pushPreferences(
                targetUserId,
                mapOf(
                    FirestoreSchema.FIELD_TEXT_SCALE to guestScale.toDouble(),
                    FirestoreSchema.FIELD_LANGUAGE to guestLanguage,
                    FirestoreSchema.FIELD_CLOUD_AI_ENABLED to cloudAiEnabled,
                    FirestoreSchema.FIELD_SELECTED_QUESTIONS to mergedQuestions.sorted(),
                ),
            )
            preferences.markGuestSettingsImported(targetUserId)
            sync.notifyPreferencesChanged(targetUserId)
            importedSettings = true
        }

        GuestImportResult(
            importedMedications = importedMedications,
            skippedMedications = plan.skippedMedications,
            importedDoses = importedDoses,
            importedContacts = importedContacts,
            importedSettings = importedSettings,
        )
    }

    private suspend fun buildImportPlan(targetUserId: String): ImportPlan {
        val guestMeds = medications.list(GUEST_UID)
        val targetMeds = medications.list(targetUserId)

        val targetById = targetMeds.associateBy { it.id }
        val targetMedIds = targetById.keys.toMutableSet()
        val targetMedIdBySignature = mutableMapOf<MedicationSignature, String>()
        for (med in targetMeds) {
            targetMedIdBySignature.putIfAbsent(medicationSignature(med), med.id)
        }

        val guestToTargetMedId = mutableMapOf<String, String>()
        val pendingMedications = mutableListOf<PendingMedication>()
        var skippedMedications = 0

        for (guestMed in guestMeds) {
            val signature = medicationSignature(guestMed)
            val existing = targetById[guestMed.id]?.takeIf { medicationSignature(it) == signature }?.id
                ?: targetMedIdBySignature[signature]
            if (existing != null) {
                guestToTargetMedId[guestMed.id] = existing
                skippedMedications++
                continue
            }
            val targetId = if (guestMed.id.isNotBlank() && guestMed.id !in targetMedIds) {
                guestMed.id
            } else {
                idGenerator()
            }
            targetMedIds += targetId
            targetMedIdBySignature[signature] = targetId
            guestToTargetMedId[guestMed.id] = targetId
            pendingMedications += PendingMedication(source = guestMed, targetId = targetId)
        }

        val cutoffDay = cutoffDayProvider()
        val guestDoses = doses.listFrom(GUEST_UID, cutoffDay)
        val targetDoses = doses.listFrom(targetUserId, cutoffDay)
        val pendingDosesByDay = linkedMapOf<String, MutableSet<String>>()

        for ((day, keys) in guestDoses) {
            if (day < cutoffDay) continue
            val existingForDay = targetDoses[day].orEmpty()
            for (rawKey in keys) {
                val (guestMedId, minute) = parseDoseKey(rawKey) ?: continue
                val targetMedId = guestToTargetMedId[guestMedId] ?: continue
                val mappedKey = MedicationRules.doseKey(targetMedId, minute)
                if (mappedKey !in existingForDay) {
                    pendingDosesByDay.getOrPut(day) { linkedSetOf() } += mappedKey
                }
            }
        }

        val guestContacts = contacts.list(GUEST_UID)
        val targetContacts = contacts.list(targetUserId)
        val targetContactIds = targetContacts.map { it.id }.toMutableSet()
        val targetContactSignatures = targetContacts.map(::contactSignature).toMutableSet()
        val pendingContacts = mutableListOf<Contact>()

        for (guestContact in guestContacts) {
            val signature = contactSignature(guestContact)
            if (guestContact.id in targetContactIds || signature in targetContactSignatures) continue
            val targetId = if (guestContact.id.isNotBlank() && guestContact.id !in targetContactIds) {
                guestContact.id
            } else {
                idGenerator()
            }
            targetContactIds += targetId
            targetContactSignatures += signature
            pendingContacts += guestContact.copy(id = targetId)
        }

        val shouldImportSettings = !preferences.hasGuestSettingsImported(targetUserId) &&
            preferences.hasCustomPreferences(GUEST_UID)

        return ImportPlan(
            pendingMedications = pendingMedications,
            skippedMedications = skippedMedications,
            pendingDosesByDay = pendingDosesByDay,
            pendingContacts = pendingContacts,
            shouldImportSettings = shouldImportSettings,
        )
    }

    private data class MedicationSignature(
        val name: String,
        val strength: String,
        val dose: String,
        val times: List<Int>,
    )

    private fun medicationSignature(med: Medication) = MedicationSignature(
        MedicationRules.normalize(med.name).trim(),
        MedicationRules.normalize(med.strength).trim(),
        MedicationRules.normalize(med.dose).trim(),
        med.times.sorted(),
    )

    private fun contactSignature(contact: Contact): Pair<String, String> =
        MedicationRules.normalize(contact.name).trim() to MedicationRules.dialableNumber(contact.number)

    private fun parseDoseKey(key: String): Pair<String, Int>? {
        val separator = key.lastIndexOf('@')
        if (separator <= 0) return null
        val minute = key.substring(separator + 1).toIntOrNull() ?: return null
        if (minute !in 0 until MedicationRules.MINUTES_PER_DAY) return null
        return key.substring(0, separator) to minute
    }

    private data class PendingMedication(
        val source: Medication,
        val targetId: String,
    )

    private data class ImportPlan(
        val pendingMedications: List<PendingMedication>,
        val skippedMedications: Int,
        val pendingDosesByDay: Map<String, Set<String>>,
        val pendingContacts: List<Contact>,
        val shouldImportSettings: Boolean,
    )

    companion object {
        const val MAX_SELECTED_QUESTIONS = 50
    }
}
