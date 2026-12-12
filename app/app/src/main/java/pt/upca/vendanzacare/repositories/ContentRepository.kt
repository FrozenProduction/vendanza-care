package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question

/** Provides guide content, local video paths and consultation questions to the UI. */
interface ContentRepository {
    fun videoPath(video: GuideVideo): String?

    fun guides(): List<GuideModule>
    fun guide(id: String): GuideModule?
    fun questions(): List<Question>
}
