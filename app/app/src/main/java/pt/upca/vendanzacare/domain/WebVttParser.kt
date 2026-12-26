package pt.upca.vendanzacare.domain

/** One timed WebVTT caption block rendered in Compose below the guide video. */
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

/** Minimal pure-Kotlin WebVTT parser for synchronized guide subtitles. */
object WebVttParser {

    private val timingLine = Regex(
        """^\s*(?:(\d{2,}):)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(?:(\d{2,}):)?(\d{2}):(\d{2})[.,](\d{3})""",
    )

    fun parse(raw: String): List<SubtitleCue> {
        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val cues = mutableListOf<SubtitleCue>()
        var i = 0
        while (i < lines.size) {
            val match = timingLine.find(lines[i])
            if (match == null) {
                i += 1
                continue
            }
            val startMs = toMillis(match.groupValues[1], match.groupValues[2], match.groupValues[3], match.groupValues[4])
            val endMs = toMillis(match.groupValues[5], match.groupValues[6], match.groupValues[7], match.groupValues[8])
            i += 1
            val textLines = mutableListOf<String>()
            while (i < lines.size && lines[i].isNotBlank()) {
                textLines += lines[i].trim()
                i += 1
            }
            val text = textLines.joinToString("\n").trim()
            if (text.isNotEmpty() && endMs > startMs) {
                cues += SubtitleCue(startMs, endMs, text)
            }
        }
        return cues
    }

    /** Returns the caption active at [positionMs], or an empty string if none matches. */
    fun activeText(cues: List<SubtitleCue>, positionMs: Long): String {
        if (cues.isEmpty() || positionMs < 0L) return ""
        return cues.firstOrNull { positionMs >= it.startMs && positionMs < it.endMs }?.text.orEmpty()
    }

    private fun toMillis(hours: String, minutes: String, seconds: String, millis: String): Long {
        val h = hours.toLongOrNull() ?: 0L
        val m = minutes.toLongOrNull() ?: 0L
        val s = seconds.toLongOrNull() ?: 0L
        val ms = millis.toLongOrNull() ?: 0L
        return ((h * 60L + m) * 60L + s) * 1000L + ms
    }
}
