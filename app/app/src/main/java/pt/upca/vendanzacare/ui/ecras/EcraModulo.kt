package pt.upca.vendanzacare.ui.ecras

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.dominio.Modulo
import pt.upca.vendanzacare.dominio.Seccao
import pt.upca.vendanzacare.ui.LocalLeitor
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.componentes.BotaoOuvirCompacto
import pt.upca.vendanzacare.ui.componentes.BotaoPrincipal
import pt.upca.vendanzacare.ui.componentes.BotaoRedondo
import pt.upca.vendanzacare.ui.componentes.Cabecalho
import pt.upca.vendanzacare.ui.componentes.CaixaDestaque
import pt.upca.vendanzacare.ui.componentes.IconeEmQuadrado
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.componentes.MARGEM
import pt.upca.vendanzacare.ui.componentes.TextoVazio
import pt.upca.vendanzacare.ui.componentes.iconeDoModulo
import pt.upca.vendanzacare.ui.componentes.tomDoModulo
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.Tom
import pt.upca.vendanzacare.ui.tema.textoGrande

/** Local guide, with chapter audio and an optional captioned video. */
@Composable
fun EcraModulo(modulo: Modulo?, aoVoltar: () -> Unit, aoAbrirPerguntas: () -> Unit) {
    val leitor = LocalLeitor.current
    val t = LocalTextos.current
    // leaving the screen must stop the voice: audio that follows you into another screen is a defect here
    DisposableEffect(modulo?.id) {
        onDispose { leitor.parar() }
    }

    if (modulo == null) {
        Column(Modifier.fillMaxWidth()) {
            Cabecalho(titulo = t.tema, aoVoltar = aoVoltar)
            TextoVazio(
                titulo = t.temaNaoEncontrado,
                detalhe = t.temaNaoEncontradoTexto,
                modifier = Modifier.padding(MARGEM),
            )
        }
        return
    }

    val tom = tomDoModulo(modulo.icone)

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item { Capa(modulo, tom, aoVoltar) }

        modulo.video?.let { video ->
            item { VideoDoGuia(video, Modifier.padding(start = MARGEM, end = MARGEM, top = 16.dp)) }
        }

        // one reading surface for the whole guide: sections are chapters of one document, not separate cards
        item {
            Column(
                Modifier
                    .padding(start = MARGEM, end = MARGEM, top = 16.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Papel),
            ) {
                modulo.seccoes.forEachIndexed { i, seccao ->
                    if (i > 0) HorizontalDivider(color = Linha, modifier = Modifier.padding(horizontal = MARGEM))
                    SeccaoView(
                        numero = i + 1,
                        seccao = seccao,
                        chave = "${modulo.id}-$i",
                        tom = tom,
                        modifier = Modifier.padding(horizontal = MARGEM, vertical = 20.dp),
                    )
                }
            }
        }

        if (modulo.accao == "perguntas") {
            item {
                BotaoPrincipal(
                    texto = t.escolherPerguntas,
                    aoTocar = aoAbrirPerguntas,
                    icone = Icones.Pergunta,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = MARGEM, end = MARGEM, top = 18.dp),
                )
            }
        }
    }
}

/**
 * The guide's cover: a full-width tinted band in the topic colour, closed by a 2 dp rule in the topic ink.
 * Same block on every guide, but the tint changes with the topic, so the reader always knows which guide is
 * open — and the band replaces the floating white header that made every pushed screen look identical.
 */
@Composable
private fun Capa(modulo: Modulo, tom: Tom, aoVoltar: () -> Unit) {
    val t = LocalTextos.current
    Column(Modifier.fillMaxWidth().background(tom.fundo)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = MARGEM, vertical = 14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BotaoRedondo(Icones.Voltar, t.voltar, aoVoltar)
                BotaoOuvirCompacto(textoDoModulo(modulo), "${modulo.id}-tudo", tom = tom)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!textoGrande()) {
                    IconeEmQuadrado(iconeDoModulo(modulo.icone), Tom(Papel, tom.tinta), tamanho = 44.dp)
                    Spacer(Modifier.width(14.dp))
                }
                Text(
                    modulo.titulo,
                    style = MaterialTheme.typography.headlineMedium,
                    color = AzulNoite,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(modulo.resumo, style = MaterialTheme.typography.bodyLarge, color = TextoSecundario)
        }
        // closes the tinted band edge-to-edge on the topic ink instead of fading into the page
        Box(Modifier.fillMaxWidth().height(2.dp).background(tom.tinta))
    }
}

/**
 * One chapter. The number is a solid disc in the topic ink with white type (≥ 6.5:1), which is the only
 * high-contrast numbering in the app: on a guide page the reader scans 1-2-3 before words.
 */
@Composable
private fun SeccaoView(numero: Int, seccao: Seccao, chave: String, tom: Tom, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .sizeIn(minWidth = 34.dp, minHeight = 34.dp)
                    .background(tom.tinta, CircleShape)
                    .padding(horizontal = if (textoGrande()) 8.dp else 0.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$numero", style = MaterialTheme.typography.titleSmall, color = Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Text(
                seccao.titulo,
                style = MaterialTheme.typography.titleLarge,
                color = AzulNoite,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 2.dp)
                    .semantics { heading() },
            )
        }
        Spacer(Modifier.height(12.dp))

        if (seccao.destaque) {
            CaixaDestaque(seccao.texto)
        } else {
            Text(seccao.texto, style = MaterialTheme.typography.bodyLarge, color = AzulNoite)
        }

        if (seccao.pontos.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (ponto in seccao.pontos) {
                    Row {
                        Box(
                            Modifier
                                .padding(top = 11.dp)
                                .size(8.dp)
                                .background(tom.tinta, CircleShape),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(ponto, style = MaterialTheme.typography.bodyLarge, color = AzulNoite, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        BotaoOuvirCompacto(texto = textoParaOuvir(seccao), chave = chave, tom = tom)
    }
}

/** What the phone reads aloud: the title, the body and the bullets, in the order they appear. */
private fun textoParaOuvir(seccao: Seccao): String = buildString {
    append(seccao.titulo).append(". ")
    append(seccao.texto)
    for (ponto in seccao.pontos) append(" ").append(ponto).append(".")
}

private fun textoDoModulo(modulo: Modulo): String = buildString {
    append(modulo.titulo).append(". ").append(modulo.resumo).append(" ")
    for (s in modulo.seccoes) append(textoParaOuvir(s)).append(" ")
}
