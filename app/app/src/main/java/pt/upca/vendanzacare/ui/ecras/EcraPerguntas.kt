package pt.upca.vendanzacare.ui.ecras

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.dominio.Pergunta
import pt.upca.vendanzacare.dominio.Perguntar
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.componentes.BotaoOuvirCompacto
import pt.upca.vendanzacare.ui.componentes.BotaoPrincipal
import pt.upca.vendanzacare.ui.componentes.BotaoSecundario
import pt.upca.vendanzacare.ui.componentes.Cabecalho
import pt.upca.vendanzacare.ui.componentes.FolhaAgrupada
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.componentes.ListaParaConsulta
import pt.upca.vendanzacare.ui.componentes.MARGEM
import pt.upca.vendanzacare.ui.componentes.TituloSeccao
import pt.upca.vendanzacare.ui.componentes.barraLateral
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.AzulVendanza
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.TomAzul

/**
 * Local consultation list and retrieval over questions approved by ULSBE.
 *
 * The search block is a tinted band inside a sheet — an input, not a document — and each topic is one
 * grouped sheet of full-bleed checkable rows. A chosen row keeps the tint and gains a 4 dp blue bar, so the
 * state is visible without relying on colour alone.
 */
@Composable
fun EcraPerguntas(
    perguntas: List<Pergunta>,
    escolhidas: Set<String>,
    aoAlternar: (String) -> Unit,
    aoLimpar: () -> Unit,
    aoVoltar: () -> Unit,
) {
    val t = LocalTextos.current
    val grupos = perguntas.groupBy { it.tema }

    var consulta by remember { mutableStateOf("") }
    var resposta by remember { mutableStateOf("") }
    var mostrarLista by remember { mutableStateOf(false) }
    val selecionadas = perguntas.filter { it.id in escolhidas }.map { it.texto to "" }
    if (mostrarLista) ListaParaConsulta(t.perguntasProfissionais, selecionadas) { mostrarLista = false }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Cabecalho(t.perguntas, aoVoltar) {
                    BotaoOuvirCompacto((listOf(t.perguntasIntro, resposta) + perguntas.map { it.texto }).joinToString(". "), "perguntas")
                }
            }
            item {
                FolhaAgrupada(
                    modifier = Modifier.padding(horizontal = MARGEM),
                    cor = TomAzul.fundo,
                    borda = AzulVendanza.copy(alpha = 0.25f),
                ) {
                    Column(Modifier.padding(18.dp)) {
                        TituloSeccao(t.pesquisarResposta)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            consulta,
                            { consulta = it; resposta = "" },
                            Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodyLarge,
                            label = { Text(t.perguntaCampo, style = MaterialTheme.typography.bodyMedium) },
                            // white field on the tinted band: the input has to read as an input, not as a hole
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = Papel,
                                focusedContainerColor = Papel,
                            ),
                        )
                        Spacer(Modifier.height(10.dp))
                        BotaoSecundario(
                            t.procurar,
                            {
                                val resultado = Perguntar.procurar(consulta, perguntas)
                                resposta = if (resultado == Perguntar.SEM_RESPOSTA) t.semResposta else resultado
                            },
                            modifier = Modifier,
                            ativo = consulta.isNotBlank(),
                        )
                        if (resposta.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = Papel,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, AzulVendanza.copy(alpha = 0.25f)),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(t.respostaTitulo, style = MaterialTheme.typography.titleSmall, color = TomAzul.tinta)
                                    Text(resposta, style = MaterialTheme.typography.bodyLarge)
                                    BotaoOuvirCompacto(resposta, "resposta")
                                }
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(start = MARGEM, end = MARGEM, top = 8.dp)) {
                    TituloSeccao(t.consultaTitulo)
                    Text(t.perguntasIntro, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
                }
            }
            for ((tema, lista) in grupos) {
                item(key = "tema-$tema") {
                    Text(tema, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = MARGEM))
                }
                item(key = "lista-$tema") {
                    FolhaAgrupada(Modifier.padding(horizontal = MARGEM)) {
                        lista.forEachIndexed { i, pergunta ->
                            if (i > 0) HorizontalDivider(color = Linha)
                            LinhaPergunta(
                                texto = pergunta.texto,
                                escolhida = pergunta.id in escolhidas,
                                aoAlternar = { aoAlternar(pergunta.id) },
                            )
                        }
                    }
                }
            }
        }
        if (escolhidas.isNotEmpty()) {
            Surface(color = Papel) {
                Column {
                    HorizontalDivider(color = Linha)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = MARGEM, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BotaoPrincipal(t.contagemPerguntas(escolhidas.size), { mostrarLista = true }, Modifier.weight(1f))
                        TextButton(onClick = aoLimpar, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(t.limparLista, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

/**
 * A checkable question row. No inner rounded box: inside a sheet the highlight runs full width and the blue
 * bar marks the left edge, which is the same language as the settings and agenda rows.
 */
@Composable
private fun LinhaPergunta(texto: String, escolhida: Boolean, aoAlternar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (escolhida) Modifier.background(TomAzul.fundo) else Modifier)
            .then(if (escolhida) Modifier.barraLateral(AzulVendanza, 4.dp) else Modifier)
            .toggleable(value = escolhida, role = Role.Checkbox, onValueChange = { aoAlternar() })
            .heightIn(min = 60.dp)
            .padding(start = if (escolhida) 14.dp else 18.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = if (escolhida) TomAzul.tinta else Papel,
            border = if (escolhida) null else BorderStroke(2.dp, TextoSecundario),
            modifier = Modifier.size(28.dp),
        ) {
            if (escolhida) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icones.Visto, contentDescription = null, tint = Papel, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(texto, style = MaterialTheme.typography.bodyLarge, color = AzulNoite, modifier = Modifier.weight(1f))
    }
}
