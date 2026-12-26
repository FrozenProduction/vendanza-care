package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.domain.SubtitleCue
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question

/** Provides guide content, local video URIs, subtitles and consultation questions to the UI. */
interface ContentRepository {
    fun videoPath(video: GuideVideo): String?
    fun subtitles(video: GuideVideo, language: String = AppLanguages.PT): List<SubtitleCue> = emptyList()

    fun guides(language: String = AppLanguages.PT): List<GuideModule>
    fun guide(id: String, language: String = AppLanguages.PT): GuideModule?
    fun questions(language: String = AppLanguages.PT): List<Question>
}
