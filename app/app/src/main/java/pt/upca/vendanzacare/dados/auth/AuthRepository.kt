package pt.upca.vendanzacare.dados.auth

import android.content.Context
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.StateFlow
import pt.upca.vendanzacare.dados.EspacoLocal

data class Conta(
    val uid: String = EspacoLocal.CONVIDADO,
    val email: String = "",
    val nomeUtilizador: String = "",
    val dataNascimento: String = "",
    val aviso: String = "",
)

interface AuthRepository {
    val conta: StateFlow<Conta>
    val permiteLogin: Boolean
    fun entrar(email: String, senha: String, resultado: (String?) -> Unit)
    fun registar(email: String, senha: String, nome: String, nascimento: String, resultado: (String?) -> Unit)
    fun guardarPerfil(nome: String, nascimento: String, resultado: (String?) -> Unit)
    fun sair()

    companion object {
        @Volatile private var instancia: AuthRepository? = null

        fun obter(context: Context): AuthRepository = instancia ?: synchronized(this) {
            val app = context.applicationContext
            instancia ?: (if (FirebaseApp.getApps(app).any { it.name == FirebaseApp.DEFAULT_APP_NAME })
                FirebaseAuthRepository { uid ->
                    // signing in or out changes whose medicines are on screen: the alarms must follow
                    pt.upca.vendanzacare.lembretes.Lembretes.reagendar(
                        app, uid, pt.upca.vendanzacare.dados.AcessoDireto.medicamentos(app, uid),
                    )
                } else OfflineGuestAuthRepository()).also { instancia = it }
        }
    }
}
