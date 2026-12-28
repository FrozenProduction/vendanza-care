package pt.upca.vendanzacare.ui.medication.detail

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.ReadingSource
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.components.DeleteMedicationDialog
import pt.upca.vendanzacare.ui.components.Header
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.LocalPhotos
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.navigation.Screen
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader
import pt.upca.vendanzacare.ui.util.PreviewTheme

@Composable
fun MedicationDetailView(
    medication: Medication?,
    onSave: (Medication) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    cloudAiEnabled: Boolean = true,
    ocr: OcrReaderViewModel = hiltViewModel(),
) {
    val t = LocalAppStrings.current
    val photos = LocalPhotos.current
    val reader = LocalTtsReader.current
    val reading by ocr.state.collectAsStateWithLifecycle()
    val key = medication?.id ?: Screen.Medication.NEW_ID
    val editMode = medication != null

    var step by rememberSaveable(key) { mutableIntStateOf(if (editMode) STEP_DETAILS else STEP_PHOTO) }
    var name by rememberSaveable(key) { mutableStateOf(medication?.name.orEmpty()) }
    var ingredient by rememberSaveable(key) { mutableStateOf(medication?.activeIngredient.orEmpty()) }
    var strength by rememberSaveable(key) { mutableStateOf(medication?.strength.orEmpty()) }
    var form by rememberSaveable(key) { mutableStateOf(medication?.form.orEmpty()) }
    var dose by rememberSaveable(key) { mutableStateOf(medication?.dose.orEmpty()) }
    // Save minutes as a comma-separated string so the schedule survives rotation.
    var savedTimes by rememberSaveable(key) { mutableStateOf(medication?.times.orEmpty().joinToString(",")) }
    var suggestedTimesApplied by rememberSaveable(key) { mutableStateOf(false) }
    var firstDoseMinute by rememberSaveable(key) { mutableIntStateOf(medication?.times?.firstOrNull() ?: 8 * 60) }
    var activeIntervalHours by rememberSaveable(key) { mutableIntStateOf(0) }
    var endDate by rememberSaveable(key) { mutableStateOf(medication?.endDate.orEmpty()) }
    var suggestedEndDateApplied by rememberSaveable(key) { mutableStateOf(false) }
    var note by rememberSaveable(key) { mutableStateOf(medication?.note.orEmpty()) }
    var photo by rememberSaveable(key) { mutableStateOf(medication?.photo.orEmpty()) }
    var error by rememberSaveable(key) { mutableStateOf("") }
    var scanStatus by rememberSaveable(key) { mutableStateOf(ScanStatus.NONE) }
    var confirmDelete by remember { mutableStateOf(false) }
    var chooseTime by remember { mutableStateOf(false) }
    var chooseFirstDose by remember { mutableStateOf(false) }
    var chooseEndDate by remember { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var capture by rememberSaveable(key) { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    val busy = preparing || saving || reading is ResultWrapper.Loading
    val times = savedTimes.split(',').mapNotNull { it.toIntOrNull() }.distinct().sorted()

    fun changeTimes(updated: List<Int>) {
        val sorted = updated.distinct().sorted()
        savedTimes = sorted.joinToString(",")
        if (sorted.isEmpty()) suggestedTimesApplied = false
    }

    fun applyInterval(hours: Int, startMinute: Int = firstDoseMinute) {
        activeIntervalHours = hours
        suggestedTimesApplied = false
        changeTimes(MedicationRules.generateIntervalTimes(startMinute, hours))
    }

    fun changeEndDate(updated: String) {
        endDate = updated
        suggestedEndDateApplied = false
    }

    fun navigateToStep(target: Int) {
        if (target == STEP_TIMES && name.trim().length < 2) {
            error = t.invalidName
            step = STEP_DETAILS
            return
        }
        error = ""
        step = target
    }

    fun handleBack() {
        if (!editMode && step > STEP_PHOTO) {
            error = ""
            step -= 1
        } else {
            onBack()
        }
    }

    BackHandler(enabled = !editMode && step > STEP_PHOTO) { handleBack() }

    LaunchedEffect(reading) {
        when (val current = reading) {
            is ResultWrapper.Success -> {
                val merged = MedicationDraft(
                    name = name,
                    ingredient = ingredient,
                    strength = strength,
                    form = form,
                    dose = dose,
                    times = times,
                    note = note,
                    suggestedTimesApplied = suggestedTimesApplied,
                    endDate = endDate,
                    suggestedEndDateApplied = suggestedEndDateApplied,
                ).applyExtraction(current.data.extraction)

                name = merged.name
                ingredient = merged.ingredient
                strength = merged.strength
                form = merged.form
                dose = merged.dose
                savedTimes = merged.times.joinToString(",")
                note = merged.note
                suggestedTimesApplied = merged.suggestedTimesApplied
                endDate = merged.endDate
                suggestedEndDateApplied = merged.suggestedEndDateApplied

                scanStatus = when {
                    current.data.empty -> ScanStatus.EMPTY
                    current.data.source == ReadingSource.CLOUD_AI -> ScanStatus.CLOUD
                    else -> ScanStatus.OFFLINE
                }
                reader.speak(
                    listOf(name, ingredient, strength, form, dose, scanStatus.message(t))
                        .filter(String::isNotBlank)
                        .joinToString(". "),
                    "leitura-caixa",
                )
                if (step == STEP_PHOTO) step = STEP_DETAILS
                ocr.clear()
            }
            is ResultWrapper.Error -> {
                scanStatus = ScanStatus.OCR_ERROR
                if (step == STEP_PHOTO) step = STEP_DETAILS
                ocr.clear()
            }
            else -> Unit
        }
    }

    fun savePhoto(source: Uri) {
        scanStatus = ScanStatus.NONE
        error = ""
        ocr.clear()
        preparing = true
        scope.launch {
            val newItem = withContext(Dispatchers.IO) { photos.importPhoto(source) }
            if (newItem == null) {
                scanStatus = ScanStatus.PHOTO_FAILED
            } else {
                photo = newItem
                ocr.read(newItem, allowCloudAi = cloudAiEnabled)
            }
            preparing = false
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
        val destination = capture.toUri()
        capture = ""
        if (captured) savePhoto(destination) else photos.deleteOwned(destination.toString())
    }
    fun takePhoto() {
        val destination = photos.newCapture()
        capture = destination.toString()
        try {
            camera.launch(destination)
        } catch (_: ActivityNotFoundException) {
            photos.deleteOwned(capture)
            capture = ""
            scanStatus = ScanStatus.NO_CAMERA
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) savePhoto(uri)
    }
    fun chooseFromGallery() {
        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun saveMedication() {
        if (saving) return
        if (name.trim().length < 2) {
            error = t.invalidName
            step = STEP_DETAILS
            return
        }
        val currentPhoto = photo
        val existingPhoto = medication?.photo
        val draftMedication = Medication(
            id = medication?.id ?: UUID.randomUUID().toString(),
            name = name.trim(),
            dose = dose.trim(),
            times = times,
            note = note.trim(),
            photo = currentPhoto.ifEmpty { null },
            activeIngredient = ingredient.trim(),
            strength = strength.trim(),
            form = form.trim(),
            endDate = endDate.trim(),
        )
        if (currentPhoto.isEmpty() || currentPhoto == existingPhoto) {
            onSave(draftMedication)
            onBack()
            return
        }
        saving = true
        scope.launch {
            val confirmedPhoto = withContext(Dispatchers.IO) { photos.confirm(currentPhoto) }
            saving = false
            if (confirmedPhoto == null) {
                error = t.photoFailed
                return@launch
            }
            onSave(draftMedication.copy(photo = confirmedPhoto))
            onBack()
        }
    }

    MedicationDetailViewContent(
        state = MedicationWizardState(
            step = step,
            editMode = editMode,
            name = name,
            ingredient = ingredient,
            strength = strength,
            form = form,
            dose = dose,
            times = times,
            firstDoseMinute = firstDoseMinute,
            endDate = endDate,
            note = note,
            photo = photo,
            scanStatus = scanStatus,
            error = error,
            busy = busy,
            preparing = preparing,
            suggestedTimesApplied = suggestedTimesApplied,
            suggestedEndDateApplied = suggestedEndDateApplied,
        ),
        onBack = ::handleBack,
        onSelectStep = ::navigateToStep,
        onCapture = ::takePhoto,
        onChooseGallery = ::chooseFromGallery,
        onRemovePhoto = {
            photo = ""
            scanStatus = ScanStatus.NONE
            ocr.clear()
        },
        onName = { name = it; error = "" },
        onDose = { dose = it },
        onIngredient = { ingredient = it },
        onStrength = { strength = it },
        onForm = { form = it },
        onNote = { note = it },
        onChangeTimes = {
            activeIntervalHours = 0
            changeTimes(it)
        },
        onChooseTime = { chooseTime = true },
        onChooseFirstDose = { chooseFirstDose = true },
        onSelectInterval = { hours -> applyInterval(hours) },
        onEndDateChange = ::changeEndDate,
        onChooseEndDate = { chooseEndDate = true },
        onSave = ::saveMedication,
        onRequestDelete = { confirmDelete = true },
    )

    if (chooseTime) TimePickerSection(onDismiss = { chooseTime = false }) {
        activeIntervalHours = 0
        changeTimes(times + it)
    }

    if (chooseFirstDose) TimePickerSection(
        onDismiss = { chooseFirstDose = false },
        initialMinute = firstDoseMinute,
        title = t.firstDose,
    ) { picked ->
        firstDoseMinute = picked
        if (activeIntervalHours > 0) {
            applyInterval(activeIntervalHours, startMinute = picked)
        } else {
            changeTimes(times + picked)
        }
    }

    if (chooseEndDate) EndDatePickerDialog(
        initialIso = endDate,
        today = CalendarUtils.day(),
        onDismiss = { chooseEndDate = false },
        onPick = ::changeEndDate,
    )

    if (confirmDelete && medication != null) {
        DeleteMedicationDialog(
            medicationName = medication.name,
            onConfirm = {
                confirmDelete = false
                onDelete(medication.id)
                onBack()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
internal fun MedicationDetailViewContent(
    state: MedicationWizardState,
    onBack: () -> Unit,
    onSelectStep: (Int) -> Unit,
    onCapture: () -> Unit,
    onChooseGallery: () -> Unit,
    onRemovePhoto: () -> Unit,
    onName: (String) -> Unit,
    onDose: (String) -> Unit,
    onIngredient: (String) -> Unit,
    onStrength: (String) -> Unit,
    onForm: (String) -> Unit,
    onNote: (String) -> Unit,
    onChangeTimes: (List<Int>) -> Unit,
    onChooseTime: () -> Unit,
    onChooseFirstDose: () -> Unit,
    onSelectInterval: (Int) -> Unit,
    onEndDateChange: (String) -> Unit,
    onChooseEndDate: () -> Unit,
    onSave: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val t = LocalAppStrings.current
    val scrollState = rememberScrollState()
    val photoMessage = state.scanStatus.message(t)
    val progressText = if (state.preparing) t.savingPhoto else t.readPhoto

    LaunchedEffect(state.step) { scrollState.scrollTo(0) }

    val spokenText = when (state.step) {
        STEP_PHOTO -> listOf(t.photoStep, t.photographyHelp, photoMessage).filter(String::isNotBlank).joinToString(". ")
        STEP_DETAILS -> listOf(
            t.detailsStep, photoMessage, state.name, state.ingredient, state.strength,
            state.form, t.dose, state.dose, state.note, state.error,
        ).filter(String::isNotBlank).joinToString(". ")
        else -> listOf(
            t.timesStep,
            if (state.suggestedTimesApplied && state.times.isNotEmpty()) t.suggestedTimesNotice else "",
            t.timesHelp,
            state.times.joinToString { MedicationRules.formatTime(it) }.ifBlank { t.noTimes },
            if (state.endDate.isNotBlank()) t.takeUntilLabel(MedicationRules.formatDate(state.endDate)) else "",
        ).filter(String::isNotBlank).joinToString(". ")
    }

    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(scrollState)) {
        Header(if (state.editMode) t.edit else t.newMedication, onBack) {
            ListenButton(spokenText, "medicamento-${state.step}")
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = PageMargin, end = PageMargin, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            WizardStepPills(currentStep = state.step, onSelect = onSelectStep, enabled = !state.busy)

            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    val forward = targetState > initialState
                    val slideIn = slideInHorizontally(tween(220)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220))
                    val slideOut = slideOutHorizontally(tween(220)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(180))
                    (slideIn togetherWith slideOut).using(SizeTransform(clip = false))
                },
                label = "wizardStep",
            ) { currentStep ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    when (currentStep) {
                        STEP_PHOTO -> PhotoWizardStep(
                            state = state,
                            photoMessage = photoMessage,
                            progressText = progressText,
                            onCapture = onCapture,
                            onChooseGallery = onChooseGallery,
                            onRemovePhoto = onRemovePhoto,
                            onNext = { onSelectStep(STEP_DETAILS) },
                        )
                        STEP_DETAILS -> DetailsWizardStep(
                            state = state,
                            photoMessage = photoMessage,
                            progressText = progressText,
                            onCapture = onCapture,
                            onChooseGallery = onChooseGallery,
                            onName = onName,
                            onDose = onDose,
                            onIngredient = onIngredient,
                            onStrength = onStrength,
                            onForm = onForm,
                            onNote = onNote,
                            onSave = onSave,
                            onNext = { onSelectStep(STEP_TIMES) },
                            onPrevious = { onSelectStep(STEP_PHOTO) },
                            onRequestDelete = onRequestDelete,
                        )
                        else -> ScheduleWizardStep(
                            state = state,
                            onChangeTimes = onChangeTimes,
                            onChooseTime = onChooseTime,
                            onChooseFirstDose = onChooseFirstDose,
                            onSelectInterval = onSelectInterval,
                            onEndDateChange = onEndDateChange,
                            onChooseEndDate = onChooseEndDate,
                            onSave = onSave,
                            onPrevious = { onSelectStep(STEP_DETAILS) },
                            onRequestDelete = onRequestDelete,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MedicationDetailViewPreview() {
    PreviewTheme {
        MedicationDetailViewContent(
            state = MedicationWizardState(
                step = STEP_DETAILS,
                editMode = true,
                name = "Paracetamol",
                ingredient = "paracetamol",
                strength = "500 mg",
                form = "comprimidos",
                dose = "1 comprimido",
                times = listOf(480, 1200),
            ),
            onBack = {},
            onSelectStep = {},
            onCapture = {},
            onChooseGallery = {},
            onRemovePhoto = {},
            onName = {},
            onDose = {},
            onIngredient = {},
            onStrength = {},
            onForm = {},
            onNote = {},
            onChangeTimes = {},
            onChooseTime = {},
            onChooseFirstDose = {},
            onSelectInterval = {},
            onEndDateChange = {},
            onChooseEndDate = {},
            onSave = {},
            onRequestDelete = {},
        )
    }
}
