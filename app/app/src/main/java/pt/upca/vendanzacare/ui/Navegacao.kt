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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.dados.auth.Conta
import pt.upca.vendanzacare.dados.EspacoLocal
import pt.upca.vendanzacare.ui.ecras.EcraConta
import pt.upca.vendanzacare.ui.tema.textoGrande
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.dados.Conteudo
import pt.upca.vendanzacare.dados.ContactosStore
import pt.upca.vendanzacare.dados.Fotos
import pt.upca.vendanzacare.dados.MedicacaoStore
import pt.upca.vendanzacare.dados.Preferencias
import pt.upca.vendanzacare.dominio.Medicamento
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.lembretes.Lembretes
import pt.upca.vendanzacare.ui.ecras.EcraContactos
import pt.upca.vendanzacare.ui.ecras.EcraDefinicoes
import pt.upca.vendanzacare.ui.ecras.EcraInicio
import pt.upca.vendanzacare.ui.ecras.EcraMedicacao
import pt.upca.vendanzacare.ui.ecras.EcraMedicamento
import pt.upca.vendanzacare.ui.ecras.EcraModulo
import pt.upca.vendanzacare.ui.ecras.EcraModulos
import pt.upca.vendanzacare.ui.ecras.EcraPerguntas
import pt.upca.vendanzacare.ui.componentes.LocalFotos
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.tema.AzulVendanza
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TemaVendanzaCare
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.TomAzul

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

@Composable
fun AppVendanzaCare() {
    val contexto = LocalContext.current
    val auth = remember { AuthRepository.obter(contexto) }
    val conta by auth.conta.collectAsState()
    key(conta.uid) { AppDaPessoa(auth, conta) }
}

