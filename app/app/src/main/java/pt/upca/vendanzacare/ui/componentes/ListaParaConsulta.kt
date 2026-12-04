package pt.upca.vendanzacare.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ListaParaConsulta(titulo: String, texto: String, fechar: () -> Unit) {
    AlertDialog(onDismissRequest = fechar, title = { Text(titulo) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                BotaoOuvir(texto, "lista-consulta")
                Text(texto)
            }
        },
        confirmButton = { BotaoSecundario("Fechar", fechar) })
}
