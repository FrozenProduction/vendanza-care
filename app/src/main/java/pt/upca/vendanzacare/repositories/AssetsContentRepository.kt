package pt.upca.vendanzacare.repositories

import android.content.Context
import java.util.concurrent.ConcurrentHashMap
import pt.upca.vendanzacare.domain.SubtitleCue
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question
import pt.upca.vendanzacare.services.local.AssetsContentParser
import pt.upca.vendanzacare.services.local.GuideContent

/** Loads guides and questions through [AssetsContentParser] per language and caches them. */
class AssetsContentRepository(private val context: Context) : ContentRepository {

    private val cache = ConcurrentHashMap<String, GuideContent>()
    private val subtitleCache = ConcurrentHashMap<String, List<SubtitleCue>>()

    private fun content(language: String): GuideContent {
        val key = AppLanguages.normalize(language)
        return cache.computeIfAbsent(key) { AssetsContentParser.read(context, it) }
    }

    override fun videoPath(video: GuideVideo) = AssetsContentParser.videoUri(context, video)

    override fun subtitles(video: GuideVideo, language: String): List<SubtitleCue> {
        val key = "${AppLanguages.normalize(language)}:${video.captions.orEmpty()}"
        return subtitleCache.computeIfAbsent(key) { AssetsContentParser.subtitles(context, video, language) }
    }

    override fun guides(language: String): List<GuideModule> = content(language).guides

    override fun guide(id: String, language: String): GuideModule? = content(language).guide(id)

    override fun questions(language: String): List<Question> = content(language).questions
}
