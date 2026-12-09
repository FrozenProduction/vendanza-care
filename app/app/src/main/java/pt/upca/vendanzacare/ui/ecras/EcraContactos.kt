package pt.upca.vendanzacare.ui.ecras

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.UUID
import pt.upca.vendanzacare.dominio.Contacto
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.componentes.ALVO
import pt.upca.vendanzacare.ui.componentes.BotaoContorno
import pt.upca.vendanzacare.ui.componentes.BotaoOuvirCompacto
import pt.upca.vendanzacare.ui.componentes.BotaoPrincipal
import pt.upca.vendanzacare.ui.componentes.BotaoRedondo
import pt.upca.vendanzacare.ui.componentes.BotaoSecundario
import pt.upca.vendanzacare.ui.componentes.Cabecalho
import pt.upca.vendanzacare.ui.componentes.CaixaDestaque
import pt.upca.vendanzacare.ui.componentes.Dialogo
import pt.upca.vendanzacare.ui.componentes.FolhaAgrupada
import pt.upca.vendanzacare.ui.componentes.IconeEmCirculo
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.componentes.MARGEM
import pt.upca.vendanzacare.ui.componentes.NotaPrivacidade
import pt.upca.vendanzacare.ui.componentes.TituloSeccao
import pt.upca.vendanzacare.ui.componentes.barraLateral
import pt.upca.vendanzacare.ui.discar
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.AzulVendanza
import pt.upca.vendanzacare.ui.tema.EmergenciaBorda
import pt.upca.vendanzacare.ui.tema.EmergenciaFundo
import pt.upca.vendanzacare.ui.tema.EmergenciaTexto
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.Tom
import pt.upca.vendanzacare.ui.tema.TomAzul
import pt.upca.vendanzacare.ui.tema.TomTurquesa
import pt.upca.vendanzacare.ui.tema.textoGrande

/**
 * Emergency numbers, in two groups:
 *
 * - **National**, fixed: 112 (fire brigade, ambulance and police all come through it), SNS 24 and the Centro de
 *   Informação Antivenenos — the one to call after taking too much of a medicine, which is this app's subject.
 * - **The person's own**: the local fire brigade, a relative, the health centre. Local numbers differ from town
 *   to town, so the app does not guess them; the person (or whoever sets up the phone) adds them, typed or
 *   picked from the phone's contacts.
 *
 * Every number opens the dialer pre-filled (no CALL_PHONE permission); picking a contact uses the system
 * picker, which hands over that one number — the app never reads the address book (no READ_CONTACTS).
 *
 * Shape: 112 is a red hero at the top — the one place on this screen that has to be found without reading.
 * Everything else is grouped by kind, so "who can I call" is answered by position before it is read.
 */
