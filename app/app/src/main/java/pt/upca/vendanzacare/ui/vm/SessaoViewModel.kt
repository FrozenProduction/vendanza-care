package pt.upca.vendanzacare.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.dados.EspacoLocal
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.dados.auth.Conta
import pt.upca.vendanzacare.dominio.repositorios.PreferenciasRepositorio

/**
 * Who is using the phone, and the handful of settings that follow from it.
 *
 * This is the one ViewModel the whole tree shares: the account (guest or signed in), the text scale, the
 * language, the name shown on the home screen and the questions the person chose to ask. Every screen that
 * needs them collects from here instead of reading `SharedPreferences` itself, which is what makes a change of
 * account a single state transition rather than a rebuild of the tree.
 */
@HiltViewModel
class SessaoViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val preferencias: PreferenciasRepositorio,
) : ViewModel() {

    /** What the interface needs about the person currently using the app. */
    data class EstadoSessao(
        val uid: String,
        val convidado: Boolean,
        val nome: String,
        val nascimento: String,
        val escala: Float,
        val idioma: String,
        val permiteLogin: Boolean,
        val aviso: String,
        val email: String = "",
        val escolhidas: Set<String> = emptySet(),
    )

    private val _estado = MutableStateFlow(estadoDaConta(auth.conta.value))
    val estado: StateFlow<EstadoSessao> = _estado.asStateFlow()

    /** The raw account, for the account screen, which needs the e-mail too. */
    val conta: StateFlow<Conta> = auth.conta

    init {
        // The auth repository owns the source of truth; this mirrors it into the UI state and re-reads the
        // per-person preferences whenever the account changes, because they are scoped by uid.
        viewModelScope.launch {
            auth.conta.collect { conta -> _estado.value = estadoDaConta(conta) }
        }
    }

    fun guardarEscala(valor: Float) {
        preferencias.guardarEscalaTexto(_estado.value.uid, valor)
        _estado.update { it.copy(escala = valor) }
    }

    fun guardarIdioma(valor: String) {
        preferencias.guardarIdioma(_estado.value.uid, valor)
        _estado.update { it.copy(idioma = valor) }
    }

    fun guardarNome(valor: String) {
        preferencias.guardarNome(_estado.value.uid, valor)
        _estado.update { it.copy(nome = valor) }
    }

    fun guardarNascimento(valor: String) {
        preferencias.guardarNascimento(_estado.value.uid, valor)
        _estado.update { it.copy(nascimento = valor) }
    }

    /** Adds or removes one of the questions the person wants to ask the app. */
    fun alternarPergunta(id: String) {
        val atuais = _estado.value.escolhidas
        val novas = if (id in atuais) atuais - id else atuais + id
        preferencias.guardarPerguntasEscolhidas(_estado.value.uid, novas)
        _estado.update { it.copy(escolhidas = novas) }
    }

    fun limparPerguntas() {
        preferencias.guardarPerguntasEscolhidas(_estado.value.uid, emptySet())
        _estado.update { it.copy(escolhidas = emptySet()) }
    }

    private fun estadoDaConta(conta: Conta): EstadoSessao {
        val convidado = conta.uid == EspacoLocal.CONVIDADO
        return EstadoSessao(
            uid = conta.uid,
            convidado = convidado,
            // a signed-in account shows the profile name; the guest shows what they typed in Definições
            nome = if (convidado) preferencias.nome(conta.uid) else conta.nomeUtilizador,
            nascimento = if (convidado) preferencias.nascimento(conta.uid) else conta.dataNascimento,
            escala = preferencias.escalaTexto(conta.uid),
            idioma = preferencias.idioma(conta.uid),
            permiteLogin = auth.permiteLogin,
            aviso = conta.aviso,
            email = conta.email,
            escolhidas = preferencias.perguntasEscolhidas(conta.uid),
        )
    }
}
