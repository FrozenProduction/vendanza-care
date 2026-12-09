package pt.upca.vendanzacare.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.dados.bd.ArranqueDados
import pt.upca.vendanzacare.dominio.Contacto
import pt.upca.vendanzacare.dominio.EstadoUi
import pt.upca.vendanzacare.dominio.repositorios.ContactoRepositorio
import pt.upca.vendanzacare.ui.TextosPT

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
    private val auth: AuthRepository,
) : ViewModel() {

    private val _estado = MutableStateFlow<EstadoUi<List<Contacto>>>(EstadoUi.Carregando)
    val estado: StateFlow<EstadoUi<List<Contacto>>> = _estado.asStateFlow()

    private val _aviso = MutableStateFlow<String?>(null)
    val aviso: StateFlow<String?> = _aviso.asStateFlow()

    init {
        viewModelScope.launch {
            auth.conta.map { it.uid }.distinctUntilChanged().collectLatest { uid ->
                _estado.value = EstadoUi.Carregando
                runCatching { arranque.garantirMigracao(uid) }
                contactos.observar(uid)
                    .catch { _estado.value = EstadoUi.Erro(TextosPT.falhaLerContactos) }
                    .collect { _estado.value = EstadoUi.Sucesso(it) }
            }
        }
    }

    fun guardar(contacto: Contacto) {
        val uid = auth.conta.value.uid
        viewModelScope.launch {
            runCatching { contactos.guardar(uid, contacto) }
                .onFailure { _aviso.value = TextosPT.falhaGuardarContacto }
        }
    }

    fun apagar(id: String) {
        val uid = auth.conta.value.uid
        viewModelScope.launch {
            runCatching { contactos.apagar(uid, id) }
                .onFailure { _aviso.value = TextosPT.falhaApagarContacto }
        }
    }

    fun limparAviso() {
        _aviso.value = null
    }
}
