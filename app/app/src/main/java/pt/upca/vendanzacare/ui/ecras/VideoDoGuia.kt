package pt.upca.vendanzacare.ui.ecras

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import pt.upca.vendanzacare.dados.Conteudo
import pt.upca.vendanzacare.dominio.VideoGuia
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.componentes.BotaoSecundario
import pt.upca.vendanzacare.ui.componentes.IconeEmQuadrado
import pt.upca.vendanzacare.ui.componentes.Icones
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.Tom
import pt.upca.vendanzacare.ui.tema.TomTurquesa
import pt.upca.vendanzacare.ui.tema.TurquesaCuidado

/**
 * The video of a guide as a compact tinted banner, not a heavy white card: it is an optional extra on a
 * reading page, and a full card for a 40 px link pushed the actual chapters below the fold.
 */
@Composable
internal fun VideoDoGuia(video: VideoGuia, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ficheiro = Conteudo.ficheiroVideo(context, video)
    val t = LocalTextos.current
    val forma = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = forma,
        color = TomTurquesa.fundo,
        border = BorderStroke(1.dp, TurquesaCuidado.copy(alpha = 0.25f)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconeEmQuadrado(Icones.Imagem, Tom(Papel, TomTurquesa.tinta), tamanho = 36.dp)
                Spacer(Modifier.width(12.dp))
                Text(t.videoTitulo, style = MaterialTheme.typography.titleSmall, color = AzulNoite)
            }
            Spacer(Modifier.height(10.dp))
            if (ficheiro == null) {
                Text(t.semVideo, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
            } else {
                var aberto by remember(ficheiro) { mutableStateOf(false) }
                BotaoSecundario(if (aberto) t.fecharVideo else t.verVideo, { aberto = !aberto }, tom = TomTurquesa)
                if (aberto) {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().clip(forma).background(AzulNoite)) {
                        AndroidView(
                            factory = { c ->
                                VideoView(c).apply {
                                    setMediaController(MediaController(c).also { it.setAnchorView(this) })
                                    setVideoPath(ficheiro.absolutePath)
                                    start()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                            onRelease = { it.stopPlayback() },
                        )
                    }
                }
            }
        }
    }
}
