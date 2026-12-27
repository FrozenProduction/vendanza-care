package pt.upca.vendanzacare.ui.contacts

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.ContactPickerReader
import pt.upca.vendanzacare.repositories.ContactRepository
import pt.upca.vendanzacare.repositories.ResultWrapper

@HiltViewModel
class ContactsViewModel internal constructor(
    private val picker: ContactPickerReader,
    private val contacts: ContactRepository,
    private val auth: AuthRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    @Inject
    constructor(
        picker: ContactPickerReader,
        contacts: ContactRepository,
        auth: AuthRepository,
    ) : this(picker, contacts, auth, Dispatchers.IO)

    data class UiState(val uid: String, val contacts: List<Contact>)

    private val _state = MutableStateFlow<ResultWrapper<UiState>>(ResultWrapper.Loading)
    val state: StateFlow<ResultWrapper<UiState>> = _state.asStateFlow()

    private val _notice = MutableStateFlow<UiError?>(null)
    val notice: StateFlow<UiError?> = _notice.asStateFlow()

    init {
        viewModelScope.launch {
            auth.account.map { it.uid }.distinctUntilChanged().collectLatest { uid ->
                _state.value = ResultWrapper.Loading
                contacts.observe(uid)
                    .catch { _state.value = ResultWrapper.Error(UiError.CONTACT_READ_FAILED) }
                    .collect { _state.value = ResultWrapper.Success(UiState(uid, it)) }
            }
        }
    }

    suspend fun readPickedContact(uri: Uri): Pair<String, String>? =
        withContext(ioDispatcher) { picker.read(uri) }

    fun save(contact: Contact) {
        val uid = auth.account.value.uid
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) { contacts.save(uid, contact) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _notice.value = UiError.CONTACT_SAVE_FAILED
            }
        }
    }

    fun delete(id: String) {
        val uid = auth.account.value.uid
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) { contacts.delete(uid, id) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _notice.value = UiError.CONTACT_DELETE_FAILED
            }
        }
    }

    fun clearNotice() {
        _notice.value = null
    }
}
