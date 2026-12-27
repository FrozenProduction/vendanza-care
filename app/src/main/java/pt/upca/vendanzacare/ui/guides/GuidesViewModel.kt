package pt.upca.vendanzacare.ui.guides

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import pt.upca.vendanzacare.domain.SubtitleCue
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.ContentRepository
import pt.upca.vendanzacare.repositories.ResultWrapper

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GuidesViewModel internal constructor(
    private val content: ContentRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    @Inject
    constructor(content: ContentRepository) : this(content, Dispatchers.IO)

    data class UiState(
        val guides: List<GuideModule> = emptyList(),
        val questions: List<Question> = emptyList(),
    )

    private val language = MutableStateFlow(AppLanguages.PT)

    val state: StateFlow<ResultWrapper<UiState>> = language
        .flatMapLatest { lang ->
            flow<ResultWrapper<UiState>> {
                emit(ResultWrapper.Success(UiState(content.guides(lang), content.questions(lang))))
            }.catch {
                emit(ResultWrapper.Error(UiError.CONTENT_UNAVAILABLE))
            }.flowOn(ioDispatcher)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ResultWrapper.Loading)

    fun setLanguage(code: String) {
        language.value = AppLanguages.normalize(code)
    }

    fun videoPath(video: GuideVideo) = content.videoPath(video)

    fun subtitles(video: GuideVideo, language: String = this.language.value): List<SubtitleCue> =
        content.subtitles(video, language)
}
