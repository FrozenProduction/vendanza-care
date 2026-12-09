package pt.upca.vendanzacare.ui.ecras

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.dominio.Modulo
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.componentes.BotaoOuvirCompacto
import pt.upca.vendanzacare.ui.componentes.FolhaAgrupada
import pt.upca.vendanzacare.ui.componentes.IconeEmQuadrado
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.componentes.MARGEM
import pt.upca.vendanzacare.ui.componentes.TextoVazio
import pt.upca.vendanzacare.ui.componentes.barraLateral
import pt.upca.vendanzacare.ui.componentes.iconeDoModulo
import pt.upca.vendanzacare.ui.componentes.tomDoModulo
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.TextoSobreEscuroSecundario
import pt.upca.vendanzacare.ui.tema.TurquesaCuidado
import pt.upca.vendanzacare.ui.tema.textoGrande

/**
 * The health-guides hub, built as an editorial reading page.
 *
 * A full-width night-blue band anchors the tab: it is the only dark surface in the app's main navigation, so
 * "Guias" is recognisable from the silhouette alone. Everything under it is one grouped sheet whose rows
 * carry a colour bar and a square badge per topic — a reading list, not a wall of identical cards.
 */
@Composable
fun EcraModulos(modulos: List<Modulo>, aoAbrir: (String) -> Unit) {
    val t = LocalTextos.current
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            CabecalhoEditorial(
                titulo = t.guiasTitulo,
                subtitulo = t.guiasIntro,
                aoOuvir = {
                    BotaoOuvirCompacto(
                        (listOf(t.guiasIntro) + modulos.map { it.titulo }).joinToString(". "),
                        "guias",
                        sobreEscuro = true,
                    )
                },
            )
        }
        if (modulos.isEmpty()) {
            item {
                TextoVazio(
                    t.conteudoIndisponivel,
                    t.conteudoIndisponivelTexto,
                    modifier = Modifier.padding(horizontal = MARGEM, vertical = 24.dp),
                )
            }
        } else {
            item {
                FolhaAgrupada(Modifier.padding(start = MARGEM, end = MARGEM, top = 18.dp)) {
                    // straight out of the JSON order: the sheet mirrors the editorial sequence of the guide
                    modulos.forEachIndexed { indice, modulo ->
                        if (indice > 0) HorizontalDivider(color = Linha)
                        LinhaGuia(modulo, aoAbrir = { aoAbrir(modulo.id) })
                    }
                }
            }
        }
    }
}

/**
 * The dark editorial band. Title in white, subtitle in [TextoSobreEscuroSecundario] (13.3:1), and a 3 dp
 * turquoise rule closing the block so it ends on the brand colour instead of a fade.
 */
@Composable
private fun CabecalhoEditorial(titulo: String, subtitulo: String, aoOuvir: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(AzulNoite)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = MARGEM, vertical = 22.dp)) {
            // same responsive behaviour as TituloEcra: at 200 % the action goes above the title
            if (textoGrande()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { aoOuvir() }
                Spacer(Modifier.height(10.dp))
                Text(
                    titulo,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() },
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        titulo,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    Spacer(Modifier.width(10.dp))
                    aoOuvir()
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = TextoSobreEscuroSecundario)
        }
        Spacer(Modifier.fillMaxWidth().height(3.dp).background(TurquesaCuidado))
    }
}

/**
 * One guide: colour bar, optional square badge (dropped at 200 % so the title is never squeezed to one word a
 * line), title, two-line summary, chevron. The whole row is the touch target.
 */
@Composable
private fun LinhaGuia(modulo: Modulo, aoAbrir: () -> Unit) {
    val tom = tomDoModulo(modulo.icone)
    Surface(
        onClick = aoAbrir,
        color = Papel,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .barraLateral(tom.tinta, 5.dp)
                .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!textoGrande()) {
                IconeEmQuadrado(iconeDoModulo(modulo.icone), tom, tamanho = 44.dp)
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(modulo.titulo, style = MaterialTheme.typography.titleMedium, color = AzulNoite)
                Spacer(Modifier.height(2.dp))
                Text(
                    modulo.resumo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextoSecundario,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(Icones.Seguinte, contentDescription = null, tint = tom.tinta, modifier = Modifier.size(18.dp))
        }
    }
}
