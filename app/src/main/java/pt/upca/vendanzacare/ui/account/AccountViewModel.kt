package pt.upca.vendanzacare.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.repositories.AccountDataManager
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.ResultWrapper

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val accountData: AccountDataManager,
) : ViewModel() {
    val account = auth.account
    val loginEnabled = auth.loginEnabled

    private val _result = MutableStateFlow<ResultWrapper<Unit>?>(null)
    val result: StateFlow<ResultWrapper<Unit>?> = _result.asStateFlow()

    private val _deleteDataState = MutableStateFlow<ResultWrapper<Unit>?>(null)
    val deleteDataState: StateFlow<ResultWrapper<Unit>?> = _deleteDataState.asStateFlow()

    private val _deleteAccountState = MutableStateFlow<ResultWrapper<Unit>?>(null)
    val deleteAccountState: StateFlow<ResultWrapper<Unit>?> = _deleteAccountState.asStateFlow()

    private var operation: Job? = null
    private var deleteDataJob: Job? = null
    private var deleteAccountJob: Job? = null

    fun signIn(email: String, password: String) = submit(auth.signIn(email, password))
    fun register(email: String, password: String, name: String, dateOfBirth: String) =
        submit(auth.register(email, password, name, dateOfBirth))
    fun saveProfile(name: String, dateOfBirth: String) = submit(auth.saveProfile(name, dateOfBirth))

    private fun submit(request: Flow<ResultWrapper<Unit>>) {
        operation?.cancel()
        operation = viewModelScope.launch { request.collect { _result.value = it } }
    }

    fun deleteAllData() {
        val uid = auth.account.value.uid
        if (_deleteDataState.value is ResultWrapper.Loading || _deleteAccountState.value is ResultWrapper.Loading) return
        deleteDataJob?.cancel()
        _deleteDataState.value = ResultWrapper.Loading
        deleteDataJob = viewModelScope.launch {
            _deleteDataState.value = accountData.deleteAllAccountData(uid)
        }
    }

    fun deleteAccount(password: String) {
        if (_deleteAccountState.value is ResultWrapper.Loading || _deleteDataState.value is ResultWrapper.Loading) return
        deleteAccountJob?.cancel()
        _deleteAccountState.value = ResultWrapper.Loading
        deleteAccountJob = viewModelScope.launch {
            _deleteAccountState.value = accountData.deleteAccount(password)
        }
    }

    fun clearDeleteDataState() {
        if (_deleteDataState.value !is ResultWrapper.Loading) {
            _deleteDataState.value = null
        }
    }

    fun clearDeleteAccountState() {
        if (_deleteAccountState.value !is ResultWrapper.Loading) {
            _deleteAccountState.value = null
        }
    }

    fun signOut() {
        clearResult()
        clearDeleteDataState()
        clearDeleteAccountState()
        auth.signOut()
    }

    fun clearResult() {
        operation?.cancel()
        _result.value = null
    }
}
