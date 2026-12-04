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
import pt.upca.vendanzacare.dados.auth.Conta
import pt.upca.vendanzacare.dados.bd.ArranqueDados
import pt.upca.vendanzacare.dominio.Calendario
import pt.upca.vendanzacare.dominio.EstadoUi
import pt.upca.vendanzacare.dominio.Medicamento
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.dominio.Sobreposicao
import pt.upca.vendanzacare.dominio.repositorios.MedicamentoRepositorio
import pt.upca.vendanzacare.dominio.repositorios.TomaRepositorio
import javax.inject.Inject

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
    auth: AuthRepository,
) : ViewModel() {

    /** Everything the medication, home and detail screens read. */
    data class Estado(
        val lista: List<Medicamento> = emptyList(),
        /** Doses marked taken today, as `Regras.chaveToma` keys. */
        val tomadas: Set<String> = emptySet(),
        val sobreposicoes: List<Sobreposicao> = emptyList(),
        val dia: String = Calendario.dia(),
    )

    private val _estado = MutableStateFlow<EstadoUi<Estado>>(EstadoUi.Carregando)
    val estado: StateFlow<EstadoUi<Estado>> = _estado.asStateFlow()

    private val _erro = MutableStateFlow<String?>(null)
    val erro: StateFlow<String?> = _erro.asStateFlow()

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
        val usuario = uid
        val dia = Calendario.dia()
        viewModelScope.launch {
            // Before the first read: import anything the app stored before Room. Idempotent and cheap after
            // the first run, and it is what stops an update from showing an empty list (dados/bd/ArranqueDados).
            runCatching { arranque.garantirMigracao(usuario) }
            medicamentos.observar(usuario)
                .catch { e ->
                    _estado.value = EstadoUi.Erro(e.message ?: "Não foi possível ler a medicação.")
                }
                .collect { lista ->
                    val movimento = _estado.value
                    _estado.value = EstadoUi.Sucesso(
                        Estado(
                            lista = lista,
                            tomadas = (movimento as? EstadoUi.Sucesso)?.dados?.tomadas.orEmpty(),
                            // pure rule from dominio/: two entries sharing an active ingredient
                            sobreposicoes = Regras.sobreponiveis(lista),
                            dia = dia,
                        ),
                    )
                }
        }
        viewModelScope.launch {
            tomas.observar(usuario, dia)
                .catch { /* a failed read leaves yesterday's ticks; the list still renders */ }
                .collect { marcadas ->
                    val atual = (_estado.value as? EstadoUi.Sucesso)?.dados ?: return@collect
                    _estado.value = EstadoUi.Sucesso(atual.copy(tomadas = marcadas))
                }
        }
    }

    /** Marks or unmarks one dose, for a "Já tomei" tap on the home screen. */
    fun marcarToma(dia: String, ids: List<String>, hora: Int, tomada: Boolean) {
        viewModelScope.launch {
            runCatching { tomas.marcar(uid, dia, ids.map { Regras.chaveToma(it, hora) }, tomada) }
                .onFailure { _erro.value = "Não foi possível guardar a toma." }
        }
    }

    /** Saves a medicine. The list republishes from Room; nothing is copied back by hand. */
    fun guardar(medicamento: Medicamento) {
        viewModelScope.launch {
            runCatching { medicamentos.guardar(uid, medicamento) }
                .onFailure { _erro.value = "Não foi possível guardar o medicamento." }
        }
    }

    fun apagar(id: String) {
        viewModelScope.launch {
            runCatching { medicamentos.apagar(uid, id) }
                .onFailure { _erro.value = "Não foi possível apagar o medicamento." }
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
