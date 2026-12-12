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
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.PhotoRepository
import pt.upca.vendanzacare.repositories.PreferencesRepository
import pt.upca.vendanzacare.repositories.ResultWrapper

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val photos: PhotoRepository.Factory,
    private val auth: AuthRepository,
    private val preferences: PreferencesRepository,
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
    }

    fun photosFor(userId: String) = photos.forUser(userId)

    private inline fun edit(update: (SessionState) -> SessionState) {
        val current = (_state.value as? ResultWrapper.Success)?.data ?: return
        if (current.uid == auth.account.value.uid) _state.value = ResultWrapper.Success(update(current))
    }

    fun saveScale(value: Float) = edit { current ->
        preferences.saveTextScale(current.uid, value)
        current.copy(scale = value)
    }

    fun saveLanguage(value: String) = edit { current ->
        preferences.saveLanguage(current.uid, value)
        current.copy(language = value)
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
        current.copy(selected = selected)
    }

    fun clearQuestions() = edit { current ->
        preferences.saveSelectedQuestions(current.uid, emptySet())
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
        )
    }
}
