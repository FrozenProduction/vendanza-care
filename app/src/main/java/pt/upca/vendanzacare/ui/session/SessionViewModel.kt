package pt.upca.vendanzacare.ui.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.normalizeTextScale
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.FirestoreSchema
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.CloudSyncCoordinator
import pt.upca.vendanzacare.repositories.PhotoRepository
import pt.upca.vendanzacare.repositories.PreferencesRepository
import pt.upca.vendanzacare.repositories.QrCodeEncoder
import pt.upca.vendanzacare.repositories.ResultWrapper

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val photos: PhotoRepository.Factory,
    private val auth: AuthRepository,
    private val preferences: PreferencesRepository,
    private val sync: CloudSyncCoordinator,
    val qrCodeEncoder: QrCodeEncoder,
) : ViewModel() {

    /** What the interface needs about the person currently using the app. */
    data class SessionState(
        val uid: String,
        val guest: Boolean,
        val name: String,
        val dateOfBirth: String,
        val scale: Float,
        val language: String,
        val email: String = "",
        val selected: Set<String> = emptySet(),
        val cloudAiEnabled: Boolean = true,
    )

    private val _state = MutableStateFlow<ResultWrapper<SessionState>>(ResultWrapper.Loading)
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            auth.account.collectLatest { account ->
                val current = (_state.value as? ResultWrapper.Success)?.data
                if (current != null && current.uid == account.uid) {
                    if (!current.guest) {
                        _state.value = ResultWrapper.Success(current.copy(
                            name = account.displayName, dateOfBirth = account.birthDate, email = account.email,
                        ))
                    }
                } else {
                    _state.value = ResultWrapper.Loading
                    try {
                        val session = withContext(Dispatchers.IO) { sessionState(account) }
                        _state.value = ResultWrapper.Success(session)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        _state.value = ResultWrapper.Error(UiError.PREFERENCES_UNAVAILABLE)
                    }
                }
            }
        }
        viewModelScope.launch {
            sync.preferencesSynced.collect { syncedUid ->
                val current = (_state.value as? ResultWrapper.Success)?.data ?: return@collect
                if (current.uid != syncedUid) return@collect
                val refreshed = withContext(Dispatchers.IO) {
                    current.copy(
                        scale = preferences.textScale(syncedUid),
                        language = preferences.language(syncedUid),
                        selected = preferences.selectedQuestions(syncedUid),
                        cloudAiEnabled = preferences.cloudAiEnabled(syncedUid),
                    )
                }
                if ((_state.value as? ResultWrapper.Success)?.data?.uid == syncedUid) {
                    _state.value = ResultWrapper.Success(refreshed)
                }
            }
        }
    }

    fun photosFor(userId: String) = photos.forUser(userId)

    private inline fun edit(update: (SessionState) -> SessionState) {
        val current = (_state.value as? ResultWrapper.Success)?.data ?: return
        if (current.uid == auth.account.value.uid) _state.value = ResultWrapper.Success(update(current))
    }

    private fun pushPref(uid: String, guest: Boolean, key: String, value: Any) {
        if (guest) return
        viewModelScope.launch(Dispatchers.IO) { sync.pushPreferences(uid, mapOf(key to value)) }
    }

    fun saveScale(value: Float) = edit { current ->
        val normalized = normalizeTextScale(value)
        preferences.saveTextScale(current.uid, normalized)
        pushPref(current.uid, current.guest, FirestoreSchema.FIELD_TEXT_SCALE, normalized.toDouble())
        current.copy(scale = normalized)
    }

    fun saveLanguage(value: String) = edit { current ->
        val normalized = AppLanguages.normalize(value)
        preferences.saveLanguage(current.uid, normalized)
        pushPref(current.uid, current.guest, FirestoreSchema.FIELD_LANGUAGE, normalized)
        current.copy(language = normalized)
    }

    fun saveCloudAiEnabled(enabled: Boolean) = edit { current ->
        preferences.saveCloudAiEnabled(current.uid, enabled)
        pushPref(current.uid, current.guest, FirestoreSchema.FIELD_CLOUD_AI_ENABLED, enabled)
        current.copy(cloudAiEnabled = enabled)
    }

    fun saveName(value: String) = edit { current ->
        preferences.saveName(current.uid, value)
        current.copy(name = value)
    }

    fun saveBirthDate(value: String) = edit { current ->
        preferences.saveBirthDate(current.uid, value)
        current.copy(dateOfBirth = value)
    }

    fun toggleQuestion(id: String) = edit { current ->
        val selected = if (id in current.selected) current.selected - id else current.selected + id
        preferences.saveSelectedQuestions(current.uid, selected)
        pushPref(current.uid, current.guest, FirestoreSchema.FIELD_SELECTED_QUESTIONS, selected.sorted())
        current.copy(selected = selected)
    }

    fun clearQuestions() = edit { current ->
        preferences.saveSelectedQuestions(current.uid, emptySet())
        pushPref(current.uid, current.guest, FirestoreSchema.FIELD_SELECTED_QUESTIONS, emptyList<String>())
        current.copy(selected = emptySet())
    }

    private fun sessionState(account: Account): SessionState {
        val guest = account.uid == GUEST_UID
        return SessionState(
            uid = account.uid,
            guest = guest,
            // Guests use the name entered in settings.
            name = if (guest) preferences.name(account.uid) else account.displayName,
            dateOfBirth = if (guest) preferences.dateOfBirth(account.uid) else account.birthDate,
            scale = preferences.textScale(account.uid),
            language = preferences.language(account.uid),
            email = account.email,
            selected = preferences.selectedQuestions(account.uid),
            cloudAiEnabled = preferences.cloudAiEnabled(account.uid),
        )
    }
}
