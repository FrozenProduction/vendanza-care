package pt.upca.vendanzacare.repositories

import android.content.Context
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question
import pt.upca.vendanzacare.services.local.AssetsContentParser
import pt.upca.vendanzacare.services.local.GuideContent

/** Loads guides and questions through [AssetsContentParser] on first use and caches them together. */
class AssetsContentRepository(private val context: Context) : ContentRepository {

    private val cache: GuideContent by lazy { AssetsContentParser.read(context) }

    override fun videoPath(video: GuideVideo) = AssetsContentParser.videoFile(context, video)?.absolutePath

    override fun guides(): List<GuideModule> = cache.guides

    override fun guide(id: String): GuideModule? = cache.guide(id)

    override fun questions(): List<Question> = cache.questions
}
