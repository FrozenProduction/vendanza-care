package pt.upca.vendanzacare.dados.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class OfflineGuestAuthRepository : AuthRepository {
    override val conta: StateFlow<Conta> = MutableStateFlow(Conta())
    override val permiteLogin = false
    private val aviso = "As contas estão indisponíveis nesta instalação. Pode usar a aplicação como convidado."
    override fun entrar(email: String, senha: String, resultado: (String?) -> Unit) = resultado(aviso)
    override fun registar(email: String, senha: String, nome: String, nascimento: String, resultado: (String?) -> Unit) = resultado(aviso)
    override fun guardarPerfil(nome: String, nascimento: String, resultado: (String?) -> Unit) = resultado(aviso)
    override fun sair() = Unit
}
