package pt.upca.vendanzacare.ui.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pt.upca.vendanzacare.dominio.Modulo
import pt.upca.vendanzacare.dominio.Pergunta
import pt.upca.vendanzacare.dominio.repositorios.ConteudoRepositorio
import javax.inject.Inject

/**
 * Exposes the bundled educational guides and consultation questions via [ConteudoRepositorio].
 *
 * Replaces direct `Conteudo.ler(context)` calls in the Compose navigation tree.
 */
@HiltViewModel
class GuiasViewModel @Inject constructor(
    private val conteudo: ConteudoRepositorio,
) : ViewModel() {

    data class Estado(
        val modulos: List<Modulo> = emptyList(),
        val perguntas: List<Pergunta> = emptyList(),
    )

    private val _estado = MutableStateFlow(
        Estado(
            modulos = conteudo.modulos(),
            perguntas = conteudo.perguntas(),
        ),
    )
    val estado: StateFlow<Estado> = _estado.asStateFlow()

    fun modulo(id: String): Modulo? = conteudo.modulo(id)
}
