package pt.upca.vendanzacare.repositories

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.UiError

class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
) : AuthRepository {
    private fun FirebaseUser?.toAccount() = this?.let { Account(it.uid, it.email.orEmpty()) } ?: Account()
    private val currentAccount = MutableStateFlow(auth.currentUser.toAccount())
    override val account = currentAccount.asStateFlow()
    override val loginEnabled = true
    private var profileListener: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { firebase ->
            profileListener?.remove()
            val user = firebase.currentUser
            currentAccount.value = user.toAccount()
            if (user != null) {
                profileListener = firestore.collection("users").document(user.uid).addSnapshotListener { doc, error ->
                    if (auth.currentUser?.uid != user.uid) return@addSnapshotListener
                    if (error != null) {
                        currentAccount.value = currentAccount.value.copy(notice = UiError.PROFILE_READ_FAILED)
                    } else if (doc != null) {
                        currentAccount.value = user.toAccount().copy(
                            displayName = doc.getString("nomeUtilizador").orEmpty(),
                            birthDate = doc.getString("dataNascimento").orEmpty(),
                            notice = UiError.PROFILE_INCOMPLETE.takeUnless { doc.exists() },
                        )
                    }
                }
            }
        }
    }

    override fun signIn(email: String, password: String) = operation {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    override fun register(email: String, password: String, name: String, dateOfBirth: String) = operation {
        val user = auth.createUserWithEmailAndPassword(email.trim(), password).await().user
        if (user == null || user.uid != auth.currentUser?.uid) throw AccountFailure(UiError.SESSION_CHANGED)
        writeProfile(user, name, dateOfBirth)
    }

    override fun saveProfile(name: String, dateOfBirth: String) = operation {
        val user = auth.currentUser ?: throw AccountFailure(UiError.SIGN_IN_AGAIN)
        writeProfile(user, name, dateOfBirth)
    }

    private suspend fun writeProfile(user: FirebaseUser, name: String, dateOfBirth: String) {
        val profile = firestore.collection("users").document(user.uid)
        val fields = mapOf("nomeUtilizador" to name.trim(), "dataNascimento" to dateOfBirth, "email" to user.email.orEmpty())
        try {
            firestore.runTransaction { transaction ->
                if (transaction.get(profile).exists()) transaction.update(profile, fields)
                else transaction.set(profile, fields + ("createdAt" to FieldValue.serverTimestamp()))
            }.await()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            currentAccount.update { if (it.uid == user.uid) it.copy(notice = UiError.PROFILE_UNSAVED) else it }
            throw AccountFailure(UiError.PROFILE_UNSAVED)
        }
    }

    private class AccountFailure(val reason: UiError) : Exception()

    private fun operation(block: suspend () -> Unit): Flow<ResultWrapper<Unit>> = flow<ResultWrapper<Unit>> {
        emit(ResultWrapper.Loading)
        block()
        emit(ResultWrapper.Success(Unit))
    }.catch { failure ->
        val reason = when (failure) {
            is AccountFailure -> failure.reason
            is FirebaseNetworkException -> UiError.OFFLINE
            is FirebaseAuthUserCollisionException -> UiError.ACCOUNT_EXISTS
            else -> UiError.ACCOUNT_ERROR
        }
        emit(ResultWrapper.Error(reason))
    }.flowOn(Dispatchers.IO)

    override fun signOut() = auth.signOut()
}
