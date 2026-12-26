package pt.upca.vendanzacare.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.ResultWrapper

@HiltViewModel
class AccountViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    val account = auth.account
    val loginEnabled = auth.loginEnabled
    private val _result = MutableStateFlow<ResultWrapper<Unit>?>(null)
    val result = _result.asStateFlow()
    private var operation: Job? = null

    fun signIn(email: String, password: String) = submit(auth.signIn(email, password))
    fun register(email: String, password: String, name: String, dateOfBirth: String) =
        submit(auth.register(email, password, name, dateOfBirth))
    fun saveProfile(name: String, dateOfBirth: String) = submit(auth.saveProfile(name, dateOfBirth))

    private fun submit(request: Flow<ResultWrapper<Unit>>) {
        operation?.cancel()
        operation = viewModelScope.launch { request.collect { _result.value = it } }
    }

    fun signOut() {
        clearResult()
        auth.signOut()
    }

    fun clearResult() {
        operation?.cancel()
        _result.value = null
    }
}
