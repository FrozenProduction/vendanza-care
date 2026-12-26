package pt.upca.vendanzacare.ui.medication.detail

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.components.AppDialog
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.OutlineButton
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
import pt.upca.vendanzacare.ui.util.AppStrings
import pt.upca.vendanzacare.ui.util.LocalAppStrings

internal const val STEP_PHOTO = 1
internal const val STEP_DETAILS = 2
internal const val STEP_TIMES = 3

/** Outcome of capturing, importing, or scanning a medication photo in the wizard. */
enum class ScanStatus {
    NONE,
    CLOUD,
    OFFLINE,
    EMPTY,
    OCR_ERROR,
    PHOTO_FAILED,
    NO_CAMERA,
    ;

    val isSuccess: Boolean
        get() = this == CLOUD || this == OFFLINE

    fun message(t: AppStrings): String = when (this) {
        NONE -> ""
        CLOUD -> t.ocrReviewCloud
        OFFLINE -> t.ocrReviewOffline
        EMPTY -> t.ocrEmpty
        OCR_ERROR -> t.ocrFailed
        PHOTO_FAILED -> t.photoFailed
        NO_CAMERA -> t.noCamera
    }
}

internal data class MedicationWizardState(
    val step: Int = STEP_PHOTO,
    val editMode: Boolean = false,
    val name: String = "",
    val ingredient: String = "",
    val strength: String = "",
    val form: String = "",
    val dose: String = "",
    val times: List<Int> = emptyList(),
    val firstDoseMinute: Int = 8 * 60,
    val endDate: String = "",
    val note: String = "",
    val photo: String = "",
    val scanStatus: ScanStatus = ScanStatus.NONE,
    val error: String = "",
    val busy: Boolean = false,
    val preparing: Boolean = false,
    val suggestedTimesApplied: Boolean = false,
    val suggestedEndDateApplied: Boolean = false,
)

@Composable
internal fun PhotoWizardStep(
    state: MedicationWizardState,
    photoMessage: String,
    progressText: String,
    onCapture: () -> Unit,
    onChooseGallery: () -> Unit,
    onRemovePhoto: () -> Unit,
    onNext: () -> Unit,
) {
    val t = LocalAppStrings.current
    FormStep(STEP_PHOTO, t.photoStep) {
        PhotoOcrSection(
            photo = state.photo,
            preparing = state.busy,
            progress = progressText,
            onCapture = onCapture,
            onChoose = onChooseGallery,
            onRemove = onRemovePhoto,
        )
        if (photoMessage.isNotBlank() && !state.busy) {
            Spacer(Modifier.height(12.dp))
            ScanStatusBanner(state.scanStatus, photoMessage)
        }
    }

    if (!state.busy) {
        if (state.photo.isNotBlank()) {
            PrimaryButton(text = t.nextStep, icon = AppIcons.Next, onClick = onNext)
        } else {
            OutlineButton(
                text = t.enterManually,
                onClick = onNext,
                icon = AppIcons.Pencil,
                color = SecondaryText,
            )
        }
    }
}

@Composable
internal fun DetailsWizardStep(
    state: MedicationWizardState,
    photoMessage: String,
    progressText: String,
    onCapture: () -> Unit,
    onChooseGallery: () -> Unit,
    onName: (String) -> Unit,
    onDose: (String) -> Unit,
    onIngredient: (String) -> Unit,
    onStrength: (String) -> Unit,
    onForm: (String) -> Unit,
    onNote: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val t = LocalAppStrings.current
    CompactPhotoCard(
        photo = state.photo,
        busy = state.busy,
        progress = progressText,
        onRetake = onCapture,
        onGallery = onChooseGallery,
    )

    if (photoMessage.isNotBlank() && !state.busy) {
        ScanStatusBanner(state.scanStatus, photoMessage)
    }

    MedicationForm(
        name = state.name,
        dose = state.dose,
        ingredient = state.ingredient,
        strength = state.strength,
        form = state.form,
        note = state.note,
        onName = onName,
        onDose = onDose,
        onIngredient = onIngredient,
        onStrength = onStrength,
        onForm = onForm,
        onNote = onNote,
    )

    if (state.error.isNotEmpty()) {
        Text(state.error, style = MaterialTheme.typography.bodyLarge, color = EmergencyText)
    }

    PrimaryButton(enabled = !state.busy, text = t.nextStep, icon = AppIcons.Next, onClick = onNext)

    if (!state.editMode) {
        OutlineButton(
            text = t.previousStep,
            onClick = onPrevious,
            icon = AppIcons.Back,
            color = SecondaryText,
        )
    }

    if (state.editMode) {
        OutlineButton(
            text = t.deleteMedication,
            onClick = onRequestDelete,
            icon = AppIcons.Trash,
            color = EmergencyText,
        )
    }
}

@Composable
internal fun ScheduleWizardStep(
    state: MedicationWizardState,
    onChangeTimes: (List<Int>) -> Unit,
    onChooseTime: () -> Unit,
    onChooseFirstDose: () -> Unit,
    onSelectInterval: (Int) -> Unit,
    onEndDateChange: (String) -> Unit,
    onChooseEndDate: () -> Unit,
    onSave: () -> Unit,
    onPrevious: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val t = LocalAppStrings.current
    ScheduleSection(
        times = state.times,
        changeTimes = onChangeTimes,
        onChooseTime = onChooseTime,
        firstDoseMinute = state.firstDoseMinute,
        onChooseFirstDose = onChooseFirstDose,
        onSelectInterval = onSelectInterval,
        endDate = state.endDate,
        onEndDateChange = onEndDateChange,
        onChooseEndDate = onChooseEndDate,
        suggestedBanner = state.suggestedTimesApplied,
        suggestedEndDateBanner = state.suggestedEndDateApplied,
    )

    if (state.error.isNotEmpty()) {
        Text(state.error, style = MaterialTheme.typography.bodyLarge, color = EmergencyText)
    }

    PrimaryButton(enabled = !state.busy, text = t.done, icon = AppIcons.Check, onClick = onSave)

    OutlineButton(
        text = t.previousStep,
        onClick = onPrevious,
        icon = AppIcons.Back,
        color = SecondaryText,
    )

    if (state.editMode) {
        OutlineButton(
            text = t.deleteMedication,
            onClick = onRequestDelete,
            icon = AppIcons.Trash,
            color = EmergencyText,
        )
    }
}

@Composable
internal fun DeleteMedicationDialog(
    medicationName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalAppStrings.current
    AppDialog(t.deletionTitleFor(medicationName), onDismiss) {
        Text(t.deletionText, style = MaterialTheme.typography.bodyLarge)
        PrimaryButton(t.delete, onConfirm, background = EmergencyText)
        OutlineButton(t.cancel, onDismiss)
    }
}

@Composable
internal fun ScanStatusBanner(status: ScanStatus, message: String) {
    StatusMessage(
        text = message,
        tone = if (status.isSuccess) GreenTone else Tone(WarningBackground, WarningText),
        icon = if (status.isSuccess) AppIcons.Check else AppIcons.Info,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WizardStepPills(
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
