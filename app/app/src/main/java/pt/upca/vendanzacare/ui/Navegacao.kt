package pt.upca.vendanzacare.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.dados.Conteudo
import pt.upca.vendanzacare.dados.Fotos
import pt.upca.vendanzacare.dominio.EstadoUi
import pt.upca.vendanzacare.dominio.Medicamento
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.lembretes.Lembretes
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.componentes.LocalFotos
import pt.upca.vendanzacare.ui.ecras.EcraConta
import pt.upca.vendanzacare.ui.ecras.EcraContactos
import pt.upca.vendanzacare.ui.ecras.EcraDefinicoes
import pt.upca.vendanzacare.ui.ecras.EcraInicio
import pt.upca.vendanzacare.ui.ecras.EcraMedicacao
import pt.upca.vendanzacare.ui.ecras.EcraMedicamento
import pt.upca.vendanzacare.ui.ecras.EcraModulo
import pt.upca.vendanzacare.ui.ecras.EcraModulos
import pt.upca.vendanzacare.ui.ecras.EcraPerguntas
import pt.upca.vendanzacare.ui.tema.AzulVendanza
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TemaVendanzaCare
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.TomAzul
import pt.upca.vendanzacare.ui.vm.ContactosViewModel
import pt.upca.vendanzacare.ui.vm.MedicacaoViewModel
import pt.upca.vendanzacare.ui.vm.SessaoViewModel

/**
 * Every screen the app has. The objects double as routes, so a typo is a compile error, not a blank screen.
 * `companion object` reads them lazily on purpose: a `val base = listOf(Inicio.rota, …)` would initialise
 * before the objects exist and crash with `ExceptionInInitializerError` on first navigation.
 */
sealed class Ecra(val rota: String) {
    data object Conta : Ecra("conta")
    data object Inicio : Ecra("inicio")
    data object Guias : Ecra("guias")
    data object Medicacao : Ecra("medicacao")
    data object Definicoes : Ecra("definicoes")
    data object Perguntas : Ecra("perguntas")
    data object Contactos : Ecra("contactos")

    data object Modulo : Ecra("modulo/{id}") {
        fun caminho(id: String) = "modulo/$id"
    }

    data object Medicamento : Ecra("medicamento/{id}") {
        fun caminho(id: String) = "medicamento/$id"
    }

    companion object {
        val base: List<String> by lazy {
            listOf(Inicio.rota, Guias.rota, Medicacao.rota, Definicoes.rota)
        }
    }
}

private const val ENTRAR_MS = 180
private const val SAIR_MS = 120

private const val ARG_ID = "id"
private const val NOVO = "novo"

/**
 * The root of the tree.
 *
 * State lives in three `@HiltViewModel`s: [SessaoViewModel] (who is using the phone and their settings),
 * [MedicacaoViewModel] (the medicine list and today's doses) and [ContactosViewModel] (emergency numbers). The
 * composables collect `StateFlow`s; nothing here reads `SharedPreferences` or a JSON blob by hand.
 */
@Composable
fun AppVendanzaCare() {
    val sessao: SessaoViewModel = hiltViewModel()
    val estado by sessao.estado.collectAsStateWithLifecycle()
    val conta by sessao.conta.collectAsStateWithLifecycle()

    // A different person is a different tree: every remembered local state, every ViewModel-scoped list, resets.
    key(estado.uid) {
        AppDaPessoa(sessao, estado, conta)
    }
}

