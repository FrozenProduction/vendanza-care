package pt.upca.vendanzacare.ui.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pt.upca.vendanzacare.dados.EspacoLocal
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.dados.auth.Conta
import pt.upca.vendanzacare.dominio.ResultWrapper
import javax.inject.Inject

/**
 * Coordinates authentication and profile updates for `EcraConta`.
 *
 * The screen observes [conta] and [resultado] (`ResultWrapper<Unit>`) and never touches [AuthRepository] directly.
 */
@HiltViewModel
class ContaViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    val conta: StateFlow<Conta> = auth.conta
    val permiteLogin: Boolean get() = auth.permiteLogin

    private val _resultado = MutableStateFlow<ResultWrapper<Unit>?>(null)
    val resultado: StateFlow<ResultWrapper<Unit>?> = _resultado.asStateFlow()

    fun eConvidado(conta: Conta): Boolean = conta.uid == EspacoLocal.CONVIDADO

    fun entrar(email: String, senha: String) {
        _resultado.value = ResultWrapper.Loading()
        auth.entrar(email, senha) { erro ->
            _resultado.value = if (erro == null) {
                ResultWrapper.Success(Unit)
            } else {
                ResultWrapper.Error(erro)
            }
        }
    }

    fun registar(email: String, senha: String, nome: String, nascimento: String) {
        _resultado.value = ResultWrapper.Loading()
        auth.registar(email, senha, nome, nascimento) { erro ->
            _resultado.value = if (erro == null) {
                ResultWrapper.Success(Unit)
            } else {
                ResultWrapper.Error(erro)
            }
        }
    }

    fun guardarPerfil(nome: String, nascimento: String) {
        _resultado.value = ResultWrapper.Loading()
        auth.guardarPerfil(nome, nascimento) { erro ->
            _resultado.value = if (erro == null) {
                ResultWrapper.Success(Unit)
            } else {
                ResultWrapper.Error(erro)
            }
        }
    }

    fun sair() {
        _resultado.value = null
        auth.sair()
    }

    fun limparResultado() {
        _resultado.value = null
    }
}
