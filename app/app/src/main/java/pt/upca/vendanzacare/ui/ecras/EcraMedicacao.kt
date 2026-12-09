package pt.upca.vendanzacare.ui.ecras

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.delay
import pt.upca.vendanzacare.dominio.Dicionario
import pt.upca.vendanzacare.dominio.Medicamento
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.dominio.Sobreposicao
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.componentes.BotaoOuvirCompacto
import pt.upca.vendanzacare.ui.componentes.BotaoPrincipal
import pt.upca.vendanzacare.ui.componentes.BotaoSecundario
import pt.upca.vendanzacare.ui.componentes.CaixaDestaque
import pt.upca.vendanzacare.ui.componentes.ChipHora
import pt.upca.vendanzacare.ui.componentes.FolhaAgrupada
import pt.upca.vendanzacare.ui.componentes.FotoDaEmbalagem
import pt.upca.vendanzacare.ui.componentes.IconeEmQuadrado
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.componentes.ListaParaConsulta
import pt.upca.vendanzacare.ui.componentes.MARGEM
import pt.upca.vendanzacare.ui.componentes.NotaPrivacidade
import pt.upca.vendanzacare.ui.componentes.TextoVazio
import pt.upca.vendanzacare.ui.componentes.TituloEcra
import pt.upca.vendanzacare.ui.componentes.barraLateral
import pt.upca.vendanzacare.ui.tema.AvisoBorda
import pt.upca.vendanzacare.ui.tema.AvisoTexto
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.AzulVendanza
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.Tom
import pt.upca.vendanzacare.ui.tema.TomTurquesa
import pt.upca.vendanzacare.ui.tema.TurquesaCuidado
import pt.upca.vendanzacare.ui.tema.textoGrande

/**
 * A medicine's warning line: the other entry it overlaps with, and the ingredient they share.
 * [principio] is normalised (as [Sobreposicao.principio]); [Dicionario.legivel] gives the accented spelling.
 */
private data class Repeticao(val outro: String, val principio: String) {
    /** "Paracetamol 1 g" already says "paracetamol"; repeating it in the sentence reads like a glitch. */
    val nomeJaDiz: Boolean get() = Regras.normalizar(outro).startsWith(principio)
}

/** A local consultation list with the shared ingredient identified on each affected medicine. */
@Composable
fun EcraMedicacao(
    medicamentos: List<Medicamento>,
    sobreponiveis: List<Sobreposicao>,
    nome: String,
    nascimento: String,
    aoAdicionar: () -> Unit,
    aoAbrir: (String) -> Unit,
) {
    val contexto = LocalContext.current
    val t = LocalTextos.current
    var avisosLigados by remember { mutableStateOf(notificacoesLigadas(contexto)) }
    // the fix happens in Android's settings, outside the app; re-check while the warning is on screen so it
    // disappears by itself when the person comes back
    LaunchedEffect(avisosLigados) {
        while (!avisosLigados) {
            delay(1_500L)
            avisosLigados = notificacoesLigadas(contexto)
        }
    }

    val repeticoes: Map<String, List<Repeticao>> = remember(sobreponiveis) {
        sobreponiveis
            .flatMap { s ->
                listOf(s.a.id to Repeticao(s.b.nome, s.principio), s.b.id to Repeticao(s.a.nome, s.principio))
            }
            .groupBy({ it.first }, { it.second })
    }

    var mostrarLista by remember { mutableStateOf(false) }
    val identidade = listOf(nome, Regras.dataCurta(nascimento)).filter(String::isNotBlank).joinToString(" · ")
    val linhas = medicamentos.map { m ->
        m.nome to listOf(
            listOf(m.principioAtivo, m.dosagem, m.forma).filter(String::isNotBlank).joinToString(" · "),
            m.dose, m.horas.joinToString(" · ") { Regras.horaCurta(it) }.ifBlank { t.semHoras }, m.nota,
        ).filter(String::isNotBlank).joinToString("\n")
    }
    val texto = (listOf(t.aMinhaMedicacao, identidade) + linhas.flatMap { listOf(it.first, it.second) }).joinToString(". ")
    if (mostrarLista) ListaParaConsulta(t.aMinhaMedicacao, linhas, identidade) { mostrarLista = false }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        // white clinical band, closed by a 2 dp blue rule: the list starts on a clean edge, and the two
        // actions live inside the band instead of floating loose on the sand background
        item {
            Column(Modifier.fillMaxWidth().background(Papel)) {
                TituloEcra(
                    titulo = t.aMinhaMedicacao,
                    subtitulo = t.contagemMedicamentos(medicamentos.size),
                    lateral = MARGEM,
                ) { BotaoOuvirCompacto(texto, "medicacao") }
                Spacer(Modifier.height(12.dp))
                BotaoPrincipal(
                    t.adicionarMedicamento,
                    aoAdicionar,
                    icone = Icones.Mais,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MARGEM),
                )
                if (medicamentos.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    BotaoSecundario(
                        t.partilharLista,
                        { mostrarLista = true },
                        icone = Icones.Partilhar,
                        tom = TomTurquesa,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MARGEM),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(AzulVendanza))
            }
        }

        if (medicamentos.isNotEmpty() && !avisosLigados) {
            item {
                CaixaDestaque(
                    texto = t.lembretesDesligados,
                    icone = Icones.Sino,
                    acao = t.ligarNotificacoes to { abrirDefinicoesDeNotificacoes(contexto) },
                    modifier = Modifier.padding(start = MARGEM, end = MARGEM, top = 16.dp),
                )
            }
        }

        if (medicamentos.isEmpty()) {
            item {
                TextoVazio(
                    titulo = t.listaVaziaTitulo,
                    detalhe = t.listaVaziaTexto,
                    icone = Icones.Comprimido,
                    modifier = Modifier.padding(horizontal = MARGEM, vertical = 24.dp),
                )
            }
        }

        items(medicamentos, key = { it.id }) { medicamento ->
            CartaoMedicamento(
                medicamento = medicamento,
                repeticoes = repeticoes[medicamento.id].orEmpty(),
                aoAbrir = { aoAbrir(medicamento.id) },
                modifier = Modifier.padding(start = MARGEM, end = MARGEM, top = 12.dp),
            )
        }

        item { NotaPrivacidade(t.listaSoTelemovel, Modifier.padding(top = 16.dp)) }
    }
}