@Composable
private fun AppDaPessoa(
    sessao: SessaoViewModel,
    estado: SessaoViewModel.EstadoSessao,
    conta: pt.upca.vendanzacare.dados.auth.Conta,
) {
    val contexto = LocalContext.current
    val uid = estado.uid
    val fotos = remember(uid) { Fotos(uid) }
    val leitor = rememberLeitor()
    val conteudos = remember { Conteudo.ler(contexto) }

    val medicacao: MedicacaoViewModel = hiltViewModel()
    val contactosVm: ContactosViewModel = hiltViewModel()
    val medicacaoEstado by medicacao.estado.collectAsStateWithLifecycle()
    val contactosEstado by contactosVm.estado.collectAsStateWithLifecycle()

    val dados = (medicacaoEstado as? EstadoUi.Sucesso)?.dados?.takeIf { it.uid == uid }
    val medicamentos = dados?.lista.orEmpty()
    val textos = textosDe(estado.idioma)

    // Re-armed whenever the list changes, and once on launch. ArranqueReceiver covers reboots (architecture.md §10).
    LaunchedEffect(dados != null, medicamentos) {
        if (dados == null) return@LaunchedEffect
        Lembretes.reagendar(contexto, uid, medicamentos)
        // photos of deleted medicines, replaced photos and captures never saved (dados/Fotos.kt)
        withContext(Dispatchers.IO) { fotos.limpar(contexto, medicamentos.map { it.foto }) }
    }

    val pedirNotificacoes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val concedida = ContextCompat.checkSelfPermission(
                contexto,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!concedida) pedirNotificacoes.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val mensagens = remember { SnackbarHostState() }
    val erro by medicacao.erro.collectAsStateWithLifecycle()
    val aviso by contactosVm.aviso.collectAsStateWithLifecycle()
    LaunchedEffect(erro) {
        erro?.let {
            mensagens.showSnackbar(when (it) {
                TextosPT.falhaToma -> textos.falhaToma
                TextosPT.falhaApagarMed -> textos.falhaApagarMed
                else -> textos.falhaGuardarMed
            })
            medicacao.limparErro()
        }
    }
    LaunchedEffect(aviso) {
        aviso?.let {
            mensagens.showSnackbar(if (it == TextosPT.falhaApagarContacto) textos.falhaApagarContacto else textos.falhaGuardarContacto)
            contactosVm.limparAviso()
        }
    }
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val rota = entrada?.destination?.route

    LaunchedEffect(rota) { leitor.parar() }

    fun mudarSeparador(destino: String) {
        nav.navigate(destino) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    TemaVendanzaCare(escala = estado.escala) {
        CompositionLocalProvider(
            LocalFotos provides fotos,
            LocalLeitor provides leitor,
            LocalTextos provides textos,
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(mensagens) },
                bottomBar = {
                    if (rota != null && rota in Ecra.base) {
                        BarraInferior(rota = rota, textos = textos, aoMudar = { mudarSeparador(it) })
                    }
                },
            ) { margens ->
                // Navigation's default is a 700 ms cross-fade on every change, which reads as "the app is slow".
                // Tabs swap with a quick fade; screens opened on top fade in fast and let the old one go faster.
                if (medicacaoEstado is EstadoUi.Carregando || (medicacaoEstado is EstadoUi.Sucesso && dados == null)) {
                    Box(Modifier.fillMaxSize().padding(margens), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    return@Scaffold
                }
                NavHost(
                    navController = nav,
                    startDestination = Ecra.Inicio.rota,
                    modifier = Modifier.padding(margens),
                    enterTransition = { fadeIn(tween(ENTRAR_MS)) },
                    exitTransition = { fadeOut(tween(SAIR_MS)) },
                    popEnterTransition = { fadeIn(tween(ENTRAR_MS)) },
                    popExitTransition = { fadeOut(tween(SAIR_MS)) },
                ) {
                    composable(Ecra.Inicio.rota) {
                        EcraInicio(
                            medicamentos = medicamentos,
                            nome = estado.nome,
                            aoAbrirMedicacao = { mudarSeparador(Ecra.Medicacao.rota) },
                            aoAbrirPerguntas = { nav.navigate(Ecra.Perguntas.rota) },
                            aoAdicionarMedicamento = { nav.navigate(Ecra.Medicamento.caminho(NOVO)) },
                            aoAbrirContactos = { nav.navigate(Ecra.Contactos.rota) },
                            tomadas = dados?.tomadas.orEmpty(),
                            dia = dados?.dia ?: pt.upca.vendanzacare.dominio.Calendario.dia(),
                            aoMarcarToma = { dia, ids, hora, tomada ->
                                medicacao.marcarToma(dia, ids, hora, tomada)
                                if (tomada) ids.forEach { Lembretes.fecharNotificacao(contexto, it, hora) }
                            },
                        )
                    }

                    composable(Ecra.Contactos.rota) {
                        EcraContactos(
                            contactos = (contactosEstado as? EstadoUi.Sucesso)?.dados.orEmpty(),
                            aoGuardar = { contactosVm.guardar(it) },
                            aoApagar = { contactosVm.apagar(it) },
                            aoVoltar = { nav.popBackStack() },
                        )
                    }

                    composable(Ecra.Guias.rota) {
                        EcraModulos(
                            modulos = conteudos.modulos,
                            aoAbrir = { nav.navigate(Ecra.Modulo.caminho(it)) },
                        )
                    }

                    composable(Ecra.Modulo.rota) { argumentos ->
                        val id = argumentos.arguments?.getString(ARG_ID).orEmpty()
                        EcraModulo(
                            modulo = conteudos.modulo(id),
                            aoVoltar = { nav.popBackStack() },
                            aoAbrirPerguntas = { nav.navigate(Ecra.Perguntas.rota) },
                        )
                    }

                    composable(Ecra.Medicacao.rota) {
                        EcraMedicacao(
                            medicamentos = medicamentos,
                            sobreponiveis = dados?.sobreposicoes ?: Regras.sobreponiveis(medicamentos),
                            nome = estado.nome,
                            nascimento = estado.nascimento,
                            aoAdicionar = { nav.navigate(Ecra.Medicamento.caminho(NOVO)) },
                            aoAbrir = { nav.navigate(Ecra.Medicamento.caminho(it)) },
                        )
                    }

                    composable(Ecra.Medicamento.rota) { argumentos ->
                        val id = argumentos.arguments?.getString(ARG_ID).orEmpty()
                        EcraMedicamento(
                            userId = uid,
                            medicamento = if (id == NOVO) null else medicamentos.firstOrNull { it.id == id },
                            aoGuardar = { medicacao.guardar(it) },
                            aoApagar = { medicacao.apagar(it) },
                            aoVoltar = { nav.popBackStack() },
                        )
                    }

                    composable(Ecra.Perguntas.rota) {
                        EcraPerguntas(
                            perguntas = conteudos.perguntas,
                            escolhidas = estado.escolhidas,
                            aoAlternar = { id -> sessao.alternarPergunta(id) },
                            aoLimpar = { sessao.limparPerguntas() },
                            aoVoltar = { nav.popBackStack() },
                        )
                    }

                    composable(Ecra.Conta.rota) {
                        EcraConta(sessao.auth, conta) { nav.popBackStack() }
                    }

                    composable(Ecra.Definicoes.rota) {
                        EcraDefinicoes(
                            convidado = estado.convidado,
                            email = estado.email,
                            aoAbrirConta = { nav.navigate(Ecra.Conta.rota) },
                            escala = estado.escala,
                            aoMudarEscala = { sessao.guardarEscala(it) },
                            idioma = estado.idioma,
                            aoMudarIdioma = { sessao.guardarIdioma(it) },
                            nome = estado.nome,
                            aoMudarNome = { sessao.guardarNome(it) },
                            nascimento = estado.nascimento,
                            aoMudarNascimento = { sessao.guardarNascimento(it) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Four tabs, each with icon **and** word. The earlier icon-only bar saved space, but an "i" in a circle does not
 * say "Guias" to someone who has never used an app like this, and the usability literature on older adults
 * is consistent that unlabeled icons are the first thing they fail on.
 *
 * Large labels use two rows on a narrow phone so all four destinations stay visible.
 */
@Composable
private fun BarraInferior(rota: String, textos: Textos, aoMudar: (String) -> Unit) {
    val itens = listOf(
        Triple(Ecra.Inicio.rota, Icones.Inicio, textos.inicio),
        Triple(Ecra.Guias.rota, Icones.Guias, textos.guias),
        Triple(Ecra.Medicacao.rota, Icones.Comprimido, textos.medicacao),
        Triple(Ecra.Definicoes.rota, Icones.Ajustes, textos.definicoes),
    )
    val escala = LocalDensity.current.fontScale
    Surface(color = Papel) {
        Column {
            HorizontalDivider(color = Linha)
            BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding()) {
                val colunas = if (escala >= 1.6f || maxWidth < 300.dp) 2 else itens.size
                Column(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 6.dp, vertical = 4.dp)) {
                    for (linha in itens.chunked(colunas)) {
                        Row(Modifier.fillMaxWidth()) {
                            for ((destino, icone, rotulo) in linha) {
                                ItemBarra(
                                    compacto = colunas == 2,
                                    selecionado = rota == destino,
                                    icone = icone,
                                    rotulo = rotulo,
                                    aoTocar = { aoMudar(destino) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemBarra(
    compacto: Boolean,
    selecionado: Boolean,
    icone: ImageVector,
    rotulo: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cor = if (selecionado) AzulVendanza else TextoSecundario
    val fundo by animateColorAsState(if (selecionado) TomAzul.fundo else Color.Transparent, label = "fundo")
    val alvo = modifier.heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium)
        .selectable(selected = selecionado, onClick = aoTocar, role = Role.Tab)
    val legenda: @Composable () -> Unit = {
        BasicText(rotulo, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(color = cor, textAlign = TextAlign.Center,
                fontWeight = if (selecionado) FontWeight.Bold else FontWeight.SemiBold))
    }
    if (compacto) {
        Row(alvo.background(fundo).padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icone, null, tint = cor, modifier = Modifier.size(20.dp))
            legenda()
        }
    } else {
        Column(alvo.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp, 30.dp).background(fundo, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icone, null, tint = cor, modifier = Modifier.size(24.dp))
            }
            legenda()
        }
    }
}
