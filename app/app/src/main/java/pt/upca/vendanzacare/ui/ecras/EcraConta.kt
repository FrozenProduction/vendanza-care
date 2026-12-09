package pt.upca.vendanzacare.ui.ecras

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.dominio.ResultWrapper
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.componentes.*
import pt.upca.vendanzacare.ui.tema.AvisoFundo
import pt.upca.vendanzacare.ui.tema.AvisoTexto
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.EmergenciaFundo
import pt.upca.vendanzacare.ui.tema.EmergenciaTexto
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.Tom
import pt.upca.vendanzacare.ui.tema.TomAzul
import pt.upca.vendanzacare.ui.tema.TomVerde
import pt.upca.vendanzacare.ui.vm.ContaViewModel

@Composable
fun EcraConta(
    aoVoltar: () -> Unit,
    viewModel: ContaViewModel = hiltViewModel(),
) {
    val t = LocalTextos.current
    val conta by viewModel.conta.collectAsStateWithLifecycle()
    val resultado by viewModel.resultado.collectAsStateWithLifecycle()
    val convidado = viewModel.eConvidado(conta)

    var registo by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var nome by rememberSaveable(conta.nomeUtilizador) { mutableStateOf(conta.nomeUtilizador) }
    var data by rememberSaveable(conta.dataNascimento) { mutableStateOf(Regras.dataCurta(conta.dataNascimento)) }
    var avisoValidacao by remember { mutableStateOf("") }
    var mostrarSenha by remember { mutableStateOf(false) }

    val ocupado = resultado is ResultWrapper.Loading
    val sucesso = resultado is ResultWrapper.Success
    val aviso = when {
        avisoValidacao.isNotBlank() -> avisoValidacao
        resultado is ResultWrapper.Success -> t.guardado
        resultado is ResultWrapper.Error -> t.mensagemConta(resultado?.message.orEmpty())
        else -> ""
    }

    LaunchedEffect(resultado) {
        if (resultado is ResultWrapper.Success) {
            senha = ""
        }
    }

    val titulo = if (!convidado) t.contaTitulo else if (registo) t.criar else t.entrar
    val instrucao = if (convidado) t.instrucaoConta else t.instrucaoPerfil
    val avisoConta = t.mensagemConta(conta.aviso)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Cabecalho(titulo, aoVoltar) {
            BotaoOuvirCompacto(listOf(titulo, instrucao, conta.email, nome, data, aviso, avisoConta)
                .filter(String::isNotBlank).joinToString(". "), "conta")
        }
        Column(Modifier.padding(start = MARGEM, end = MARGEM, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FolhaAgrupada {
                // tinted instruction strip: what this screen is for, before any field
                Box(Modifier.fillMaxWidth().background(TomAzul.fundo).padding(16.dp)) {
                    Text(instrucao, style = MaterialTheme.typography.bodyLarge, color = AzulNoite)
                }
                HorizontalDivider(color = Linha)
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (viewModel.permiteLogin) {
                        if (convidado) {
                            OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge,
                                label = { Text(t.email, style = MaterialTheme.typography.bodyMedium) },
                                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                            OutlinedTextField(senha, { senha = it }, Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge,
                                label = { Text(t.senha, style = MaterialTheme.typography.bodyMedium) },
                                singleLine = true, visualTransformation = if (mostrarSenha) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { mostrarSenha = !mostrarSenha }) {
                                        Icon(
                                            imageVector = if (mostrarSenha) Icones.OlhoFechado else Icones.Olho,
                                            contentDescription = if (mostrarSenha) t.ocultarSenha else t.mostrarSenha,
                                            tint = TextoSecundario,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                        } else Text(conta.email, style = MaterialTheme.typography.titleMedium)
                        if (registo || !convidado) {
                            OutlinedTextField(nome, { nome = it.take(120) }, Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge, singleLine = true,
                                label = { Text(t.oSeuNome, style = MaterialTheme.typography.bodyMedium) })
                            OutlinedTextField(data, { data = it }, Modifier.fillMaxWidth(),
                                label = { Text(t.dataNascimento, style = MaterialTheme.typography.bodyMedium) },
                                supportingText = { Text(t.dataExemplo, style = MaterialTheme.typography.bodySmall) },
                                textStyle = MaterialTheme.typography.bodyLarge, singleLine = true)
                        }
                        if (aviso.isNotBlank()) Mensagem(aviso,
                            if (sucesso) TomVerde else Tom(EmergenciaFundo, EmergenciaTexto),
                            if (sucesso) Icones.Visto else Icones.Alerta)
                        if (ocupado) CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        BotaoPrincipal(if (convidado) titulo else t.guardarPerfil, {
                            val iso = dataIso(data)
                            viewModel.limparResultado()
                            avisoValidacao = when {
                                convidado && !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> t.erroEmail
                                convidado && (senha.isEmpty() || (registo && senha.length < 6)) -> t.erroSenha
                                (registo || !convidado) && nome.isBlank() -> t.erroPerfilNome
                                (registo || !convidado) && iso == null -> t.erroData
                                else -> ""
                            }
                            if (avisoValidacao.isEmpty()) {
                                when {
                                    !convidado -> viewModel.guardarPerfil(nome, iso!!)
                                    registo -> viewModel.registar(email, senha, nome, iso!!)
                                    else -> viewModel.entrar(email, senha)
                                }
                            }
                        }, ativo = !ocupado)
                        if (convidado && !ocupado) Ligacao(if (registo) t.jaTenhoConta else t.criar, {
                            registo = !registo
                            avisoValidacao = ""
                            viewModel.limparResultado()
                            senha = ""
                            mostrarSenha = false
                        }, Icones.Pessoa)
                    }
                    val alerta = if (viewModel.permiteLogin) avisoConta else t.contasIndisponiveis
                    if (alerta.isNotBlank()) Mensagem(alerta, Tom(AvisoFundo, AvisoTexto), Icones.Informacao)
                }
            }
            if (convidado) {
                Box(Modifier.padding(top = 4.dp)) { Ligacao(t.continuarConvidado, aoVoltar, Icones.Pessoa) }
            } else {
                BotaoContorno(t.sair, viewModel::sair, cor = EmergenciaTexto)
            }
        }
    }
}

internal fun dataIso(texto: String): String? {
    if (!texto.matches(Regex("[0-9]{2}/[0-9]{2}/[0-9]{4}"))) return null
    val formato = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply { isLenient = false }
    val data = runCatching { formato.parse(texto) }.getOrNull() ?: return null
    if (data.after(Date())) return null
    return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(data)
}
