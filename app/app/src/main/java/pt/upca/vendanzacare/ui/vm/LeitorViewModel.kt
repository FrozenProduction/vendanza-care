package pt.upca.vendanzacare.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.di.IaModulo.LeitorOcr
import pt.upca.vendanzacare.dominio.DicionarioMarcas
import pt.upca.vendanzacare.dominio.EstadoUi
import pt.upca.vendanzacare.dominio.Extracao
import pt.upca.vendanzacare.dominio.ExtratorMedicamento
import pt.upca.vendanzacare.dominio.LinhaOcr
import javax.inject.Inject

/**
 * Reading a medicine box from a photo.
 *
 * OCR is ML Kit on the device: the image goes to the bundled Latin model and nothing is uploaded. The call is
 * blocking, so it runs on `Dispatchers.IO`. The three safety rules live in [ExtratorMedicamento] (pure Kotlin,
 * covered by the JVM tests); this class only moves the bytes off the main thread and turns a failure into a
 * message the person can act on.
 *
 * When every rule declines, the extraction is empty rather than guessed: the form stays blank and the person
 * types the name. An empty field is a safe field; a wrong medicine name is not.
 */
@HiltViewModel
class LeitorViewModel @Inject constructor(
    private val leitor: LeitorOcr,
    private val dicionario: DicionarioMarcas,
    auth: AuthRepository,
) : ViewModel() {

    /** What the detail form shows after a reading. */
    data class Leitura(
        val linhas: List<LinhaOcr>,
        val extracao: Extracao,
        /** True when the safety rules found nothing usable and the person must type it. */
        val vazia: Boolean,
    )

    private val _estado = MutableStateFlow<EstadoUi<Leitura>?>(null)
    val estado: StateFlow<EstadoUi<Leitura>?> = _estado.asStateFlow()

    private var uid: String = auth.conta.value.uid

    init {
        viewModelScope.launch {
            auth.conta.collect { conta -> uid = conta.uid }
        }
    }

    fun ler(foto: android.net.Uri) {
        _estado.value = EstadoUi.Carregando
        viewModelScope.launch {
            val resultado = withContext(Dispatchers.IO) {
                runCatching {
                    val linhas = leitor.ler(foto)
                    linhas to ExtratorMedicamento(dicionario.entradas).extrair(linhas)
                }
            }
            _estado.value = resultado.fold(
                onSuccess = { (linhas, extracao) ->
                    EstadoUi.Sucesso(
                        Leitura(
                            linhas = linhas,
                            extracao = extracao,
                            vazia = extracao.marca.texto.isBlank(),
                        ),
                    )
                },
                onFailure = {
                    EstadoUi.Erro("Não foi possível ler a fotografia. Tente outra vez com mais luz.")
                },
            )
        }
    }

    fun limpar() {
        _estado.value = null
    }
}
