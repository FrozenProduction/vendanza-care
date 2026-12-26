package pt.upca.vendanzacare.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import pt.upca.vendanzacare.ui.theme.VendanzaCareTheme

@Composable
internal fun PreviewTheme(content: @Composable () -> Unit) {
    val reader = remember { TtsReader(null) }
    CompositionLocalProvider(LocalTtsReader provides reader) {
        VendanzaCareTheme(content = content)
    }
}
