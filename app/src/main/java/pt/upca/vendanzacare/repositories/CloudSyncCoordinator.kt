package pt.upca.vendanzacare.repositories

import java.util.concurrent.atomic.AtomicBoolean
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
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.CloudPreferences
import pt.upca.vendanzacare.models.GUEST_UID

/** Coordinates Firestore sync with local storage; guest sessions stay offline. */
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

    /** Notifies listeners that local preferences for [userId] changed outside direct SessionViewModel writes. */
    fun notifyPreferencesChanged(userId: String) {
        if (userId != GUEST_UID) _preferencesSynced.tryEmit(userId)
    }

    /** Starts live Firestore listeners for [userId] until cancelled. */
    suspend fun syncUser(userId: String) {
        if (userId == GUEST_UID || !cloud.enabled) return
        // All three listeners share the same initial decision, regardless of which one responds first.
        val previouslySynced = preferences.hasSyncedWithCloud(userId)
        val synced = AtomicBoolean(previouslySynced)
        fun markSynced() {
            if (synced.compareAndSet(false, true)) preferences.markSyncedWithCloud(userId)
        }
        coroutineScope {
            launch {
                var firstSnapshot = true
                cloud.observeMedications(userId)
                    .catch { /* keep local Room cache when offline */ }
                    .collect { remote ->
                        medications.syncFromCloud(userId, remote, allowUploadWhenRemoteEmpty = firstSnapshot && !previouslySynced)
                        markSynced()
                        firstSnapshot = false
                    }
            }
            launch {
                var firstSnapshot = true
                val cutoff = CalendarUtils.day(-RoomDoseRepository.RETENTION_DAYS)
                cloud.observeDoses(userId, cutoff)
                    .catch { /* keep local Room cache when offline */ }
                    .collect { remote ->
                        doses.syncFromCloud(userId, cutoff, remote, allowUploadWhenRemoteEmpty = firstSnapshot && !previouslySynced)
                        markSynced()
                        firstSnapshot = false
                    }
            }
            launch {
                var firstSnapshot = true
                cloud.observeContacts(userId)
                    .catch { /* keep local Room cache when offline */ }
                    .collect { remote ->
                        contacts.syncFromCloud(userId, remote, allowUploadWhenRemoteEmpty = firstSnapshot && !previouslySynced)
                        markSynced()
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
        remote.language?.takeIf(AppLanguages::isSupported)?.let { lang ->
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
