package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.UiError

class OfflineGuestAuthRepository : AuthRepository {
    override val account = MutableStateFlow(Account()).asStateFlow()
    override val loginEnabled = false

    private fun unavailable() = flowOf(ResultWrapper.Error(UiError.ACCOUNTS_UNAVAILABLE))
    override fun signIn(email: String, password: String) = unavailable()
    override fun register(email: String, password: String, name: String, dateOfBirth: String) = unavailable()
    override fun saveProfile(name: String, dateOfBirth: String) = unavailable()
    override fun signOut() = Unit
}
