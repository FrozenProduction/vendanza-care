package pt.upca.vendanzacare.dados.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FirebaseAuthRepository(private val aoMudarUid: (String) -> Unit) : AuthRepository {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance().apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build()).build()
    }
    private fun basica(user: FirebaseUser?) = user?.let { Conta(it.uid, it.email.orEmpty()) } ?: Conta()
    private val estado = MutableStateFlow(basica(auth.currentUser))
    override val conta: StateFlow<Conta> = estado
    override val permiteLogin = true
    private var perfil: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { firebase ->
            perfil?.remove()
            val user = firebase.currentUser
            val anterior = estado.value.uid
            estado.value = basica(user)
            if (anterior != estado.value.uid) aoMudarUid(estado.value.uid)
            if (user != null) {
                perfil = db.collection("users").document(user.uid).addSnapshotListener { doc, erro ->
                    if (auth.currentUser?.uid != user.uid) return@addSnapshotListener
                    if (erro != null) {
                        estado.value = estado.value.copy(aviso = "Não foi possível ler o perfil.")
                    } else if (doc != null) {
                        estado.value = basica(user).copy(
                            nomeUtilizador = doc.getString("nomeUtilizador").orEmpty(),
                            dataNascimento = doc.getString("dataNascimento").orEmpty(),
                            aviso = if (doc.exists()) "" else "Complete os dados da sua conta.",
                        )
                    }
                }
            }
        }
    }

    override fun entrar(email: String, senha: String, resultado: (String?) -> Unit) {
        auth.signInWithEmailAndPassword(email.trim(), senha)
            .addOnCompleteListener { resultado(it.exception?.let(::mensagem)) }
    }

    override fun registar(email: String, senha: String, nome: String, nascimento: String, resultado: (String?) -> Unit) {
        auth.createUserWithEmailAndPassword(email.trim(), senha).addOnCompleteListener { tarefa ->
            val erro = tarefa.exception
            if (erro != null) resultado(mensagem(erro))
            else {
                val nova = tarefa.result?.user
                if (nova == null || nova.uid != auth.currentUser?.uid) resultado("A sessão mudou. Abra a sua conta.")
                else escreverPerfil(nova, nome, nascimento, resultado)
            }
        }
    }

    override fun guardarPerfil(nome: String, nascimento: String, resultado: (String?) -> Unit) {
        val user = auth.currentUser ?: return resultado("Entre novamente na sua conta.")
        escreverPerfil(user, nome, nascimento, resultado)
    }

    private fun escreverPerfil(user: FirebaseUser, nome: String, nascimento: String, resultado: (String?) -> Unit) {
        val ref = db.collection("users").document(user.uid)
        // Preserves the original timestamp, including after a partially completed registration.
        db.runTransaction { transacao ->
            val doc = transacao.get(ref)
            val dados = mapOf("nomeUtilizador" to nome.trim(), "dataNascimento" to nascimento,
                "email" to user.email.orEmpty())
            if (doc.exists()) transacao.update(ref, dados)
            else transacao.set(ref, dados + ("createdAt" to FieldValue.serverTimestamp()))
        }.addOnCompleteListener { tarefa ->
            val aviso = if (tarefa.isSuccessful) null else "O perfil ficou por guardar. Verifique a ligação e tente novamente na Conta."
            if (aviso != null && auth.currentUser?.uid == user.uid) estado.value = estado.value.copy(aviso = aviso)
            resultado(aviso)
        }
    }

    override fun sair() = auth.signOut()

    private fun mensagem(erro: Exception) = when (erro) {
        is FirebaseNetworkException -> "Sem ligação. Tente novamente ou continue como convidado."
        is FirebaseAuthUserCollisionException -> "Este e-mail já tem conta. Escolha Entrar."
        else -> "Não foi possível entrar ou criar a conta. Verifique o e-mail e a palavra-passe."
    }
}
