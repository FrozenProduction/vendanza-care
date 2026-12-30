package pt.upca.vendanzacare.ui.medication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.AdherenceCalculator
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.CompatibilitySanitizer
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.CompatibilityReport
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.MedicationOverlap
import pt.upca.vendanzacare.models.ReadingSource
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.CompatibilityChecker
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.ReminderScheduler
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.util.stringsFor

@HiltViewModel
class MedicationViewModel internal constructor(
    private val dictionary: BrandDictionary,
    private val medications: MedicationRepository,
    private val doses: DoseRepository,
    private val auth: AuthRepository,
    private val reminders: ReminderScheduler,
    private val compatibilityChecker: CompatibilityChecker = CompatibilityChecker { _, _ -> null },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    @Inject
    constructor(
        dictionary: BrandDictionary,
        medications: MedicationRepository,
        doses: DoseRepository,
        auth: AuthRepository,
        reminders: ReminderScheduler,
        compatibilityChecker: CompatibilityChecker,
    ) : this(dictionary, medications, doses, auth, reminders, compatibilityChecker, Dispatchers.IO)

    /** Medication, overlap and rolling 7-day dose state shared by the home, list and detail screens. */
    data class UiState(
        val list: List<Medication> = emptyList(),
        /** Doses marked taken today, as `MedicationRules.doseKey` keys. */
        val takenDoses: Set<String> = emptySet(),
        val overlaps: List<MedicationOverlap> = emptyList(),
        val day: String = CalendarUtils.day(),
        val uid: String = "",
        /** Doses marked taken across the last 7 days, keyed by ISO date (`YYYY-MM-DD`). */
        val takenLast7Days: Map<String, Set<String>> = emptyMap(),
    )

    private val _state = MutableStateFlow<ResultWrapper<UiState>>(ResultWrapper.Loading)
    val state: StateFlow<ResultWrapper<UiState>> = _state.asStateFlow()

    private val _error = MutableStateFlow<UiError?>(null)
    val error: StateFlow<UiError?> = _error.asStateFlow()

    private val _compatibilityState = MutableStateFlow<ResultWrapper<CompatibilityReport>?>(null)
    val compatibilityState: StateFlow<ResultWrapper<CompatibilityReport>?> = _compatibilityState.asStateFlow()

    private var compatibilityJob: Job? = null

    private val today = MutableStateFlow(CalendarUtils.day())
    private val retryTrigger = MutableStateFlow(0)

    fun refreshDay(day: String = CalendarUtils.day()) {
        today.value = day
    }

    fun retry() {
        retryTrigger.value += 1
    }

    init {
        viewModelScope.launch {
            combine(
                auth.account.map { it.uid }.distinctUntilChanged(),
                today,
                retryTrigger,
            ) { uid, day, _ -> uid to day }
                .collectLatest { (uid, day) ->
                    if ((_state.value as? ResultWrapper.Success)?.data?.uid != uid) {
                        _state.value = ResultWrapper.Loading
                        clearCompatibility()
                    }
                    val cutoff7Days = MedicationRules.addDays(day, -(AdherenceCalculator.WINDOW_DAYS - 1))
                        .ifBlank { day }
                    combine(
                        medications.observe(uid),
                        doses.observe(uid, day),
                        doses.observeFrom(uid, cutoff7Days),
                    ) { list, takenDoses, takenWindow ->
                        val active = list.filter { MedicationRules.isActive(it, day) }
                        UiState(
                            list = list,
                            takenDoses = takenDoses,
                            overlaps = MedicationRules.findOverlaps(active, dictionary),
                            day = day,
                            uid = uid,
                            takenLast7Days = takenWindow,
                        )
                    }.catch { _state.value = ResultWrapper.Error(UiError.MEDICATION_READ_FAILED) }
                        .collect { _state.value = ResultWrapper.Success(it) }
                }
        }
    }

    fun markDose(day: String, ids: List<String>, time: Int, taken: Boolean) {
        val uid = auth.account.value.uid
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) {
                    doses.mark(uid, day, ids.map { MedicationRules.doseKey(it, time) }, taken)
                }
                if (taken && uid == auth.account.value.uid) ids.forEach { reminders.dismissNotification(it, time) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _error.value = UiError.DOSE_WRITE_FAILED
            }
        }
    }

    /** Save through the repository. The observed medication list supplies the updated state. */
    fun save(medication: Medication) {
        val uid = auth.account.value.uid
        clearCompatibility()
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) { medications.save(uid, medication) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _error.value = UiError.MEDICATION_SAVE_FAILED
            }
        }
    }

    fun delete(id: String) {
        val uid = auth.account.value.uid
        clearCompatibility()
        viewModelScope.launch {
            try {
                val existing = withContext(ioDispatcher) {
                    val found = medications.findById(uid, id)
                    medications.delete(uid, id)
                    found
                }
                if (uid == auth.account.value.uid) {
                    existing?.times?.forEach { reminders.dismissNotification(id, it) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _error.value = UiError.MEDICATION_DELETE_FAILED
            }
        }
    }

    /** Runs a sanitized compatibility check, falling back locally when offline or disabled. */
    fun checkCompatibility(language: String, allowCloudAi: Boolean) {
        val current = (_state.value as? ResultWrapper.Success)?.data ?: return
        val active = current.list.filter { MedicationRules.isActive(it, current.day) }
        if (active.size < 2) {
            clearCompatibility()
            return
        }
        compatibilityJob?.cancel()
        _compatibilityState.value = ResultWrapper.Loading
        val day = current.day
        val fallbackLabels = stringsFor(language).compatibilityFallbackLabels()
        compatibilityJob = viewModelScope.launch {
            val report = withContext(ioDispatcher) {
                val now = System.currentTimeMillis()
                val safeInputs = CompatibilitySanitizer.toSafeInputs(active, day)
                val cloudNotes = if (allowCloudAi && safeInputs.size >= 2) {
                    try {
                        compatibilityChecker.check(safeInputs, language)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Throwable) {
                        null
                    }
                } else {
                    null
                }
                if (cloudNotes != null) {
                    CompatibilityReport(
                        notes = CompatibilitySanitizer.mergeOverlaps(cloudNotes, current.overlaps, fallbackLabels),
                        source = ReadingSource.CLOUD_AI,
                        checkedAtMillis = now,
                    )
                } else {
                    CompatibilitySanitizer.localFallbackReport(active, dictionary, day, now, fallbackLabels)
                }
            }
            _compatibilityState.value = ResultWrapper.Success(report)
        }
    }

    fun clearCompatibility() {
        compatibilityJob?.cancel()
        _compatibilityState.value = null
    }

    fun clearError() {
        _error.value = null
    }
}
