package pt.upca.vendanzacare.repositories

import java.io.IOException
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.UiError

/** Orchestrates GDPR Art. 17 data erasure and permanent account deletion for signed-in accounts. */
interface AccountDataManager {
    /** Emits once whenever a signed-in account has been permanently deleted. */
    val accountDeleted: SharedFlow<Unit>

    /** Erases all cloud and local records for [userId] while keeping the login account active. */
    suspend fun deleteAllAccountData(userId: String): ResultWrapper<Unit>

    /** Re-authenticates, erases cloud + local data, and deletes the signed-in Firebase account. */
    suspend fun deleteAccount(password: String): ResultWrapper<Unit>
}

@Singleton
class DefaultAccountDataManager internal constructor(
    private val auth: AuthRepository,
    private val cloud: CloudSyncGateway,
    private val medications: MedicationRepository,
    private val doses: DoseRepository,
    private val contacts: ContactRepository,
    private val preferences: PreferencesRepository,
    private val photos: PhotoRepository.Factory,
    private val pdfExporter: EmergencyPdfExporter,
    private val reminders: ReminderScheduler,
    private val sync: CloudSyncCoordinator,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AccountDataManager {

    constructor(
        auth: AuthRepository,
        cloud: CloudSyncGateway,
        medications: MedicationRepository,
        doses: DoseRepository,
        contacts: ContactRepository,
        preferences: PreferencesRepository,
        photos: PhotoRepository.Factory,
        pdfExporter: EmergencyPdfExporter,
        reminders: ReminderScheduler,
        sync: CloudSyncCoordinator,
    ) : this(
        auth = auth,
        cloud = cloud,
        medications = medications,
        doses = doses,
        contacts = contacts,
        preferences = preferences,
        photos = photos,
        pdfExporter = pdfExporter,
        reminders = reminders,
        sync = sync,
        ioDispatcher = Dispatchers.IO,
    )

    private val _accountDeleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val accountDeleted: SharedFlow<Unit> = _accountDeleted.asSharedFlow()

    override suspend fun deleteAllAccountData(userId: String): ResultWrapper<Unit> = withContext(ioDispatcher) {
        if (userId == GUEST_UID || userId.isBlank()) {
            return@withContext ResultWrapper.Error(UiError.DELETE_DATA_FAILED)
        }
        if (!cloud.enabled) {
            return@withContext ResultWrapper.Error(UiError.ACCOUNTS_UNAVAILABLE)
        }

        // Delete on the server first so an offline failure leaves local data untouched.
        try {
            cloud.deleteAllUserData(userId, includeProfile = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val reason = if (error is CloudUnavailableException || error is IOException) {
                UiError.OFFLINE
            } else {
                UiError.DELETE_DATA_FAILED
            }
            return@withContext ResultWrapper.Error(reason)
        }

        try {
            medications.clearAllLocal(userId)
            doses.clearAllLocal(userId)
            contacts.clearAllLocal(userId)
            val photosDeleted = photos.forUser(userId).deleteAll()
            preferences.saveSelectedQuestions(userId, emptySet())
            val checklistsCleared = preferences.clearGuideChecklists(userId)
            preferences.clearGuestSettingsImported(userId)
            reminders.cancelAll(userId)
            val pdfCleared = pdfExporter.clearForUser(userId)
            sync.notifyPreferencesChanged(userId)
            check(photosDeleted && checklistsCleared && pdfCleared) { "Could not clear all local account data" }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withContext ResultWrapper.Error(UiError.DELETE_DATA_FAILED)
        }

        ResultWrapper.Success(Unit)
    }

    override suspend fun deleteAccount(password: String): ResultWrapper<Unit> = withContext(ioDispatcher) {
        val outcome = auth.deleteAccount(password) { uid ->
            require(uid != GUEST_UID && uid.isNotBlank()) { "Guest mode cannot be deleted as an account" }
            if (cloud.enabled) {
                cloud.deleteAllUserData(uid, includeProfile = true)
            }
            medications.clearAllLocal(uid)
            doses.clearAllLocal(uid)
            contacts.clearAllLocal(uid)
            val photosDeleted = photos.forUser(uid).deleteAll()
            val preferencesCleared = preferences.clearAll(uid)
            reminders.cancelAll(uid)
            val pdfCleared = pdfExporter.clearForUser(uid)
            check(photosDeleted && preferencesCleared && pdfCleared) { "Could not clear all local account data" }
        }
        if (outcome is ResultWrapper.Success) {
            _accountDeleted.tryEmit(Unit)
        }
        outcome
    }
}
