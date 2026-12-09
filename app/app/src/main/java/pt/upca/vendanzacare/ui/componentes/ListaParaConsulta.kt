package pt.upca.vendanzacare.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.TextoSecundario

@Composable
fun ListaParaConsulta(titulo: String, linhas: List<Pair<String, String>>, identidade: String = "", fechar: () -> Unit) {
    val t = LocalTextos.current
    val leitura = (listOf(titulo, identidade) + linhas.flatMap { listOf(it.first, it.second) })
        .filter(String::isNotBlank).joinToString(". ")
    Dialogo(titulo, fechar) {
        if (identidade.isNotBlank()) Text(identidade, style = MaterialTheme.typography.titleMedium)
        BotaoOuvirCompacto(leitura, "lista-consulta")
        for ((nome, detalhe) in linhas) {
            HorizontalDivider(color = Linha)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(nome, style = MaterialTheme.typography.titleMedium)
                if (detalhe.isNotBlank()) Text(detalhe, style = MaterialTheme.typography.bodyLarge, color = TextoSecundario)
            }
        }
        BotaoPrincipal(t.fechar, fechar)
    }
}
