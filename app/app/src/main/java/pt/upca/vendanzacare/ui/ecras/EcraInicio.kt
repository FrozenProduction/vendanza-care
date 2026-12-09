package pt.upca.vendanzacare.ui.ecras

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.dominio.Medicamento
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.componentes.ALVO
import pt.upca.vendanzacare.ui.componentes.BarraDaMarca
import pt.upca.vendanzacare.ui.componentes.BotaoOuvirCompacto
import pt.upca.vendanzacare.ui.componentes.BotaoPrincipal
import pt.upca.vendanzacare.ui.componentes.Cartao
import pt.upca.vendanzacare.ui.componentes.Etiqueta
import pt.upca.vendanzacare.ui.componentes.Faixa112
import pt.upca.vendanzacare.ui.componentes.FolhaAgrupada
import pt.upca.vendanzacare.ui.componentes.FotoDaEmbalagem
import pt.upca.vendanzacare.ui.componentes.IconeEmCirculo
import pt.upca.vendanzacare.ui.componentes.IconeEmQuadrado
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.componentes.MARGEM
import pt.upca.vendanzacare.ui.componentes.TituloSeccao
import pt.upca.vendanzacare.ui.componentes.barraLateral
import pt.upca.vendanzacare.ui.minutoAgora
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.AzulVendanza
import pt.upca.vendanzacare.ui.tema.GradienteToma
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.Tom
import pt.upca.vendanzacare.ui.tema.TomAzul
import pt.upca.vendanzacare.ui.tema.TomTurquesa
import pt.upca.vendanzacare.ui.tema.TomVerde
import pt.upca.vendanzacare.ui.tema.TurquesaCuidado
import pt.upca.vendanzacare.ui.tema.textoGrande

/**
 * The first screen answers one question: what do I do now?
 *
 * The dose card leads into today's schedule, urgent contacts and consultation questions.
 *
 * The coloured card asks "Já tomei?" for a dose that is due and not yet marked (up to [Regras.JANELA_EM_FALTA]
 * minutes after its time), and otherwise shows the next one. Marks come from here or from the notification.
 *
 * Layout: a full-bleed white brand band, then the greeting on sand, then the one gradient hero. Below it the
 * page stops being a stack of identical white cards: the schedule is a single grouped sheet with full-bleed
 * rows, the emergency block is a red surface, and the questions link is a tinted strip. Each band has a
 * different silhouette, so the eye can tell what is important before reading a word.
 */
@Composable
fun EcraInicio(
    medicamentos: List<Medicamento>,
    nome: String,
    aoAbrirMedicacao: () -> Unit,
    aoAbrirPerguntas: () -> Unit,
    aoAdicionarMedicamento: () -> Unit,
    aoAbrirContactos: () -> Unit,
    tomadas: Set<String>,
    dia: String,
    aoMarcarToma: (String, List<String>, Int, Boolean) -> Unit,
) {
    val t = LocalTextos.current
    val agora = minutoAgora()
    val emFalta = Regras.emFalta(medicamentos, agora, tomadas)
    val proxima = Regras.proximaToma(medicamentos, agora, tomadas)
    val faltam = proxima?.let { Regras.minutosAte(agora, it.hora) } ?: 0
    val quando = when {
        proxima == null -> ""
        proxima.amanha -> t.amanha
        faltam == 0 -> t.agora
        faltam < 60 -> t.faltamMinutos(faltam)
        else -> t.faltamHorasMinutos(faltam / 60, faltam % 60)
    }
    val saudacao = t.saudacao(agora)
    val hoje = tomasDeHoje(medicamentos)

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        // no start/top inset: the brand band below has to reach both screen edges
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Papel)
                        .padding(horizontal = MARGEM, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { BarraDaMarca() }
                    Spacer(Modifier.width(10.dp))
                    BotaoOuvirCompacto(
                        listOf(
                            saudacao, nome, quando, Regras.textoDaLista(medicamentos, t.tomasDeHoje),
                            t.ajudaAgoraTexto,
                        ).joinToString(". "),
                        "inicio",
                    )
                }
                HorizontalDivider(color = Linha)
            }
        }

        item {
            Column(
                Modifier.padding(start = MARGEM, end = MARGEM, top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (nome.isBlank()) "$saudacao." else "$saudacao, ${nome.trim().substringBefore(' ')}.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AzulNoite,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    Regras.dataDeHoje(System.currentTimeMillis(), locale = t.locale),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Box(Modifier.padding(start = MARGEM, end = MARGEM, top = 16.dp)) {
                when {
                    emFalta != null -> {
                        val (hora, lista) = emFalta
                        val passaram = agora - hora
                        CartaoToma(
                            medicamentos = lista,
                            hora = hora,
                            quando = when {
                                passaram == 0 -> t.agora
                                passaram < 60 -> t.passaramMinutos(passaram)
                                else -> t.passaramHorasMinutos(passaram / 60, passaram % 60)
                            },
                            aoAbrirMedicacao = aoAbrirMedicacao,
                            aoTomar = { aoMarcarToma(dia, lista.map { it.id }, hora, true) },
                        )
                    }
                    proxima != null -> CartaoToma(
                        medicamentos = medicamentos.filter {
                            proxima.hora in it.horas &&
                                (proxima.amanha || Regras.chaveToma(it.id, proxima.hora) !in tomadas)
                        },
                        hora = proxima.hora,
                        quando = quando,
                        aoAbrirMedicacao = aoAbrirMedicacao,
                    )
                    medicamentos.isNotEmpty() -> CartaoConvite(
                        titulo = t.semHoras,
                        texto = t.horasAjuda,
                        botao = t.verMedicacao,
                        icone = Icones.Relogio,
                        aoTocar = aoAbrirMedicacao,
                    )
                    else -> CartaoConvite(
                        titulo = t.semMedicacaoTitulo,
                        texto = t.semMedicacaoTexto,
                        botao = t.adicionarALista,
                        icone = Icones.Comprimido,
                        aoTocar = aoAdicionarMedicamento,
                    )
                }
            }
        }

        if (hoje.isNotEmpty()) {
            item {
                Column(Modifier.padding(start = MARGEM, end = MARGEM, top = 22.dp)) {
                    TituloSeccao(t.tomasDeHoje)
                    Text(t.agendaAjuda, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
                }
            }
            item {
                Box(Modifier.padding(start = MARGEM, end = MARGEM, top = 10.dp)) {
                    AgendaDeHoje(
                        tomas = hoje,
                        agora = agora,
                        proxima = proxima?.takeIf { !it.amanha }?.hora,
                        tomadas = tomadas,
                        aoMarcar = { m, hora, tomada -> aoMarcarToma(dia, listOf(m.id), hora, tomada) },
                    )
                }
            }
        }

        item {
            Box(Modifier.padding(start = MARGEM, end = MARGEM, top = 22.dp)) {
                Faixa112(aoMaisContactos = aoAbrirContactos)
            }
        }

        item {
            Box(Modifier.padding(start = MARGEM, end = MARGEM, top = 14.dp)) {
                FaixaPerguntas(aoAbrirPerguntas)
            }
        }
    }
}