@Composable
fun EcraContactos(
    contactos: List<Contacto>,
    aoGuardar: (Contacto) -> Unit,
    aoApagar: (String) -> Unit,
    aoVoltar: () -> Unit,
) {
    val contexto = LocalContext.current
    val t = LocalTextos.current
    var aEditar by remember { mutableStateOf<Contacto?>(null) }
    var semAgenda by remember { mutableStateOf(false) }

    val escolher = rememberLauncherForActivityResult(EscolherTelefone()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val lido = pt.upca.vendanzacare.dados.AgendaTelefone.ler(contexto, uri)
        if (lido == null) {
            semAgenda = true
        } else {
            semAgenda = false
            aEditar = Contacto(id = "", nome = lido.first, numero = lido.second)
        }
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = MARGEM, end = MARGEM, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Cabecalho(t.contactosUrgencia, aoVoltar, lateral = 0.dp) {
                    BotaoOuvirCompacto(
                        (listOf(
                            t.contactosIntro, t.emergencia, "112", t.ligarSns24, t.antivenenos,
                            "800 250 250",
                        ) + contactos.flatMap { listOf(it.nome, it.numero) }).joinToString(". "),
                        "contactos",
                    )
                }
                Text(t.contactosIntro, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
            }

            // 112 first, and as the only red surface on the screen
            item { Cartao112(Modifier.padding(top = 8.dp)) }

            item { TituloSeccao(t.numerosNacionais, Modifier.padding(top = 12.dp)) }
            item {
                FolhaAgrupada {
                    LinhaContacto(
                        titulo = t.sns24,
                        numero = "808 24 24 24",
                        detalhe = t.sns24Texto,
                        icone = Icones.Conversa,
                        tom = TomAzul,
                        acento = TomAzul.tinta,
                    )
                    HorizontalDivider(color = Linha)
                    LinhaContacto(
                        titulo = t.antivenenos,
                        numero = "800 250 250",
                        detalhe = t.antivenenosTexto,
                        icone = Icones.Frasco,
                        tom = TomTurquesa,
                        acento = TomTurquesa.tinta,
                    )
                }
            }

            item { TituloSeccao(t.osMeusContactos, Modifier.padding(top = 12.dp)) }
            if (contactos.isEmpty()) {
                item { Text(t.contactosVazio, style = MaterialTheme.typography.bodyLarge, color = TextoSecundario) }
            } else {
                item {
                    FolhaAgrupada {
                        contactos.forEachIndexed { indice, c ->
                            if (indice > 0) HorizontalDivider(color = Linha)
                            LinhaContacto(
                                titulo = c.nome,
                                numero = c.numero,
                                icone = Icones.Pessoa,
                                tom = TomTurquesa,
                                acento = TomTurquesa.tinta,
                                aoEditar = { aEditar = c },
                            )
                        }
                    }
                }
            }
            if (semAgenda) {
                item { CaixaDestaque(t.semContactos) }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    BotaoPrincipal(
                        texto = t.adicionarContacto,
                        aoTocar = { aEditar = Contacto(id = "", nome = "", numero = "") },
                        icone = Icones.Mais,
                    )
                    BotaoSecundario(
                        texto = t.doTelemovel,
                        aoTocar = { runCatching { escolher.launch(Unit) }.onFailure { semAgenda = true } },
                        icone = Icones.Pessoa,
                    )
                }
            }
            item { NotaPrivacidade(t.contactosSoTelemovel) }
        }
    }

    aEditar?.let { inicial ->
        DialogoContacto(
            inicial = inicial,
            aoGuardar = {
                aoGuardar(it.copy(id = it.id.ifBlank { UUID.randomUUID().toString() }))
                aEditar = null
            },
            aoApagar = {
                aoApagar(inicial.id)
                aEditar = null
            },
            aoFechar = { aEditar = null },
        )
    }
}

/**
 * The 112 block: red surface, 5 dp bar, one big call button. Nothing else on this screen shares the colour,
 * which is what keeps its meaning intact.
 */
@Composable
private fun Cartao112(modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val t = LocalTextos.current
    val forma = MaterialTheme.shapes.large
    Surface(
        onClick = { discar(contexto, "112") },
        modifier = modifier.fillMaxWidth(),
        shape = forma,
        color = EmergenciaFundo,
        border = BorderStroke(1.5.dp, EmergenciaBorda),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .barraLateral(EmergenciaTexto, 5.dp)
                .padding(start = 19.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t.emergencia, style = MaterialTheme.typography.titleMedium, color = EmergenciaTexto)
                Text("112", style = MaterialTheme.typography.headlineMedium, color = EmergenciaTexto)
                Text(t.emergenciaTexto, style = MaterialTheme.typography.bodyMedium, color = EmergenciaTexto)
            }
            Spacer(Modifier.width(12.dp))
            BotaoRedondo(
                Icones.Telefone,
                t.ligarParaDe("112"),
                { discar(contexto, "112") },
                fundo = EmergenciaTexto,
                tinta = Color.White,
            )
        }
    }
}

