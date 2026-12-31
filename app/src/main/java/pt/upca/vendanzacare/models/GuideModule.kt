package pt.upca.vendanzacare.models

/** One block of a module: a title, a short text, and up to a few bullets. */
data class GuideSection(
    val title: String,
    val text: String,
    val points: List<String> = emptyList(),
    /** Rendered as an alert box for urgent or safety-critical guidance. */
    val highlight: Boolean = false,
)

data class GuideChecklist(val title: String, val items: List<String>)

data class QuizQuestion(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class GuideQuiz(val title: String, val questions: List<QuizQuestion>)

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
    val checklist: GuideChecklist? = null,
    val quiz: GuideQuiz? = null,
)

data class GuideVideo(
    val file: String?, val url: String?, val durationSeconds: Int?, val captions: String?,
)
