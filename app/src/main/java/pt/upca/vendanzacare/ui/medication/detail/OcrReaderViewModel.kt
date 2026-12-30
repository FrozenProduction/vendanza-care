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
     * Printed fields replace matching draft fields. Suggested times and dates only fill gaps.
     * A change of brand or ingredient starts a fresh draft before applying the scan.
     */
    fun applyExtraction(extraction: OcrExtraction, today: String = CalendarUtils.day()): MedicationDraft {
        if (!extraction.hasAnyField) return this
        val extractedIngredient = extraction.ingredient.text.trim()
        val brand = extraction.brand.text.trim()
        fun changed(previous: String, scanned: String) =
            previous.isNotBlank() && scanned.isNotBlank() &&
                MedicationRules.normalize(previous.trim()) != MedicationRules.normalize(scanned)

        val newMedicine = changed(name, brand) || changed(ingredient, extractedIngredient) ||
            (brand.isBlank() && ingredient.isBlank() && changed(name, extractedIngredient)) ||
            (name.isBlank() && extractedIngredient.isBlank() && changed(ingredient, brand))
        val draft = if (newMedicine) MedicationDraft() else this
        val extractedName = brand.ifBlank { draft.name.ifBlank { extractedIngredient } }
        val extractedStrength = extraction.strength.text.trim()
        val extractedForm = extraction.form.text.trim()
        val extractedDose = extraction.dose.text.trim()
        val extractedNote = extraction.note.text.trim()
        val validSuggested = MedicationRules.validMinutes(extraction.suggestedTimes)
        val applySuggestedTimes = validSuggested.isNotEmpty() && draft.times.isEmpty()
        val suggestedEndDate = extraction.durationDays
            ?.takeIf { it in 1..365 && draft.endDate.isBlank() }
            ?.let { MedicationRules.addDays(today, (it - 1).coerceAtLeast(0)) }
            ?.takeIf { it.isNotBlank() }
        val applySuggestedEndDate = suggestedEndDate != null
        return draft.copy(
            name = extractedName,
            ingredient = extractedIngredient.ifBlank { draft.ingredient },
            strength = extractedStrength.ifBlank { draft.strength },
            form = extractedForm.ifBlank { draft.form },
            dose = extractedDose.ifBlank { draft.dose },
            note = extractedNote.ifBlank { draft.note },
            times = if (applySuggestedTimes) validSuggested else draft.times,
            suggestedTimesApplied = applySuggestedTimes || draft.suggestedTimesApplied,
            endDate = suggestedEndDate ?: draft.endDate,
            suggestedEndDateApplied = applySuggestedEndDate || draft.suggestedEndDateApplied,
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
