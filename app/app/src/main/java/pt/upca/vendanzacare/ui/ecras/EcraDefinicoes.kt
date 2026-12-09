package pt.upca.vendanzacare.ui.ecras

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.Locale
import pt.upca.vendanzacare.R
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.componentes.BotaoContorno
import pt.upca.vendanzacare.ui.componentes.BotaoOuvirCompacto
import pt.upca.vendanzacare.ui.componentes.BotaoPrincipal
import pt.upca.vendanzacare.ui.componentes.BotaoRedondo
import pt.upca.vendanzacare.ui.componentes.Dialogo
import pt.upca.vendanzacare.ui.componentes.FolhaAgrupada
import pt.upca.vendanzacare.ui.componentes.IconeEmCirculo
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.componentes.Ligacao
import pt.upca.vendanzacare.ui.componentes.MARGEM
import pt.upca.vendanzacare.ui.componentes.NotaPrivacidade
import pt.upca.vendanzacare.ui.componentes.TituloEcra
import pt.upca.vendanzacare.ui.componentes.TituloSeccao
import pt.upca.vendanzacare.ui.componentes.barraLateral
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.AzulVendanza
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.TomAzul

/**
 * Definições replaced Ajuda. The emergency contacts did not move here — they are already on Início, one tap
 * from anywhere the person lands, and duplicating the red band in two tabs makes neither of them special.
 *
 * Guests edit their local details here. Signed-in users open the account screen to update their profile.
 *
 * Choices are radio rows inside a grouped sheet, each showing what it does ("Aa" at that size). Apple
 * Health / NHS settings geometry: one sheet per topic, full-bleed rows, hairlines between them, and a solid
 * blue bar on the selected row — the selection is legible even in grayscale, not only by fill colour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EcraDefinicoes(
    convidado: Boolean,
    email: String,
    aoAbrirConta: () -> Unit,
    escala: Float,
    aoMudarEscala: (Float) -> Unit,
    idioma: String,
    aoMudarIdioma: (String) -> Unit,
    nome: String,
    aoMudarNome: (String) -> Unit,
    nascimento: String,
    aoMudarNascimento: (String) -> Unit,
) {
    val t = LocalTextos.current
    val contexto = LocalContext.current
    var calendarioAberto by remember { mutableStateOf(false) }

    val versao = remember {
        runCatching {
            contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = MARGEM, end = MARGEM, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TituloEcra(t.definicoes, lateral = 0.dp) {
            BotaoOuvirCompacto(
                listOf(
                    t.definicoes, t.perfilConta, nome, Regras.dataCurta(nascimento), email,
                    t.tamanhoTexto, t.idiomaTitulo, t.sobreTexto,
                ).joinToString(". "),
                "definicoes",
            )
        }

        // ---- perfil -------------------------------------------------------
        TituloSeccao(t.perfilConta)
        FolhaAgrupada {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(TomAzul.fundo)
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(nome)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    if (nome.isBlank()) {
                        // nothing typed yet: say what the name is for instead of echoing the field's label
                        Text(t.oSeuNomeAjuda, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
                    } else {
                        Text(nome, style = MaterialTheme.typography.titleLarge, color = AzulNoite)
                    }
                    if (nascimento.isNotBlank()) {
                        Text(Regras.dataCurta(nascimento), style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
                    }
                    if (!convidado && email.isNotBlank()) {
                        Text(email, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
                    }
                }
            }
            if (convidado) {
                HorizontalDivider(color = Linha)
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = nome,
                        onValueChange = aoMudarNome,
                        label = { Text(t.oSeuNome, style = MaterialTheme.typography.bodyMedium) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        shape = MaterialTheme.shapes.small,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AzulVendanza, focusedLabelColor = AzulVendanza),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Surface(
                        onClick = { calendarioAberto = true },
                        shape = MaterialTheme.shapes.small,
                        color = Papel,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp),
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icones.Calendario, contentDescription = null, tint = AzulVendanza)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.dataNascimento, style = MaterialTheme.typography.labelMedium, color = TextoSecundario)
                                Text(
                                    if (nascimento.isBlank()) t.escolherData else Regras.dataCurta(nascimento),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = AzulNoite,
                                )
                            }
                            Icon(Icones.Seguinte, contentDescription = null, tint = TextoSecundario)
                        }
                    }
                }
            }
            HorizontalDivider(color = Linha)
            Box(Modifier.padding(horizontal = 18.dp)) {
                Ligacao(if (convidado) t.abrirConta else t.gerirConta, aoAbrirConta, Icones.Pessoa)
            }
        }

        // ---- texto --------------------------------------------------------
        TituloSeccao(t.tamanhoTexto, Modifier.padding(top = 8.dp))
        Text(t.exemploTexto, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
        val tamanhos = listOf(
            Triple(1f, t.normal, MaterialTheme.typography.bodyMedium),
            Triple(1.3f, t.grande, MaterialTheme.typography.titleLarge),
            Triple(1.6f, t.muitoGrande, MaterialTheme.typography.headlineMedium),
            Triple(pt.upca.vendanzacare.ui.tema.ESCALA_MAXIMA, t.duzentos, MaterialTheme.typography.displaySmall),
        )
        GrupoEscolha {
            for ((valor, rotulo, amostra) in tamanhos) {
                LinhaEscolha(
                    selecionado = escala == valor,
                    rotulo = rotulo,
                    aoTocar = { aoMudarEscala(valor) },
                    inicio = { Amostra(t.amostra, amostra) },
                )
            }
        }

        // ---- idioma -------------------------------------------------------
        TituloSeccao(t.idiomaTitulo, Modifier.padding(top = 8.dp))
        GrupoEscolha {
            LinhaEscolha(idioma == "pt", t.portugues, { aoMudarIdioma("pt") }) {
                Amostra("pt".uppercase(Locale.ROOT), MaterialTheme.typography.labelLarge)
            }
            LinhaEscolha(idioma == "en", t.ingles, { aoMudarIdioma("en") }) {
                Amostra("en".uppercase(Locale.ROOT), MaterialTheme.typography.labelLarge)
            }
        }

        // ---- sobre --------------------------------------------------------
        TituloSeccao(t.sobre, Modifier.padding(top = 8.dp))
        FolhaAgrupada {
            Column(Modifier.padding(20.dp)) {
                // the vertical lockup, as the manual places it on a cover; its white ground matches the sheet
                Image(
                    painter = painterResource(R.drawable.marca_vertical),
                    contentDescription = t.marca,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(132.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(t.sobreTexto, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
                Spacer(Modifier.height(12.dp))
                Text(String.format(t.versao, versao), style = MaterialTheme.typography.labelMedium, color = TextoSecundario)
            }
        }
        NotaPrivacidade(t.listaSoTelemovel, Modifier.padding(top = 4.dp))
    }

    if (calendarioAberto) {
        val partes = nascimento.split("-")
        var dia by rememberSaveable { mutableStateOf(partes.getOrNull(2).orEmpty()) }
        var mes by rememberSaveable { mutableStateOf(partes.getOrNull(1).orEmpty()) }
        var ano by rememberSaveable { mutableStateOf(partes.firstOrNull().orEmpty()) }
        val anoAtual = Calendar.getInstance().get(Calendar.YEAR)
        val iso = dataIso("${dia.padStart(2, '0')}/${mes.padStart(2, '0')}/$ano")
            ?.takeIf { ano.toIntOrNull() in 1900..anoAtual }
        Dialogo(t.dataNascimento, { calendarioAberto = false }) {
            CampoData(t.dia, dia, 1..31, 2) { dia = it }
            CampoData(t.mes, mes, 1..12, 2) { mes = it }
            CampoData(t.ano, ano, 1900..anoAtual, 4) { ano = it }
            BotaoPrincipal(t.guardar, { iso?.let(aoMudarNascimento); calendarioAberto = false }, ativo = iso != null)
            BotaoContorno(t.cancelar, { calendarioAberto = false })
        }
    }
}

@Composable
private fun CampoData(rotulo: String, valor: String, intervalo: IntRange, digitos: Int, mudar: (String) -> Unit) {
    val t = LocalTextos.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            valor,
            { if (it.length <= digitos && it.all(Char::isDigit)) mudar(it) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            label = { Text(rotulo, style = MaterialTheme.typography.bodyMedium) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        val atual = valor.toIntOrNull()
        BotaoRedondo(Icones.Menos, "${t.diminuir} $rotulo", {
            mudar(((atual?.minus(1) ?: intervalo.last).coerceIn(intervalo)).toString())
        })
        BotaoRedondo(Icones.Mais, "${t.aumentar} $rotulo", {
            mudar(((atual?.plus(1) ?: intervalo.first).coerceIn(intervalo)).toString())
        })
    }
}

/** Initials when there is a name, a person outline when there is not. */
@Composable
private fun Avatar(nome: String) {
    val iniciais = nome.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .let { p -> (p.firstOrNull()?.take(1).orEmpty() + if (p.size > 1) p.last().take(1) else "").uppercase() }
    if (iniciais.isBlank()) {
        IconeEmCirculo(Icones.Pessoa, TomAzul, tamanho = 64.dp)
    } else {
        Box(
            Modifier
                .size(64.dp)
                .background(AzulVendanza, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(iniciais, style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
    }
}

/** One sheet, zero outer padding, hairline between rows: the group is the object, not the individual row. */
@Composable
private fun GrupoEscolha(conteudo: @Composable () -> Unit) {
    FolhaAgrupada {
        Column(Modifier.selectableGroup()) { conteudo() }
    }
}

@Composable
private fun Amostra(texto: String, estilo: TextStyle) {
    Box(Modifier.widthIn(min = 56.dp), contentAlignment = Alignment.CenterStart) {
        Text(texto, style = estilo, color = AzulNoite)
    }
}

/**
 * A radio row: what it is on the left, the name, and a radio dot. The whole row is the target. Selected rows
 * get the tint **and** a 4 dp blue bar, so the state survives a grayscale screenshot or a colour-blind reader.
 */
@Composable
private fun LinhaEscolha(
    selecionado: Boolean,
    rotulo: String,
    aoTocar: () -> Unit,
    inicio: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selecionado) Modifier.background(TomAzul.fundo) else Modifier)
            .then(if (selecionado) Modifier.barraLateral(AzulVendanza, 4.dp) else Modifier)
            .selectable(selected = selecionado, role = Role.RadioButton, onClick = aoTocar)
            .heightIn(min = 64.dp)
            .padding(start = if (selecionado) 14.dp else 18.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        inicio()
        Spacer(Modifier.width(10.dp))
        Text(
            rotulo,
            style = MaterialTheme.typography.titleSmall,
            color = if (selecionado) AzulVendanza else AzulNoite,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .size(26.dp)
                .background(if (selecionado) AzulVendanza else Papel, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selecionado) {
                Box(
                    Modifier
                        .size(10.dp)
                        .background(Papel, CircleShape),
                )
            } else {
                Surface(shape = CircleShape, color = Papel, border = BorderStroke(2.dp, TextoSecundario), modifier = Modifier.size(26.dp)) {}
            }
        }
    }
}
