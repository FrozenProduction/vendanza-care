package pt.upca.vendanzacare.ui.medication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.MedicationOverlap
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.ReminderScheduler
import pt.upca.vendanzacare.repositories.ResultWrapper

@HiltViewModel
class MedicationViewModel @Inject constructor(
    private val dictionary: BrandDictionary,
    private val medications: MedicationRepository,
    private val doses: DoseRepository,
    private val auth: AuthRepository,
    private val reminders: ReminderScheduler,
) : ViewModel() {

    /** Medication and dose state shared by the home, list and detail screens. */
    data class UiState(
        val list: List<Medication> = emptyList(),
        /** Doses marked taken today, as `MedicationRules.doseKey` keys. */
        val takenDoses: Set<String> = emptySet(),
        val overlaps: List<MedicationOverlap> = emptyList(),
        val day: String = CalendarUtils.day(),
        val uid: String = "",
    )

    private val _state = MutableStateFlow<ResultWrapper<UiState>>(ResultWrapper.Loading)
    val state: StateFlow<ResultWrapper<UiState>> = _state.asStateFlow()

    private val _error = MutableStateFlow<UiError?>(null)
    val error: StateFlow<UiError?> = _error.asStateFlow()

    private val today = MutableStateFlow(CalendarUtils.day())

    fun refreshDay(day: String = CalendarUtils.day()) {
        today.value = day
    }

    init {
        viewModelScope.launch {
            combine(auth.account.map { it.uid }.distinctUntilChanged(), today) { uid, day -> uid to day }
                .collectLatest { (uid, day) ->
                    if ((_state.value as? ResultWrapper.Success)?.data?.uid != uid) {
                        _state.value = ResultWrapper.Loading
                    }
                    combine(medications.observe(uid), doses.observe(uid, day)) { list, takenDoses ->
                        UiState(list, takenDoses, MedicationRules.findOverlaps(list, dictionary), day, uid)
                    }.catch { _state.value = ResultWrapper.Error(UiError.MEDICATION_READ_FAILED) }
                        .collect { _state.value = ResultWrapper.Success(it) }
                }
        }
    }

    fun markDose(day: String, ids: List<String>, time: Int, taken: Boolean) {
        val uid = auth.account.value.uid
        viewModelScope.launch {
            runCatching {
                doses.mark(uid, day, ids.map { MedicationRules.doseKey(it, time) }, taken)
                if (taken && uid == auth.account.value.uid) ids.forEach { reminders.dismissNotification(it, time) }
            }
                .onFailure { _error.value = UiError.DOSE_WRITE_FAILED }
        }
    }

    /** Save through the repository. The observed medication list supplies the updated state. */
    fun save(medication: Medication) {
        val uid = auth.account.value.uid
        viewModelScope.launch {
            runCatching { medications.save(uid, medication) }
                .onFailure { _error.value = UiError.MEDICATION_SAVE_FAILED }
        }
    }

    fun delete(id: String) {
        val uid = auth.account.value.uid
        viewModelScope.launch {
            runCatching { medications.delete(uid, id) }
                .onFailure { _error.value = UiError.MEDICATION_DELETE_FAILED }
        }
    }

    fun clearError() {
        _error.value = null
    }
}
