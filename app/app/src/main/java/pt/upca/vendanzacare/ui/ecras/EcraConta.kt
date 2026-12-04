package pt.upca.vendanzacare.ui.ecras

import android.util.Patterns
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.dados.EspacoLocal
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.dados.auth.Conta
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.ui.componentes.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EcraConta(repo: AuthRepository, conta: Conta, aoVoltar: () -> Unit) {
    val convidado = conta.uid == EspacoLocal.CONVIDADO
    var registo by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var nome by rememberSaveable(conta.nomeUtilizador) { mutableStateOf(conta.nomeUtilizador) }
    var data by rememberSaveable(conta.dataNascimento) { mutableStateOf(Regras.dataCurta(conta.dataNascimento)) }
    var aviso by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    val titulo = if (!convidado) "A minha conta" else if (registo) "Criar conta" else "Entrar"
    val instrucao = if (convidado) "Pode continuar como convidado sem internet. Para entrar pela primeira vez, precisa de ligação."
        else "O nome e a data de nascimento identificam a pessoa a quem pertence a lista. A medicação fica neste telemóvel."
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MARGEM),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Cabecalho(titulo, aoVoltar)
        Text(instrucao)
        BotaoOuvir(listOf(titulo, instrucao, conta.email, nome, data, aviso, conta.aviso).joinToString(". "), "conta")
        if (repo.permiteLogin) {
            if (convidado) {
                OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("E-mail") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                OutlinedTextField(senha, { senha = it }, Modifier.fillMaxWidth(), label = { Text("Palavra-passe") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            } else Text(conta.email)
            if (registo || !convidado) {
                OutlinedTextField(nome, { nome = it.take(120) }, Modifier.fillMaxWidth(), label = { Text("Nome") })
                OutlinedTextField(data, { data = it }, Modifier.fillMaxWidth(), label = { Text("Data de nascimento") },
                    supportingText = { Text("Dia/mês/ano, por exemplo 12/03/1948") }, singleLine = true)
            }
            if (ocupado) Text("Aguarde…") else {
                BotaoPrincipal(if (convidado) titulo else "Guardar perfil", {
                    val iso = dataIso(data)
                    aviso = when {
                        convidado && !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Escreva um e-mail válido."
                        convidado && (senha.isEmpty() || (registo && senha.length < 6)) -> "Escreva a palavra-passe. Ao criar conta, use pelo menos 6 caracteres."
                        (registo || !convidado) && nome.isBlank() -> "Escreva o seu nome."
                        (registo || !convidado) && iso == null -> "Verifique o dia, o mês e o ano de nascimento."
                        else -> ""
                    }
                    if (aviso.isEmpty()) {
                        ocupado = true
                        val fim: (String?) -> Unit = { erro ->
                            ocupado = false
                            aviso = erro ?: "Dados guardados."
                            if (erro == null) senha = ""
                        }
                        when {
                            !convidado -> repo.guardarPerfil(nome, iso!!, fim)
                            registo -> repo.registar(email, senha, nome, iso!!, fim)
                            else -> repo.entrar(email, senha, fim)
                        }
                    }
                })
                if (convidado) BotaoSecundario(if (registo) "Já tenho conta" else "Criar uma conta", {
                    registo = !registo
                    aviso = ""
                    senha = ""
                })
            }
        } else Text("As contas estão indisponíveis nesta instalação.")
        if (aviso.isNotBlank()) Text(aviso)
        if (conta.aviso.isNotBlank()) Text(conta.aviso)
        if (convidado) BotaoSecundario("Continuar como convidado", aoVoltar)
        else BotaoSecundario("Sair da conta", repo::sair)
    }
}

private fun dataIso(texto: String): String? {
    if (!texto.matches(Regex("[0-9]{2}/[0-9]{2}/[0-9]{4}"))) return null
    val formato = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply { isLenient = false }
    val data = runCatching { formato.parse(texto) }.getOrNull() ?: return null
    if (data.after(Date())) return null
    return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(data)
}
