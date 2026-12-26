package pt.upca.vendanzacare.ui.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

class TtsReader(context: Context?, initialLanguage: String = "pt") {

    private var engine: TextToSpeech? = null
    private var pending: String? = null
    private var started = false
    private var targetLanguage = normalizeLanguage(initialLanguage)

    /** False when the device cannot initialise a local voice for the active language. */
    var available by mutableStateOf(true)
        private set

    /** Identifies the active narration so the initiating button can offer to stop it. */
    var speaking by mutableStateOf<String?>(null)
        private set

    private var pendingKey: String? = null
    private val main = Handler(Looper.getMainLooper())

    init {
        if (context != null) engine = TextToSpeech(
            context.applicationContext,
            TextToSpeech.OnInitListener { state ->
                started = true
                val tts = engine
                if (state != TextToSpeech.SUCCESS || tts == null) {
                    available = false
                } else {
                    applyVoice(tts)
                    tts.setSpeechRate(0.92f)
                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) = Unit
                        override fun onDone(id: String?) = finished(id)
                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) = finished(id)
                        override fun onStop(id: String?, interrupted: Boolean) = finished(id)
                    })
                    val text = pending
                    val key = pendingKey
                    pending = null
                    pendingKey = null
                    if (text != null) speak(text, key ?: text)
                }
            },
        )
    }

    /** Switches the offline speech voice between Portuguese ("pt") and English ("en"). */
    fun setLanguage(language: String) {
        val normalized = normalizeLanguage(language)
        if (normalized == targetLanguage && started) return
        targetLanguage = normalized
        stop()
        if (started) applyVoice(engine)
    }

    private fun applyVoice(tts: TextToSpeech?) {
        if (tts == null) {
            available = false
            return
        }
        val candidates = tts.voices.orEmpty().filter {
            !it.isNetworkConnectionRequired &&
                "notInstalled" !in it.features.orEmpty() &&
                it.locale.language == targetLanguage
        }
        val local = when (targetLanguage) {
            "en" -> candidates.sortedByDescending {
                when (it.locale.country) {
                    "GB" -> 2
                    "US" -> 1
                    else -> 0
                }
            }.firstOrNull()
            else -> candidates.sortedByDescending { it.locale.country == "PT" }.firstOrNull()
        }
        available = local != null && tts.setVoice(local) == TextToSpeech.SUCCESS
    }

    /** @param key identifies the button that asked, so only that one shows "Stop". */
    fun speak(text: String, key: String = text) {
        if (text.isBlank() || !available) return
        val tts = engine
        speaking = key
        if (tts == null || !started) {
            pending = text
            pendingKey = key
            return
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, key)
    }

    fun stop() {
        pending = null
        pendingKey = null
        speaking = null
        engine?.stop()
    }

    // Dispatch speech callbacks to the main thread before updating Compose state.
    private fun finished(id: String?) {
        main.post { if (speaking == id) speaking = null }
    }

    fun close() {
        pending = null
        speaking = null
        engine?.stop()
        engine?.shutdown()
        engine = null
    }

    private companion object {
        fun normalizeLanguage(language: String): String = if (language == "en") "en" else "pt"
    }
}

val LocalTtsReader = staticCompositionLocalOf<TtsReader> { error("Speech reader is missing") }

@Composable
fun rememberTtsReader(language: String = "pt"): TtsReader {
    val context = LocalContext.current
    val reader = remember { TtsReader(context, language) }
    LaunchedEffect(reader, language) { reader.setLanguage(language) }
    DisposableEffect(reader) {
        onDispose { reader.close() }
    }
    return reader
}
