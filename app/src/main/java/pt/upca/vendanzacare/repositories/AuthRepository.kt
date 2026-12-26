package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import pt.upca.vendanzacare.models.Account

interface AuthRepository {
    val account: StateFlow<Account>
    val loginEnabled: Boolean
    fun signIn(email: String, password: String): Flow<ResultWrapper<Unit>>
    fun register(email: String, password: String, name: String, dateOfBirth: String): Flow<ResultWrapper<Unit>>
    fun saveProfile(name: String, dateOfBirth: String): Flow<ResultWrapper<Unit>>
    fun signOut()
}
