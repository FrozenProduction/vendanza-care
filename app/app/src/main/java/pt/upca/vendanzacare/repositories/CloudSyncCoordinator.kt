package pt.upca.vendanzacare.repositories

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.normalizeTextScale
import pt.upca.vendanzacare.models.CloudPreferences
import pt.upca.vendanzacare.models.GUEST_UID

/**
 * Coordinates real-time Firestore -> Room / SharedPreferences synchronization for signed-in accounts.
 * Guest sessions (`GUEST_UID`) are skipped completely so they remain 100% local and offline.
 */
@Singleton
class CloudSyncCoordinator @Inject constructor(
    private val cloud: CloudSyncGateway,
    private val medications: MedicationRepository,
    private val doses: DoseRepository,
    private val contacts: ContactRepository,
    private val preferences: PreferencesRepository,
) {
    private val _preferencesSynced = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val preferencesSynced: SharedFlow<String> = _preferencesSynced.asSharedFlow()

    /** Pushes one or more optional preference fields to `users/{uid}` for signed-in accounts. */
    suspend fun pushPreferences(userId: String, fields: Map<String, Any>) {
        if (userId == GUEST_UID || !cloud.enabled || fields.isEmpty()) return
        runCatching { cloud.updatePreferences(userId, fields) }
    }

    /**
     * Starts live Firestore listeners for [userId] until cancelled (e.g. on sign-out or account switch).
     * Restoring medications in Room automatically triggers alarm rescheduling in `VendanzaApp`.
     */
    suspend fun syncUser(userId: String) {
        if (userId == GUEST_UID || !cloud.enabled) return
        coroutineScope {
            launch {
                var firstSnapshot = true
                cloud.observeMedications(userId)
                    .catch { /* keep local Room cache when offline */ }
                    .collect { remote ->
                        medications.syncFromCloud(userId, remote, allowUploadWhenRemoteEmpty = firstSnapshot)
                        firstSnapshot = false
                    }
            }
            launch {
                var firstSnapshot = true
                val cutoff = CalendarUtils.day(-RoomDoseRepository.RETENTION_DAYS)
                cloud.observeDoses(userId, cutoff)
                    .catch { /* keep local Room cache when offline */ }
                    .collect { remote ->
                        doses.syncFromCloud(userId, cutoff, remote, allowUploadWhenRemoteEmpty = firstSnapshot)
                        firstSnapshot = false
                    }
            }
            launch {
                var firstSnapshot = true
                cloud.observeContacts(userId)
                    .catch { /* keep local Room cache when offline */ }
                    .collect { remote ->
                        contacts.syncFromCloud(userId, remote, allowUploadWhenRemoteEmpty = firstSnapshot)
                        firstSnapshot = false
                    }
            }
            launch {
                cloud.observePreferences(userId)
                    .catch { /* keep local SharedPreferences when offline */ }
                    .collect { remote ->
                        if (applyRemotePreferences(userId, remote)) {
                            _preferencesSynced.tryEmit(userId)
                        }
                    }
            }
        }
    }

    internal fun applyRemotePreferences(userId: String, remote: CloudPreferences): Boolean {
        if (userId == GUEST_UID) return false
        var changed = false
        remote.language?.takeIf { it == "pt" || it == "en" }?.let { lang ->
            if (preferences.language(userId) != lang) {
                preferences.saveLanguage(userId, lang)
                changed = true
            }
        }
        remote.textScale?.let { raw ->
            val scale = normalizeTextScale(raw)
            if (preferences.textScale(userId) != scale) {
                preferences.saveTextScale(userId, scale)
                changed = true
            }
        }
        remote.selectedQuestions?.let { questions ->
            if (preferences.selectedQuestions(userId) != questions) {
                preferences.saveSelectedQuestions(userId, questions)
                changed = true
            }
        }
        remote.cloudAiEnabled?.let { enabled ->
            if (preferences.cloudAiEnabled(userId) != enabled) {
                preferences.saveCloudAiEnabled(userId, enabled)
                changed = true
            }
        }
        return changed
    }
}