/**
 * One medicine row. The 5 dp left bar is the clinical status of the medicine, readable before any word:
 * amber when it overlaps with another entry, turquoise when it has times set, grey when it has none.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CartaoMedicamento(
    medicamento: Medicamento,
    repeticoes: List<Repeticao>,
    aoAbrir: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTextos.current
    val tom = TomTurquesa
    val estado = when {
        repeticoes.isNotEmpty() -> AvisoTexto
        medicamento.horas.isNotEmpty() -> TurquesaCuidado
        else -> TextoSecundario
    }
    Surface(
        onClick = aoAbrir,
        color = Papel,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, if (repeticoes.isNotEmpty()) AvisoBorda else Linha),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .barraLateral(estado, 5.dp)
                .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                if (medicamento.foto != null) {
                    FotoDaEmbalagem(uri = medicamento.foto, modifier = Modifier.size(60.dp))
                } else if (!textoGrande()) {
                    // hidden at 200 %: a 48 dp badge plus the name on a 360 dp phone wraps the name mid-word
                    IconeEmQuadrado(Icones.Comprimido, tom, tamanho = 48.dp)
                }
                if (medicamento.foto != null || !textoGrande()) Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(medicamento.nome, style = MaterialTheme.typography.titleMedium, color = AzulNoite)
                    val meta = listOf(medicamento.principioAtivo, medicamento.dosagem, medicamento.forma)
                        .filter(String::isNotBlank).joinToString(" · ")
                    if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
                    if (medicamento.dose.isNotBlank()) {
                        Text(medicamento.dose, style = MaterialTheme.typography.titleSmall, color = AzulNoite)
                    }
                }
                Icon(
                    Icones.Seguinte,
                    contentDescription = null,
                    tint = TextoSecundario,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Linha)
            Spacer(Modifier.height(12.dp))

            if (medicamento.horas.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icones.Sino, contentDescription = null, tint = AvisoTexto, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(t.semHoras, style = MaterialTheme.typography.bodyMedium, color = AvisoTexto)
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    medicamento.horas.forEach { ChipHora(it, tom = tom) }
                }
            }

            if (medicamento.nota.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icones.Informacao,
                        contentDescription = null,
                        tint = TextoSecundario,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(medicamento.nota, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
                }
            }

            if (repeticoes.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                val avisos = repeticoes.map { r ->
                    if (r.nomeJaDiz) t.igualADe(r.outro) else t.mesmoPrincipioDe(r.outro, Dicionario.legivel(r.principio))
                }
                CaixaDestaque(titulo = avisos.distinct().joinToString(" "), texto = t.sobreponiveisConselho)
            }
        }
    }
}

private fun notificacoesLigadas(contexto: Context): Boolean =
    runCatching { NotificationManagerCompat.from(contexto).areNotificationsEnabled() }.getOrDefault(false)

/** Straight to this app's notification switch (API 26+), or its App info page on Android 7. */
private fun abrirDefinicoesDeNotificacoes(contexto: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, contexto.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null))
    }
    runCatching { contexto.startActivity(intent) }
}
