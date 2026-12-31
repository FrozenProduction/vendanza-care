package pt.upca.vendanzacare.services.local

import android.content.Context
import android.net.Uri
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import org.json.JSONObject
import pt.upca.vendanzacare.R
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.domain.GuideQuizRules
import pt.upca.vendanzacare.domain.SubtitleCue
import pt.upca.vendanzacare.domain.WebVttParser
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.GuideChecklist
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideQuiz
import pt.upca.vendanzacare.models.GuideSection
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question
import pt.upca.vendanzacare.models.QuizQuestion

/** Guides and consultation questions parsed from the bundled JSON assets. */
data class GuideContent(
    val guides: List<GuideModule> = emptyList(),
    val questions: List<Question> = emptyList(),
) {
    fun guide(id: String): GuideModule? = guides.firstOrNull { it.id == id }
}

object AssetsContentParser {

    fun read(context: Context, language: String = AppLanguages.PT): GuideContent {
        val english = AppLanguages.normalize(language) == AppLanguages.EN
        val guidesFile = if (english) "conteudo_en.json" else "conteudo.json"
        val questionsFile = if (english) "perguntas_en.json" else "perguntas.json"
        val fallbackTopic = if (english) "General" else "Geral"
        return GuideContent(
            guides = runCatching { readGuides(text(context, guidesFile)) }.getOrElse { emptyList() },
            questions = runCatching { readQuestions(text(context, questionsFile), fallbackTopic) }.getOrElse { emptyList() },
        )
    }

    fun brandDictionary(context: Context): BrandDictionary {
        val json = JSONObject(text(context, "medicamentos_pt.json"))
        return BrandDictionary(json.keys().asSequence().associateWith { brand ->
            val list = json.getJSONArray(brand)
            (0 until list.length()).map(list::getString)
        })
    }

    fun videoFile(context: Context, video: GuideVideo): File? = video.file?.takeIf { it.matches(Regex("[a-zA-Z0-9_-]+[.]mp4")) }
        ?.let { name -> context.getExternalFilesDir("guias")?.let { File(it, name) } }
        ?.takeIf { it.isFile }

    /** Static mapping keeps all bundled guide MP4s reachable under R8 resource shrinking. */
    private val BUNDLED_VIDEOS = mapOf(
        "cirurgia.mp4" to R.raw.guia_cirurgia,
        "comunicacao.mp4" to R.raw.guia_comunicacao,
        "criancas.mp4" to R.raw.guia_criancas,
        "erros.mp4" to R.raw.guia_erros,
        "identificacao.mp4" to R.raw.guia_identificacao,
        "infecoes.mp4" to R.raw.guia_infecoes,
        "medicacao.mp4" to R.raw.guia_medicacao,
        "participacao.mp4" to R.raw.guia_participacao,
        "prevencao.mp4" to R.raw.guia_prevencao,
        "quedas.mp4" to R.raw.guia_quedas,
        "uso-seguro.mp4" to R.raw.guia_uso_seguro,
        "vacinacao.mp4" to R.raw.guia_vacinacao,
    )

    /** Resolves an external video override in `files/guias/` or falls back to bundled `res/raw/`. */
    fun videoUri(context: Context, video: GuideVideo): String? {
        videoFile(context, video)?.let { return Uri.fromFile(it).toString() }
        val fileName = video.file?.takeIf { it.matches(Regex("[a-zA-Z0-9_-]+[.]mp4")) } ?: return null
        val resId = BUNDLED_VIDEOS[fileName] ?: return null
        return "android.resource://${context.packageName}/$resId"
    }

    /** Loads WebVTT cues from `assets/subtitles/<lang>/<file>`, falling back to Portuguese. */
    fun subtitles(context: Context, video: GuideVideo, language: String = AppLanguages.PT): List<SubtitleCue> {
        val fileName = video.captions?.takeIf { it.matches(Regex("[a-zA-Z0-9_-]+[.]vtt")) } ?: return emptyList()
        val lang = AppLanguages.normalize(language)
        val raw = runCatching { text(context, "subtitles/$lang/$fileName") }.getOrNull()
            ?: runCatching { text(context, "subtitles/${AppLanguages.PT}/$fileName") }.getOrNull()
            ?: return emptyList()
        return WebVttParser.parse(raw)
    }

    private fun text(context: Context, name: String): String =
        context.assets.open(name).bufferedReader().use { it.readText() }

    private fun JsonObject.field(key: String) =
        get(key)?.takeUnless { it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }

    private fun JsonObject.strings(key: String) = getAsJsonArray(key)?.map { it.asString }.orEmpty()

    // A malformed optional activity must not suppress the guide or the rest of the catalogue.
    private fun <T> JsonObject.activity(key: String, parse: (JsonObject) -> T?): T? =
        runCatching { getAsJsonObject(key)?.let(parse) }.getOrNull()

    internal fun readGuides(json: String): List<GuideModule> =
        JsonParser.parseString(json).asJsonObject.getAsJsonArray("modulos").map { module ->
            val o = module.asJsonObject
            GuideModule(
                id = o["id"].asString,
                title = o["titulo"].asString,
                summary = o.field("resumo").orEmpty(),
                icon = o.field("icone") ?: "info",
                video = o.getAsJsonObject("video")?.let { v ->
                    GuideVideo(v.field("ficheiro"), v.field("url"),
                        v.field("duracaoSegundos")?.toIntOrNull()?.takeIf { it > 0 }, v.field("legendas"))
                },
                action = o.field("accao"),
                checklist = o.activity("checklist") {
                    val title = it.field("titulo") ?: return@activity null
                    val items = it.strings("itens")
                    if (items.isEmpty() || items.any(String::isBlank)) null else GuideChecklist(title, items)
                },
                quiz = o.activity("quiz", ::readQuiz),
                sections = o.getAsJsonArray("seccoes")?.map { section ->
                    val s = section.asJsonObject
                    GuideSection(
                        title = s["titulo"].asString,
                        text = s.field("texto").orEmpty(),
                        points = s.strings("pontos"),
                        highlight = s["destaque"]?.asBoolean ?: false,
                    )
                }.orEmpty(),
            )
        }

    private fun readQuiz(quiz: JsonObject): GuideQuiz? {
        val questions = quiz.getAsJsonArray("perguntas")?.map {
            val question = it.asJsonObject
            QuizQuestion(
                prompt = question.field("pergunta").orEmpty(),
                options = question.strings("opcoes"),
                correctIndex = question.field("correta")?.toIntOrNull() ?: -1,
                explanation = question.field("explicacao").orEmpty(),
            )
        }.orEmpty()
        return GuideQuiz(quiz.field("titulo").orEmpty(), questions).takeIf(GuideQuizRules::isValid)
    }

    private fun readQuestions(json: String, fallbackTopic: String): List<Question> {
        val list = JSONObject(json).optJSONArray("perguntas") ?: return emptyList()
        return (0 until list.length()).map { i ->
            val o = list.getJSONObject(i)
            Question(
                id = o.getString("id"),
                text = o.getString("texto"),
                answer = if (o.isNull("resposta")) null else o.getString("resposta").ifBlank { null },
                approvedByULSBE = o.optBoolean("validadaULSBE", false),
                topic = o.optString("tema", fallbackTopic),
            )
        }
    }
}
