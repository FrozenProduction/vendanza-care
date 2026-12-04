package pt.upca.vendanzacare.ui.ecras

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import pt.upca.vendanzacare.dominio.VideoGuia
import pt.upca.vendanzacare.ui.componentes.BotaoSecundario
import pt.upca.vendanzacare.ui.componentes.MARGEM
import pt.upca.vendanzacare.dados.Conteudo

@Composable
internal fun VideoDoGuia(video: VideoGuia) {
    val context = LocalContext.current
    val ficheiro = Conteudo.ficheiroVideo(context, video)
    Column(Modifier.fillMaxWidth().padding(horizontal = MARGEM)) {
        if (ficheiro == null) {
            Text("O vídeo ainda não está disponível neste telemóvel. Pode ouvir o guia.")
        } else {
            var aberto by remember(ficheiro) { mutableStateOf(false) }
            BotaoSecundario(if (aberto) "Fechar vídeo" else "Ver vídeo com legendas", { aberto = !aberto })
            if (aberto) AndroidView(factory = { c ->
                VideoView(c).apply {
                    setMediaController(MediaController(c).also { it.setAnchorView(this) })
                    setVideoPath(ficheiro.absolutePath)
                    start()
                }
            }, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f), onRelease = { it.stopPlayback() })
        }
    }
}
