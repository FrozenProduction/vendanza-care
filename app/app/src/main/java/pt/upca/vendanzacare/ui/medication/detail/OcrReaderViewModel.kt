package pt.upca.vendanzacare.ui.medication.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.domain.MedicationExtractor
import pt.upca.vendanzacare.models.OcrExtraction
import pt.upca.vendanzacare.models.OcrLine
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.OcrReader
import pt.upca.vendanzacare.repositories.ResultWrapper

@HiltViewModel
class OcrReaderViewModel @Inject constructor(
    private val reader: OcrReader,
    private val dictionary: BrandDictionary,
) : ViewModel() {

    /** What the detail form shows after a reading. */
    data class Reading(
        val lines: List<OcrLine>,
        val extraction: OcrExtraction,
        /** True when the safety rules found nothing usable and the person must type it. */
        val empty: Boolean,
    )

    private val _state = MutableStateFlow<ResultWrapper<Reading>?>(null)
    val state: StateFlow<ResultWrapper<Reading>?> = _state.asStateFlow()

    private var job: Job? = null

    fun read(photo: android.net.Uri) {
        job?.cancel()
        _state.value = ResultWrapper.Loading
        job = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val lines = reader.read(photo)
                    lines to MedicationExtractor(dictionary.entries).extract(lines)
                }
            }
            ensureActive()
            _state.value = result.fold(
                onSuccess = { (lines, extraction) ->
                    ResultWrapper.Success(
                        Reading(
                            lines = lines,
                            extraction = extraction,
                            empty = extraction.brand.text.isBlank() && extraction.ingredient.text.isBlank(),
                        ),
                    )
                },
                onFailure = {
                    ResultWrapper.Error(UiError.OCR_FAILED)
                },
            )
        }
    }

    fun clear() {
        job?.cancel()
        _state.value = null
    }
}
