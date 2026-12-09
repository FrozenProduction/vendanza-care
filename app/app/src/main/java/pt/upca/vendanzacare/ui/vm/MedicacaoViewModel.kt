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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.dados.bd.ArranqueDados
import pt.upca.vendanzacare.dominio.Calendario
import pt.upca.vendanzacare.dominio.EstadoUi
import pt.upca.vendanzacare.dominio.Medicamento
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.dominio.Sobreposicao
import pt.upca.vendanzacare.dominio.repositorios.MedicamentoRepositorio
import pt.upca.vendanzacare.dominio.repositorios.TomaRepositorio
import pt.upca.vendanzacare.ui.TextosPT

/**
 * The medicine list and today's doses, as one screen's state.
 *
 * The list is a `Flow` from Room, so a medicine added on another screen appears here without a manual reload:
 * the ViewModel collects once and republishes. `EstadoUi` wraps it so the screen can tell "still loading" from
 * "you have no medicines yet", which are the same empty list otherwise.
 */
@HiltViewModel
class MedicacaoViewModel @Inject constructor(
    private val medicamentos: MedicamentoRepositorio,
    private val tomas: TomaRepositorio,
    private val arranque: ArranqueDados,
    private val auth: AuthRepository,
) : ViewModel() {

    /** Everything the medication, home and detail screens read. */
    data class Estado(
        val lista: List<Medicamento> = emptyList(),
        /** Doses marked taken today, as `Regras.chaveToma` keys. */
        val tomadas: Set<String> = emptySet(),
        val sobreposicoes: List<Sobreposicao> = emptyList(),
        val dia: String = Calendario.dia(),
        val uid: String = "",
    )

    private val _estado = MutableStateFlow<EstadoUi<Estado>>(EstadoUi.Carregando)
    val estado: StateFlow<EstadoUi<Estado>> = _estado.asStateFlow()

    private val _erro = MutableStateFlow<String?>(null)
    val erro: StateFlow<String?> = _erro.asStateFlow()

    init {
        viewModelScope.launch {
            auth.conta.map { it.uid }.distinctUntilChanged().collectLatest { uid ->
                _estado.value = EstadoUi.Carregando
                runCatching { arranque.garantirMigracao(uid) }
                val dia = Calendario.dia()
                combine(medicamentos.observar(uid), tomas.observar(uid, dia)) { lista, tomadas ->
                    Estado(lista, tomadas, Regras.sobreponiveis(lista), dia, uid)
                }.catch { _estado.value = EstadoUi.Erro(TextosPT.falhaLerMed) }
                    .collect { _estado.value = EstadoUi.Sucesso(it) }
            }
        }
    }

    /** Marks or unmarks one dose, for a "Já tomei" tap on the home screen. */
    fun marcarToma(dia: String, ids: List<String>, hora: Int, tomada: Boolean) {
        val uid = auth.conta.value.uid
        viewModelScope.launch {
            runCatching { tomas.marcar(uid, dia, ids.map { Regras.chaveToma(it, hora) }, tomada) }
                .onFailure { _erro.value = TextosPT.falhaToma }
        }
    }

    /** Saves a medicine. The list republishes from Room; nothing is copied back by hand. */
    fun guardar(medicamento: Medicamento) {
        val uid = auth.conta.value.uid
        viewModelScope.launch {
            runCatching { medicamentos.guardar(uid, medicamento) }
                .onFailure { _erro.value = TextosPT.falhaGuardarMed }
        }
    }

    fun apagar(id: String) {
        val uid = auth.conta.value.uid
        viewModelScope.launch {
            runCatching { medicamentos.apagar(uid, id) }
                .onFailure { _erro.value = TextosPT.falhaApagarMed }
        }
    }

    /** Doses marked today, read synchronously from the last published state. */
    fun tomadasHoje(): Set<String> = (_estado.value as? EstadoUi.Sucesso)?.dados?.tomadas.orEmpty()

    /** Kept for the screens that hold the whole list and need one entry. */
    fun porId(id: String): Medicamento? = (_estado.value as? EstadoUi.Sucesso)?.dados?.lista?.firstOrNull { it.id == id }

    fun limparErro() {
        _erro.value = null
    }
}
