package pt.upca.vendanzacare.ui.medication.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.MedicationExtractor
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.OcrExtraction
import pt.upca.vendanzacare.models.OcrLine
import pt.upca.vendanzacare.models.ReadingSource
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.CloudMedicationReader
import pt.upca.vendanzacare.repositories.OcrReader
import pt.upca.vendanzacare.repositories.ResultWrapper

/** Editable draft values used by the medication wizard so scan merges can be tested deterministically. */
data class MedicationDraft(
    val name: String = "",
    val ingredient: String = "",
    val strength: String = "",
    val form: String = "",
    val dose: String = "",
    val times: List<Int> = emptyList(),
    val note: String = "",
    val suggestedTimesApplied: Boolean = false,
    val endDate: String = "",
    val suggestedEndDateApplied: Boolean = false,
) {
    /**
     * Merges [extraction] into the current draft without ever clearing manually typed fields
     * when a scan returns empty or omits a field.
     */
    fun applyExtraction(extraction: OcrExtraction, today: String = CalendarUtils.day()): MedicationDraft {
        if (!extraction.hasAnyField) return this
        val extractedIngredient = extraction.ingredient.text.trim()
        val extractedName = extraction.brand.text.trim().ifBlank { extractedIngredient }
        val extractedStrength = extraction.strength.text.trim()
        val extractedForm = extraction.form.text.trim()
        val extractedDose = extraction.dose.text.trim()
        val extractedNote = extraction.note.text.trim()
        val validSuggested = extraction.suggestedTimes
            .filter { it in 0 until MedicationRules.MINUTES_PER_DAY }
            .distinct()
            .sorted()
        val applySuggestedTimes = validSuggested.isNotEmpty() && times.isEmpty()
        val suggestedEndDate = extraction.durationDays
            ?.takeIf { it in 1..365 && endDate.isBlank() }
            ?.let { MedicationRules.addDays(today, it) }
            ?.takeIf { it.isNotBlank() }
        val applySuggestedEndDate = suggestedEndDate != null
        return copy(
            name = extractedName.ifBlank { name },
            ingredient = extractedIngredient.ifBlank { ingredient },
            strength = extractedStrength.ifBlank { strength },
            form = extractedForm.ifBlank { form },
            dose = extractedDose.ifBlank { dose },
            note = extractedNote.ifBlank { note },
            times = if (applySuggestedTimes) validSuggested else times,
            suggestedTimesApplied = applySuggestedTimes || suggestedTimesApplied,
            endDate = suggestedEndDate ?: endDate,
            suggestedEndDateApplied = applySuggestedEndDate || suggestedEndDateApplied,
        )
    }
}

@HiltViewModel
class OcrReaderViewModel internal constructor(
    private val reader: OcrReader,
    private val cloudReader: CloudMedicationReader,
    private val dictionary: BrandDictionary,
    private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        reader: OcrReader,
        cloudReader: CloudMedicationReader,
        dictionary: BrandDictionary,
    ) : this(reader, cloudReader, dictionary, Dispatchers.IO)

    /** What the detail wizard shows after a hybrid cloud/on-device reading. */
    data class Reading(
        val lines: List<OcrLine>,
        val extraction: OcrExtraction,
        /** True when neither cloud AI nor on-device safety rules found usable fields. */
        val empty: Boolean,
        val source: ReadingSource,
    )

    private val _state = MutableStateFlow<ResultWrapper<Reading>?>(null)
    val state: StateFlow<ResultWrapper<Reading>?> = _state.asStateFlow()

    private var job: Job? = null

    fun read(photoUri: String, allowCloudAi: Boolean = true) {
        job?.cancel()
        _state.value = ResultWrapper.Loading
        job = viewModelScope.launch {
            val outcome = withContext(ioDispatcher) { readHybrid(photoUri, allowCloudAi) }
            ensureActive()
            _state.value = outcome
        }
    }

    private suspend fun readHybrid(photoUri: String, allowCloudAi: Boolean): ResultWrapper<Reading> {
        var cloudPartial: OcrExtraction? = null
        if (allowCloudAi) {
            val cloudResult = try {
                cloudReader.read(photoUri)
            } catch (_: TimeoutCancellationException) {
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                null
            }
            if (cloudResult != null && cloudResult.hasIdentity) {
                return ResultWrapper.Success(
                    Reading(
                        lines = emptyList(),
                        extraction = cloudResult,
                        empty = false,
                        source = ReadingSource.CLOUD_AI,
                    ),
                )
            }
            if (cloudResult != null && cloudResult.hasAnyField) {
                cloudPartial = cloudResult
            }
        }

        return try {
            val lines = reader.read(photoUri)
            val local = MedicationExtractor(dictionary.entries).extract(lines)
            when {
                local.hasIdentity -> ResultWrapper.Success(
                    Reading(
                        lines = lines,
                        extraction = local,
                        empty = false,
                        source = ReadingSource.ON_DEVICE_OCR,
                    ),
                )
                cloudPartial != null -> ResultWrapper.Success(
                    Reading(
                        lines = lines,
                        extraction = cloudPartial,
                        empty = false,
                        source = ReadingSource.CLOUD_AI,
                    ),
                )
                else -> ResultWrapper.Success(
                    Reading(
                        lines = lines,
                        extraction = local,
                        empty = true,
                        source = ReadingSource.ON_DEVICE_OCR,
                    ),
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            if (cloudPartial != null) {
                ResultWrapper.Success(
                    Reading(
                        lines = emptyList(),
                        extraction = cloudPartial,
                        empty = false,
                        source = ReadingSource.CLOUD_AI,
                    ),
                )
            } else {
                ResultWrapper.Error(UiError.OCR_FAILED)
            }
        }
    }

    fun clear() {
        job?.cancel()
        _state.value = null
    }
}
