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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import pt.upca.vendanzacare.ui.components.AppDialog
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.Header
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.LocalPhotos
import pt.upca.vendanzacare.ui.components.OutlineButton
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.StatusMessage
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.EmergencyText
import pt.upca.vendanzacare.ui.theme.GreenTone
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.WarningBackground
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader

private const val STEP_PHOTO = 1
private const val STEP_DETAILS = 2
private const val STEP_TIMES = 3

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val key = medication?.id ?: "novo"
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
    // An empty string represents a missing photo.
    var photo by rememberSaveable(key) { mutableStateOf(medication?.photo.orEmpty()) }
    var error by rememberSaveable(key) { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var chooseTime by remember { mutableStateOf(false) }
    var chooseFirstDose by remember { mutableStateOf(false) }
    var chooseEndDate by remember { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(false) }
    // Preserve the capture URI if Android recreates the activity while the camera is open.
    var capture by rememberSaveable(key) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var photoResult by rememberSaveable(key) { mutableStateOf("") }

    val photoMessage = when (photoResult) {
        "cloud" -> t.ocrReviewCloud
        "offline" -> t.ocrReviewOffline
        "vazia" -> t.ocrEmpty
        "erro" -> t.ocrFailed
        "abrir" -> t.photoFailed
        "camara" -> t.noCamera
        else -> ""
    }
    val busy = preparing || reading is ResultWrapper.Loading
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

    LaunchedEffect(step) { scrollState.scrollTo(0) }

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

                photoResult = when {
                    current.data.empty -> "vazia"
                    current.data.source == ReadingSource.CLOUD_AI -> "cloud"
                    else -> "offline"
                }
                val spokenStatus = when (photoResult) {
                    "cloud" -> t.ocrReviewCloud
                    "offline" -> t.ocrReviewOffline
                    else -> t.ocrEmpty
                }
                reader.speak(
                    listOf(name, ingredient, strength, form, dose, spokenStatus)
                        .filter(String::isNotBlank)
                        .joinToString(". "),
                    "leitura-caixa",
                )
                if (step == STEP_PHOTO) step = STEP_DETAILS
                ocr.clear()
            }
            is ResultWrapper.Error -> {
                photoResult = "erro"
                if (step == STEP_PHOTO) step = STEP_DETAILS
                ocr.clear()
            }
            else -> Unit
        }
    }

    /** Import a resized, rotated photo into the user's draft cache on the IO dispatcher. */
    fun savePhoto(source: Uri) {
        photoResult = ""
        error = ""
        ocr.clear()
        preparing = true
        scope.launch {
            val newItem = withContext(Dispatchers.IO) { photos.importPhoto(source) }
            if (newItem == null) {
                photoResult = "abrir"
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
            photoResult = "camara"
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) savePhoto(uri)
    }
    fun chooseFromGallery() {
        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun saveMedication() {
        if (name.trim().length < 2) {
            error = t.invalidName
            step = STEP_DETAILS
            return
        }
        val confirmedPhoto = when (photo) {
            "" -> null
            medication?.photo -> photo
            else -> photos.confirm(photo) ?: run {
                error = t.photoFailed
                return
            }
        }
        onSave(
            Medication(
                id = medication?.id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                dose = dose.trim(),
                times = times,
                note = note.trim(),
                photo = confirmedPhoto,
                activeIngredient = ingredient.trim(),
                strength = strength.trim(),
                form = form.trim(),
                endDate = endDate.trim(),
            ),
        )
        onBack()
    }

    val spokenText = when (step) {
        STEP_PHOTO -> listOf(t.photoStep, t.photographyHelp, photoMessage).filter(String::isNotBlank).joinToString(". ")
        STEP_DETAILS -> listOf(
            t.detailsStep, photoMessage, name, ingredient, strength, form, t.dose, dose, note, error,
        ).filter(String::isNotBlank).joinToString(". ")
        else -> listOf(
            t.timesStep,
            if (suggestedTimesApplied && times.isNotEmpty()) t.suggestedTimesNotice else "",
            t.timesHelp,
            times.joinToString { MedicationRules.formatTime(it) }.ifBlank { t.noTimes },
            if (endDate.isNotBlank()) t.takeUntilLabel(MedicationRules.formatDate(endDate)) else "",
        ).filter(String::isNotBlank).joinToString(". ")
    }

    Column(Modifier.fillMaxWidth().verticalScroll(scrollState)) {
        Header(if (medication == null) t.newMedication else t.edit, ::handleBack) {
            ListenButton(spokenText, "medicamento-$step")
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = PageMargin, end = PageMargin, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            WizardStepPills(
                currentStep = step,
                onSelect = ::navigateToStep,
                enabled = !busy,
            )

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    val slideIn = slideInHorizontally(tween(220)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220))
                    val slideOut = slideOutHorizontally(tween(220)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(180))
                    (slideIn togetherWith slideOut).using(SizeTransform(clip = false))
                },
                label = "wizardStep",
            ) { currentStep ->
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    when (currentStep) {
                        STEP_PHOTO -> {
                            FormStep(STEP_PHOTO, t.photoStep) {
                                PhotoOcrSection(
                                    photo = photo,
                                    preparing = busy,
                                    progress = if (preparing) t.savingPhoto else t.readPhoto,
                                    onCapture = ::takePhoto,
                                    onChoose = ::chooseFromGallery,
                                    onRemove = {
                                        photo = ""
                                        photoResult = ""
                                        ocr.clear()
                                    },
                                )
                                if (photoMessage.isNotBlank() && !busy) {
                                    Spacer(Modifier.height(12.dp))
                                    ScanStatusBanner(photoResult, photoMessage)
                                }
                            }

                            if (!busy) {
                                if (photo.isNotBlank()) {
                                    PrimaryButton(
                                        text = t.nextStep,
                                        icon = AppIcons.Next,
                                        onClick = { navigateToStep(STEP_DETAILS) },
                                    )
                                } else {
                                    OutlineButton(
                                        text = t.enterManually,
                                        onClick = { navigateToStep(STEP_DETAILS) },
                                        icon = AppIcons.Pencil,
                                        color = SecondaryText,
                                    )
                                }
                            }
                        }

                        STEP_DETAILS -> {
                            CompactPhotoCard(
                                photo = photo,
                                busy = busy,
                                progress = if (preparing) t.savingPhoto else t.readPhoto,
                                onRetake = ::takePhoto,
                                onGallery = ::chooseFromGallery,
                            )

                            if (photoMessage.isNotBlank() && !busy) {
                                ScanStatusBanner(photoResult, photoMessage)
                            }

                            MedicationForm(
                                name = name,
                                dose = dose,
                                ingredient = ingredient,
                                strength = strength,
                                form = form,
                                note = note,
                                onName = { name = it; error = "" },
                                onDose = { dose = it },
                                onIngredient = { ingredient = it },
                                onStrength = { strength = it },
                                onForm = { form = it },
                                onNote = { note = it },
                            )

                            if (error.isNotEmpty()) {
                                Text(error, style = MaterialTheme.typography.bodyLarge, color = EmergencyText)
                            }

                            PrimaryButton(
                                enabled = !busy,
                                text = t.nextStep,
                                icon = AppIcons.Next,
                                onClick = { navigateToStep(STEP_TIMES) },
                            )

                            if (!editMode) {
                                OutlineButton(
                                    text = t.previousStep,
                                    onClick = { navigateToStep(STEP_PHOTO) },
                                    icon = AppIcons.Back,
                                    color = SecondaryText,
                                )
                            }

                            if (editMode) {
                                OutlineButton(
                                    text = t.deleteMedication,
                                    onClick = { confirmDelete = true },
                                    icon = AppIcons.Trash,
                                    color = EmergencyText,
                                )
                            }
                        }

                        else -> {
                            ScheduleSection(
                                times = times,
                                changeTimes = {
                                    activeIntervalHours = 0
                                    changeTimes(it)
                                },
                                onChooseTime = { chooseTime = true },
                                firstDoseMinute = firstDoseMinute,
                                onChooseFirstDose = { chooseFirstDose = true },
                                onSelectInterval = { hours -> applyInterval(hours) },
                                endDate = endDate,
                                onEndDateChange = ::changeEndDate,
                                onChooseEndDate = { chooseEndDate = true },
                                suggestedBanner = suggestedTimesApplied,
                                suggestedEndDateBanner = suggestedEndDateApplied,
                            )

                            if (error.isNotEmpty()) {
                                Text(error, style = MaterialTheme.typography.bodyLarge, color = EmergencyText)
                            }

                            PrimaryButton(
                                enabled = !busy,
                                text = t.done,
                                icon = AppIcons.Check,
                                onClick = ::saveMedication,
                            )

                            OutlineButton(
                                text = t.previousStep,
                                onClick = { navigateToStep(STEP_DETAILS) },
                                icon = AppIcons.Back,
                                color = SecondaryText,
                            )

                            if (editMode) {
                                OutlineButton(
                                    text = t.deleteMedication,
                                    onClick = { confirmDelete = true },
                                    icon = AppIcons.Trash,
                                    color = EmergencyText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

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
        AppDialog(t.deletionTitleFor(medication.name), { confirmDelete = false }) {
            Text(t.deletionText, style = MaterialTheme.typography.bodyLarge)
            PrimaryButton(
                t.delete,
                {
                    confirmDelete = false
                    onDelete(medication.id)
                    onBack()
                },
                background = EmergencyText,
            )
            OutlineButton(t.cancel, { confirmDelete = false })
        }
    }
}

@Composable
private fun ScanStatusBanner(code: String, message: String) {
    val success = code == "cloud" || code == "offline"
    StatusMessage(
        text = message,
        tone = if (success) GreenTone else Tone(WarningBackground, WarningText),
        icon = if (success) AppIcons.Check else AppIcons.Info,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WizardStepPills(
    currentStep: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean,
) {
    val t = LocalAppStrings.current
    val items = listOf(
        STEP_PHOTO to t.stepPhoto,
        STEP_DETAILS to t.stepDetails,
        STEP_TIMES to t.stepTimes,
    )
    if (largeText()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            for ((stepNumber, label) in items) {
                WizardStepPill(
                    label = label,
                    active = stepNumber == currentStep,
                    enabled = enabled,
                    onClick = { onSelect(stepNumber) },
                )
            }
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            for ((stepNumber, label) in items) {
                WizardStepPill(
                    label = label,
                    active = stepNumber == currentStep,
                    enabled = enabled,
                    onClick = { onSelect(stepNumber) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
        }
    }
}

@Composable
private fun WizardStepPill(
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
) {
    Surface(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        color = if (active) VendanzaBlue else Paper,
        contentColor = if (active) Paper else MidnightBlue,
        border = if (active) null else BorderStroke(1.dp, DividerColor),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
