package pt.upca.vendanzacare.repositories

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import java.io.IOException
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
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.FirestoreSchema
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
            profileListener = null
            val user = firebase.currentUser
            currentAccount.value = user.toAccount()
            if (user != null) {
                attachProfileListener(user)
            }
        }
    }

    private fun attachProfileListener(user: FirebaseUser) {
        profileListener?.remove()
        profileListener = firestore.collection(FirestoreSchema.USERS).document(user.uid).addSnapshotListener { doc, error ->
            if (auth.currentUser?.uid != user.uid) return@addSnapshotListener
            if (error != null) {
                currentAccount.value = currentAccount.value.copy(notice = UiError.PROFILE_READ_FAILED)
            } else if (doc != null) {
                currentAccount.value = user.toAccount().copy(
                    displayName = doc.getString(FirestoreSchema.FIELD_DISPLAY_NAME).orEmpty(),
                    birthDate = doc.getString(FirestoreSchema.FIELD_BIRTH_DATE).orEmpty(),
                    notice = UiError.PROFILE_INCOMPLETE.takeUnless { doc.exists() },
                )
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

    override suspend fun deleteAccount(
        password: String,
        onDeleteData: suspend (uid: String) -> Unit,
    ): ResultWrapper<Unit> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        val email = user?.email?.takeIf { it.isNotBlank() }
        if (user == null || email == null) {
            return@withContext ResultWrapper.Error(UiError.SIGN_IN_AGAIN)
        }

        // Re-authenticate first so a wrong password or offline state never leaves half-deleted data.
        try {
            user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val reason = when (error) {
                is FirebaseAuthInvalidCredentialsException -> UiError.WRONG_PASSWORD
                is FirebaseNetworkException -> UiError.OFFLINE
                is FirebaseAuthRecentLoginRequiredException -> UiError.RECENT_LOGIN_REQUIRED
                else -> UiError.DELETE_ACCOUNT_FAILED
            }
            return@withContext ResultWrapper.Error(reason)
        }

        // Pause profile listener so deleting users/{uid} does not flash PROFILE_INCOMPLETE.
        profileListener?.remove()
        profileListener = null

        try {
            onDeleteData(user.uid)
        } catch (cancelled: CancellationException) {
            if (auth.currentUser?.uid == user.uid) attachProfileListener(user)
            throw cancelled
        } catch (error: Exception) {
            if (auth.currentUser?.uid == user.uid) attachProfileListener(user)
            val reason = when {
                error is CloudUnavailableException ||
                    error is FirebaseNetworkException ||
                    error is IOException ||
                    (error is FirebaseFirestoreException &&
                        (error.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                            error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED)) -> UiError.OFFLINE
                else -> UiError.DELETE_ACCOUNT_FAILED
            }
            return@withContext ResultWrapper.Error(reason)
        }

        try {
            user.delete().await()
        } catch (cancelled: CancellationException) {
            if (auth.currentUser?.uid == user.uid) attachProfileListener(user)
            throw cancelled
        } catch (error: Exception) {
            if (auth.currentUser?.uid == user.uid) attachProfileListener(user)
            val reason = when (error) {
                is FirebaseAuthRecentLoginRequiredException -> UiError.RECENT_LOGIN_REQUIRED
                is FirebaseNetworkException -> UiError.OFFLINE
                else -> UiError.DELETE_ACCOUNT_FAILED
            }
            return@withContext ResultWrapper.Error(reason)
        }

        ResultWrapper.Success(Unit)
    }

    private suspend fun writeProfile(user: FirebaseUser, name: String, dateOfBirth: String) {
        val profile = firestore.collection(FirestoreSchema.USERS).document(user.uid)
        val fields = mapOf(
            FirestoreSchema.FIELD_DISPLAY_NAME to name.trim(),
            FirestoreSchema.FIELD_BIRTH_DATE to dateOfBirth,
            FirestoreSchema.FIELD_EMAIL to user.email.orEmpty(),
        )
        try {
            firestore.runTransaction { transaction ->
                if (transaction.get(profile).exists()) transaction.update(profile, fields)
                else transaction.set(profile, fields + (FirestoreSchema.FIELD_CREATED_AT to FieldValue.serverTimestamp()))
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
