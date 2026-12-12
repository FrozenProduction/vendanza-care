package pt.upca.vendanzacare.ui.guides

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.GuideVideo
import pt.upca.vendanzacare.models.Question
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.ContentRepository
import pt.upca.vendanzacare.repositories.ResultWrapper

@HiltViewModel
class GuidesViewModel @Inject constructor(
    private val content: ContentRepository,
) : ViewModel() {

    data class UiState(
        val guides: List<GuideModule> = emptyList(),
        val questions: List<Question> = emptyList(),
    )

    val state: StateFlow<ResultWrapper<UiState>> = flow<ResultWrapper<UiState>> {
        emit(ResultWrapper.Success(UiState(content.guides(), content.questions())))
    }.catch {
        emit(ResultWrapper.Error(UiError.CONTENT_UNAVAILABLE))
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.Eagerly, ResultWrapper.Loading)

    fun videoPath(video: GuideVideo) = content.videoPath(video)
}
