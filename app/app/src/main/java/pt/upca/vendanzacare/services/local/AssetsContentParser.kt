package pt.upca.vendanzacare.services.local

import android.content.Context
import java.io.File
import org.json.JSONObject
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideSection
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question

/** Guides and consultation questions parsed from the bundled JSON assets. */
data class GuideContent(
    val guides: List<GuideModule> = emptyList(),
    val questions: List<Question> = emptyList(),
) {
    fun guide(id: String): GuideModule? = guides.firstOrNull { it.id == id }
}

object AssetsContentParser {

    fun read(context: Context): GuideContent {
        return GuideContent(
            guides = runCatching { readGuides(text(context, "conteudo.json")) }.getOrElse { emptyList() },
            questions = runCatching { readQuestions(text(context, "perguntas.json")) }.getOrElse { emptyList() },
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

    private fun text(context: Context, name: String): String =
        context.assets.open(name).bufferedReader().use { it.readText() }

    private fun readGuides(json: String): List<GuideModule> {
        val list = JSONObject(json).optJSONArray("modulos") ?: return emptyList()
        return (0 until list.length()).map { i ->
            val o = list.getJSONObject(i)
            val sections = o.optJSONArray("seccoes")
            GuideModule(
                id = o.getString("id"),
                title = o.getString("titulo"),
                summary = o.optString("resumo"),
                icon = o.optString("icone", "info"),
                video = o.optJSONObject("video")?.let { v ->
                    fun field(k: String) = if (v.isNull(k)) null else v.getString(k).ifBlank { null }
                    GuideVideo(field("ficheiro"), field("url"),
                        v.optInt("duracaoSegundos").takeIf { it > 0 }, field("legendas"))
                },
                action = o.optString("accao").ifBlank { null },
                sections = if (sections == null) emptyList() else (0 until sections.length()).map { j ->
                    val s = sections.getJSONObject(j)
                    val points = s.optJSONArray("pontos")
                    GuideSection(
                        title = s.getString("titulo"),
                        text = s.optString("texto"),
                        points = if (points == null) emptyList() else (0 until points.length()).map { points.getString(it) },
                        highlight = s.optBoolean("destaque", false),
                    )
                },
            )
        }
    }

    private fun readQuestions(json: String): List<Question> {
        val list = JSONObject(json).optJSONArray("perguntas") ?: return emptyList()
        return (0 until list.length()).map { i ->
            val o = list.getJSONObject(i)
            Question(
                id = o.getString("id"),
                text = o.getString("texto"),
                answer = if (o.isNull("resposta")) null else o.getString("resposta").ifBlank { null },
                approvedByULSBE = o.optBoolean("validadaULSBE", false),
                topic = o.optString("tema", "Geral"),
            )
        }
    }
}