/** Every dose time today, with what is taken at each. */
private fun tomasDeHoje(medicamentos: List<Medicamento>): List<Pair<Int, List<Medicamento>>> =
    medicamentos
        .flatMap { m -> m.horas.map { it to m } }
        .groupBy({ it.first }, { it.second })
        .toSortedMap()
        .map { (hora, lista) -> hora to lista }

/**
 * The hero. Big time, how long until (or since) it, and every medicine due then — two pills at 08:00 are one
 * moment for the person, not two cards. With [aoTomar] it is a due dose: "Está na hora" and a "Já tomei"
 * button that marks all of them; the list below still marks them one by one.
 */
@Composable
private fun CartaoToma(
    medicamentos: List<Medicamento>,
    hora: Int,
    quando: String,
    aoAbrirMedicacao: () -> Unit,
    aoTomar: (() -> Unit)? = null,
) {
    val t = LocalTextos.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(GradienteToma)
            .padding(22.dp),
    ) {
        Etiqueta(
            if (aoTomar != null) t.estaNaHora else t.proximaToma,
            fundo = Color.White.copy(alpha = 0.12f),
            tinta = Color.White,
        )
        Spacer(Modifier.height(10.dp))
        Text(Regras.horaCurta(hora), style = MaterialTheme.typography.displayMedium, color = Color.White)
        Text(quando, style = MaterialTheme.typography.bodyLarge, color = Color.White)

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.25f))
        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (m in medicamentos.take(4)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (m.foto != null) {
                        FotoDaEmbalagem(uri = m.foto, modifier = Modifier.size(48.dp), forma = CircleShape)
                    } else {
                        IconeEmCirculo(Icones.Comprimido, Tom(Color.White.copy(alpha = 0.18f), Color.White), tamanho = 48.dp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.nome, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        if (m.dose.isNotBlank()) {
                            Text(m.dose, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        if (aoTomar != null) {
            BotaoPrincipal(texto = t.jaTomei, aoTocar = aoTomar, icone = Icones.Visto, fundo = Papel, tinta = AzulVendanza)
        } else {
            BotaoPrincipal(
                texto = t.verMedicacao,
                aoTocar = aoAbrirMedicacao,
                fundo = Papel,
                tinta = AzulVendanza,
                seta = true,
            )
        }
    }
}

/** What the hero becomes when there is nothing to take: a short why and one button. */
@Composable
private fun CartaoConvite(titulo: String, texto: String, botao: String, icone: ImageVector, aoTocar: () -> Unit) {
    Cartao(preenchimento = PaddingValues(22.dp)) {
        IconeEmCirculo(icone, TomAzul, tamanho = 60.dp)
        Spacer(Modifier.height(14.dp))
        Text(titulo, style = MaterialTheme.typography.titleLarge, color = AzulNoite)
        Spacer(Modifier.height(6.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
        val adicionar = icone == Icones.Comprimido
        BotaoPrincipal(texto = botao, aoTocar = aoTocar, icone = Icones.Mais.takeIf { adicionar }, seta = !adicionar)
    }
}

/**
 * Today as a list of times, one row per medicine, each a checkbox: tap = taken, tap again = not. Past times
 * are in grey (never faded below 6:1 — "past" is not "unreadable"), the next one is tinted and labelled.
 * A tick means the person said so (here or on the notification) — the app never ticks on its own.
 *
 * One grouped sheet, not one card per dose: the day is one object, and the full-bleed rules between times
 * are what make it read as a timetable. The "next" row is marked by a tint and a 4 dp blue bar rather than a
 * rounded box inside a rounded card, which used to leave a visible sliver of card between two curves.
 */
@Composable
private fun AgendaDeHoje(
    tomas: List<Pair<Int, List<Medicamento>>>,
    agora: Int,
    proxima: Int?,
    tomadas: Set<String>,
    aoMarcar: (Medicamento, Int, Boolean) -> Unit,
) {
    val t = LocalTextos.current
    FolhaAgrupada {
        tomas.forEachIndexed { i, (hora, lista) ->
            val passou = hora < agora
            val eProxima = hora == proxima
            if (i > 0) HorizontalDivider(color = Linha)
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (eProxima) Modifier.background(TomAzul.fundo) else Modifier)
                    .then(if (eProxima) Modifier.barraLateral(AzulVendanza, 4.dp) else Modifier),
            ) {
                if (textoGrande()) {
                    Text(
                        Regras.horaCurta(hora),
                        style = MaterialTheme.typography.titleMedium,
                        color = AzulVendanza,
                        modifier = Modifier.padding(start = 16.dp, top = 10.dp),
                    )
                }
                lista.forEachIndexed { j, m ->
                    val tomada = Regras.chaveToma(m.id, hora) in tomadas
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = tomada, role = Role.Checkbox, onValueChange = { aoMarcar(m, hora, it) })
                            .semantics { stateDescription = if (tomada) t.tomada else t.porTomar }
                            .heightIn(min = ALVO)
                            .padding(start = if (eProxima) 12.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!textoGrande()) {
                            Text(
                                if (j == 0) Regras.horaCurta(hora) else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = when {
                                    eProxima -> AzulVendanza
                                    passou -> TextoSecundario
                                    else -> AzulNoite
                                },
                                modifier = Modifier.widthIn(min = 64.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                m.nome,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (eProxima && !tomada) FontWeight.Bold else FontWeight.Normal,
                                color = if (passou || tomada) TextoSecundario else AzulNoite,
                            )
                            if (tomada) {
                                Text(t.tomada, style = MaterialTheme.typography.labelMedium, color = TomVerde.tinta)
                            } else if (eProxima && j == 0) {
                                // under the name, not beside it: beside, it broke "Paracetamol" in two
                                Spacer(Modifier.height(4.dp))
                                Etiqueta(t.proxima, fundo = AzulVendanza, tinta = Color.White)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Caixa(tomada)
                    }
                }
            }
        }
    }
}

/** The tick box of a dose: green with a tick when taken, an outlined circle when not. */
@Composable
private fun Caixa(tomada: Boolean) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .background(if (tomada) TomVerde.tinta else Papel, CircleShape)
            .then(if (tomada) Modifier else Modifier.border(2.dp, TextoSecundario, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        if (tomada) Icon(Icones.Visto, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/**
 * The consultation-questions shortcut as a tinted strip rather than another white card: it is an aside, not a
 * document, and the turquoise bar plus the square badge keep it visually subordinate to the red 112 block.
 */
@Composable
private fun FaixaPerguntas(aoTocar: () -> Unit) {
    val t = LocalTextos.current
    val forma = MaterialTheme.shapes.large
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = aoTocar,
        shape = forma,
        color = TomTurquesa.fundo,
        border = BorderStroke(1.dp, TurquesaCuidado.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ALVO)
                .barraLateral(TurquesaCuidado, 4.dp)
                .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconeEmQuadrado(
                Icones.Pergunta,
                Tom(Papel, TomTurquesa.tinta),
                tamanho = 40.dp,
            )
            Spacer(Modifier.width(14.dp))
            Text(
                t.perguntasProfissionais,
                style = MaterialTheme.typography.titleSmall,
                color = AzulNoite,
                modifier = Modifier.weight(1f),
            )
            Icon(Icones.Seguinte, contentDescription = null, tint = TomTurquesa.tinta, modifier = Modifier.size(18.dp))
        }
    }
}