/** One number as a row inside a grouped sheet: tap anywhere to call. Own contacts also get an edit button. */
@Composable
private fun LinhaContacto(
    titulo: String,
    numero: String,
    icone: ImageVector,
    tom: Tom,
    acento: Color,
    detalhe: String? = null,
    aoEditar: (() -> Unit)? = null,
) {
    val contexto = LocalContext.current
    val t = LocalTextos.current
    val ligar = { discar(contexto, Regras.numeroParaMarcar(numero)) }
    Surface(
        onClick = ligar,
        color = Papel,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .barraLateral(acento, 4.dp)
                .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!textoGrande()) IconeEmCirculo(icone, tom, tamanho = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(titulo, style = MaterialTheme.typography.titleMedium, color = AzulNoite)
                    Text(numero, style = MaterialTheme.typography.titleLarge, color = tom.tinta)
                }
                if (aoEditar != null) BotaoRedondo(Icones.Lapis, t.editarContacto, aoEditar)
                else BotaoRedondo(Icones.Telefone, t.ligarParaDe(titulo), ligar, fundo = tom.fundo, tinta = tom.tinta)
            }
            if (detalhe != null) {
                Spacer(Modifier.height(8.dp))
                Text(detalhe, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
            }
        }
    }
}

/** New or edit. Suggestions fill the name in one tap ("Bombeiros"), the number field opens the phone keypad. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoContacto(
    inicial: Contacto,
    aoGuardar: (Contacto) -> Unit,
    aoApagar: () -> Unit,
    aoFechar: () -> Unit,
) {
    val t = LocalTextos.current
    val novo = inicial.id.isBlank()
    var nome by remember { mutableStateOf(inicial.nome) }
    var numero by remember { mutableStateOf(inicial.numero) }
    var mostrarErro by remember { mutableStateOf(false) }
    val cores = OutlinedTextFieldDefaults.colors(focusedBorderColor = AzulVendanza, focusedLabelColor = AzulVendanza)

    Dialogo(if (novo) t.novoContacto else t.editarContacto, aoFechar) {
        if (novo) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in t.sugestoesContacto) {
                    val escolhida = nome == s
                    Surface(
                        onClick = { nome = s },
                        modifier = Modifier.heightIn(min = ALVO),
                        shape = MaterialTheme.shapes.small,
                        color = if (escolhida) TomTurquesa.tinta else Papel,
                        contentColor = if (escolhida) Papel else AzulNoite,
                        border = if (escolhida) null else BorderStroke(1.dp, Linha),
                    ) {
                        Text(
                            s,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
        OutlinedTextField(
            value = nome,
            onValueChange = { nome = it },
            label = { Text(t.nomeContacto, style = MaterialTheme.typography.bodyMedium) },
            supportingText = { Text(t.nomeContactoAjuda, style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            colors = cores,
            modifier = Modifier.fillMaxWidth(),
        )
        val erro = mostrarErro && !Regras.numeroValido(numero)
        OutlinedTextField(
            value = numero,
            onValueChange = { numero = it },
            label = { Text(t.numero, style = MaterialTheme.typography.bodyMedium) },
            supportingText = {
                Text(if (erro) t.erroNumero else t.numeroAjuda, style = MaterialTheme.typography.bodySmall)
            },
            isError = erro,
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            colors = cores,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!novo) {
            TextButton(modifier = Modifier.sizeIn(minWidth = 56.dp, minHeight = 56.dp), onClick = aoApagar) {
                Text(t.apagarContacto, color = EmergenciaTexto, style = MaterialTheme.typography.labelLarge)
            }
        }
        BotaoPrincipal(t.guardar, {
            if (Regras.numeroValido(numero)) {
                aoGuardar(inicial.copy(nome = nome.trim().ifBlank { numero.trim() }, numero = numero.trim()))
            } else mostrarErro = true
        })
        BotaoContorno(t.cancelar, aoFechar)
    }
}

/** The system's "pick a phone number" screen. Returns one data row the app may read once, or null. */
private class EscolherTelefone : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}
