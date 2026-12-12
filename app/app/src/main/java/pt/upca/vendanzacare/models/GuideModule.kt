package pt.upca.vendanzacare.models

/** One block of a module: a title, a short text, and up to a few bullets. */
data class GuideSection(
    val title: String,
    val text: String,
    val points: List<String> = emptyList(),
    /** Rendered as an alert box — reserved for "call 112" and "stop and ask" content. */
    val highlight: Boolean = false,
)

/** A thematic module. `id` is stable: it is the route argument and the content key. */
data class GuideModule(
    val id: String,
    val title: String,
    val summary: String,
    val icon: String,
    val sections: List<GuideSection>,
    /** Optional action at the end of the guide, such as opening the consultation questions. */
    val action: String? = null,
    val video: GuideVideo? = null,
)

data class GuideVideo(
    val file: String?, val url: String?, val durationSeconds: Int?, val captions: String?,
)