@Composable
private fun AppDaPessoa(auth: AuthRepository, conta: Conta) {
    val contexto = LocalContext.current
    val uid = conta.uid
    val fotos = remember(uid) { Fotos(uid) }
    val convidado = uid == EspacoLocal.CONVIDADO
    val leitor = rememberLeitor()
    val prefs = remember { Preferencias(contexto, uid) }
    val store = remember { MedicacaoStore(contexto, uid) }
    val agenda = remember { ContactosStore(contexto, uid) }
    val tomas = rememberTomas(uid)
    val conteudos = remember { Conteudo.ler(contexto) }

    var escala by remember { mutableStateOf(prefs.escalaTexto) }
    var idioma by remember { mutableStateOf(prefs.idioma) }
    var nomeLocal by remember { mutableStateOf(prefs.nome) }
    var nascimentoLocal by remember { mutableStateOf(prefs.nascimento) }
    val nome = if (convidado) nomeLocal else conta.nomeUtilizador
    val nascimento = if (convidado) nascimentoLocal else conta.dataNascimento
    var medicamentos by remember { mutableStateOf(store.listar()) }
    var escolhidas by remember { mutableStateOf(prefs.perguntasEscolhidas()) }
    var contactos by remember { mutableStateOf(agenda.listar()) }

    // re-armed on every launch and after every edit; ArranqueReceiver covers reboots (architecture.md §10)
    LaunchedEffect(medicamentos) {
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

    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val rota = entrada?.destination?.route

    fun mudarSeparador(destino: String) {
        nav.navigate(destino) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun guardarMedicamento(medicamento: Medicamento) {
        store.guardar(medicamento)
        medicamentos = store.listar()
    }

    fun apagarMedicamento(id: String) {
        store.apagar(id)
        medicamentos = store.listar()
    }

    val textos = textosDe(idioma)

    TemaVendanzaCare(escala = escala) {
        CompositionLocalProvider(
            LocalLeitor provides leitor,
            LocalFotos provides fotos,
            LocalTextos provides textos,
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (rota != null && rota in Ecra.base) {
                        BarraInferior(rota = rota, textos = textos, aoMudar = { mudarSeparador(it) })
                    }
                },
            ) { margens ->
                // Navigation's default is a 700 ms cross-fade on every change, which reads as "the app is slow".
                // Tabs swap with a quick fade; screens opened on top fade in fast and let the old one go faster.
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
                            nome = nome,
                            aoAbrirModulos = { mudarSeparador(Ecra.Guias.rota) },
                            aoAbrirMedicacao = { mudarSeparador(Ecra.Medicacao.rota) },
                            numeroTemas = conteudos.modulos.size,
                            aoAbrirPerguntas = { nav.navigate(Ecra.Perguntas.rota) },
                            aoAdicionarMedicamento = { nav.navigate(Ecra.Medicamento.caminho(NOVO)) },
                            aoAbrirContactos = { nav.navigate(Ecra.Contactos.rota) },
                            tomas = tomas,
                        )
                    }

                    composable(Ecra.Contactos.rota) {
                        EcraContactos(
                            contactos = contactos,
                            aoGuardar = {
                                agenda.guardar(it)
                                contactos = agenda.listar()
                            },
                            aoApagar = {
                                agenda.apagar(it)
                                contactos = agenda.listar()
                            },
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
                            sobreponiveis = Regras.sobreponiveis(medicamentos),
                            nome = nome,
                            nascimento = nascimento,
                            aoAdicionar = { nav.navigate(Ecra.Medicamento.caminho(NOVO)) },
                            aoAbrir = { nav.navigate(Ecra.Medicamento.caminho(it)) },
                        )
                    }

                    composable(Ecra.Medicamento.rota) { argumentos ->
                        val id = argumentos.arguments?.getString(ARG_ID).orEmpty()
                        EcraMedicamento(
                            userId = uid,
                            medicamento = if (id == NOVO) null else medicamentos.firstOrNull { it.id == id },
                            aoGuardar = { guardarMedicamento(it) },
                            aoApagar = { apagarMedicamento(it) },
                            aoVoltar = { nav.popBackStack() },
                        )
                    }

                    composable(Ecra.Perguntas.rota) {
                        EcraPerguntas(
                            perguntas = conteudos.perguntas,
                            escolhidas = escolhidas,
                            aoAlternar = { id ->
                                val novas = if (id in escolhidas) escolhidas - id else escolhidas + id
                                escolhidas = novas
                                prefs.guardarPerguntas(novas)
                            },
                            aoLimpar = {
                                escolhidas = emptySet()
                                prefs.guardarPerguntas(emptySet())
                            },
                            aoVoltar = { nav.popBackStack() },
                        )
                    }

                    composable(Ecra.Conta.rota) {
                        EcraConta(auth, conta) { nav.popBackStack() }
                    }
                    composable(Ecra.Definicoes.rota) {
                        EcraDefinicoes(
                            convidado = convidado,
                            aoAbrirConta = { nav.navigate(Ecra.Conta.rota) },
                            escala = escala,
                            aoMudarEscala = {
                                escala = it
                                prefs.escalaTexto = it
                            },
                            idioma = idioma,
                            aoMudarIdioma = {
                                idioma = it
                                prefs.idioma = it
                            },
                            nome = nome,
                            aoMudarNome = {
                                nomeLocal = it
                                prefs.nome = it
                            },
                            nascimento = nascimento,
                            aoMudarNascimento = {
                                nascimentoLocal = it
                                prefs.nascimento = it
                            },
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
    val grande = textoGrande()
    Surface(color = Papel) {
        Column {
            HorizontalDivider(color = Linha)
            BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding()) {
                val colunas = if (grande && maxWidth < 600.dp) 2 else itens.size
                Column(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 6.dp, vertical = 4.dp)) {
                    for (linha in itens.chunked(colunas)) {
                        Row(Modifier.fillMaxWidth()) {
                            for ((destino, icone, rotulo) in linha) {
                                ItemBarra(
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
    selecionado: Boolean,
    icone: ImageVector,
    rotulo: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cor = if (selecionado) AzulVendanza else TextoSecundario
    val fundo by animateColorAsState(if (selecionado) TomAzul.fundo else Color.Transparent, label = "fundo")
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selecionado, onClick = aoTocar, role = Role.Tab)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 60.dp, height = 34.dp)
                .background(fundo, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(24.dp))
        }
        BasicText(
            text = rotulo,
            style = MaterialTheme.typography.labelMedium.copy(
                color = cor,
                fontWeight = if (selecionado) FontWeight.Bold else FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            ),
            modifier = Modifier
                .padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
    }
}
