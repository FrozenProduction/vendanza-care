package pt.upca.vendanzacare.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.dados.bd.ArranqueDados
import pt.upca.vendanzacare.dominio.Contacto
import pt.upca.vendanzacare.dominio.EstadoUi
import pt.upca.vendanzacare.dominio.repositorios.ContactoRepositorio
import javax.inject.Inject

/**
 * The emergency contacts screen.
 *
 * Saving is a write to Room; the screen is not updated by hand. The list below comes from the same table, so
 * the new row appears because the database changed, not because this ViewModel remembered to copy it.
 */
@HiltViewModel
class ContactosViewModel @Inject constructor(
    private val contactos: ContactoRepositorio,
    private val arranque: ArranqueDados,
    auth: AuthRepository,
) : ViewModel() {

    private val _estado = MutableStateFlow<EstadoUi<List<Contacto>>>(EstadoUi.Carregando)
    val estado: StateFlow<EstadoUi<List<Contacto>>> = _estado.asStateFlow()

    private val _aviso = MutableStateFlow<String?>(null)
    val aviso: StateFlow<String?> = _aviso.asStateFlow()

    private var uid: String = auth.conta.value.uid

    init {
        observar()
        viewModelScope.launch {
            auth.conta.collect { conta ->
                if (conta.uid == uid) return@collect
                uid = conta.uid
                observar()
            }
        }
    }

    private fun observar() {
        viewModelScope.launch {
            runCatching { arranque.garantirMigracao(uid) }
            contactos.observar(uid)
                .catch { e -> _estado.value = EstadoUi.Erro(e.message ?: "Não foi possível ler os contactos.") }
                .collect { lista -> _estado.value = EstadoUi.Sucesso(lista) }
        }
    }

    fun guardar(contacto: Contacto) {
        viewModelScope.launch {
            runCatching { contactos.guardar(uid, contacto) }
                .onFailure { _aviso.value = "Não foi possível guardar o contacto." }
        }
    }

    fun apagar(id: String) {
        viewModelScope.launch {
            runCatching { contactos.apagar(uid, id) }
                .onFailure { _aviso.value = "Não foi possível apagar o contacto." }
        }
    }

    fun limparAviso() {
        _aviso.value = null
    }
}
