package pt.upca.vendanzacare.ui.medication.detail

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication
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
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.WarningBackground
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedicationDetailView(
    medication: Medication?,
    onSave: (Medication) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    ocr: OcrReaderViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val t = LocalAppStrings.current
    val photos = LocalPhotos.current
    val reader = LocalTtsReader.current
    val reading by ocr.state.collectAsStateWithLifecycle()
    val key = medication?.id ?: "novo"

    var name by rememberSaveable(key) { mutableStateOf(medication?.name.orEmpty()) }
    var ingredient by rememberSaveable(key) { mutableStateOf(medication?.activeIngredient.orEmpty()) }
    var strength by rememberSaveable(key) { mutableStateOf(medication?.strength.orEmpty()) }
    var form by rememberSaveable(key) { mutableStateOf(medication?.form.orEmpty()) }
    var confirmReading by remember { mutableStateOf(false) }
    var dose by rememberSaveable(key) { mutableStateOf(medication?.dose.orEmpty()) }
    // Save minutes as a comma-separated string so the schedule survives rotation.
    var savedTimes by rememberSaveable(key) { mutableStateOf(medication?.times.orEmpty().joinToString(",")) }
    var note by rememberSaveable(key) { mutableStateOf(medication?.note.orEmpty()) }
    // An empty string represents a missing photo.
    var photo by rememberSaveable(key) { mutableStateOf(medication?.photo.orEmpty()) }
    var error by rememberSaveable(key) { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var chooseTime by remember { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(false) }
    // Preserve the capture URI if Android recreates the activity while the camera is open.
    var capture by rememberSaveable(key) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var photoResult by rememberSaveable(key) { mutableStateOf("") }
    val photoMessage = when (photoResult) {
        "confirmar" -> t.ocrReview
        "vazia" -> t.ocrEmpty
        "erro" -> t.ocrFailed
        "abrir" -> t.photoFailed
        "camara" -> t.noCamera
        else -> ""
    }
    val busy = preparing || reading is ResultWrapper.Loading
    LaunchedEffect(reading) {
        when (val current = reading) {
            is ResultWrapper.Success -> {
                val fields = current.data.extraction
                ingredient = fields.ingredient.text
                name = fields.brand.text.ifBlank { ingredient }
                strength = fields.strength.text
                form = fields.form.text
                photoResult = if (current.data.empty) "vazia" else "confirmar"
                reader.speak(listOf(name, ingredient, strength, form, if (current.data.empty) t.ocrEmpty else t.ocrReview)
                    .filter(String::isNotBlank).joinToString(". "), "leitura-caixa")
                ocr.clear()
            }
            is ResultWrapper.Error -> {
                photoResult = "erro"
                ocr.clear()
            }
            else -> Unit
        }
    }

    val times = savedTimes.split(',').mapNotNull { it.toIntOrNull() }.distinct().sorted()
    fun changeTimes(updated: List<Int>) {
        savedTimes = updated.distinct().sorted().joinToString(",")
    }

    /** Import a resized, rotated photo into the user's draft cache on the IO dispatcher. */
    fun savePhoto(source: Uri) {
        photoResult = ""
        ocr.clear()
        preparing = true
        scope.launch {
            val newItem = withContext(Dispatchers.IO) { photos.importPhoto(source) }
            if (newItem == null) {
                photoResult = "abrir"
            } else {
                photo = newItem
                ocr.read(newItem.toUri())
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
        } catch (e: ActivityNotFoundException) {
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

    fun saveConfirmed() {
        val confirmedPhoto = when (photo) {
            "" -> null
            medication?.photo -> photo
            else -> photos.confirm(photo) ?: run {
                error = t.photoFailed
                return
            }
        }
        onSave(Medication(id = medication?.id ?: UUID.randomUUID().toString(),
            name = name.trim(), dose = dose.trim(), times = times, note = note.trim(),
            photo = confirmedPhoto, activeIngredient = ingredient.trim(), strength = strength.trim(), form = form.trim()))
        onBack()
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Header(if (medication == null) t.newMedication else t.edit, onBack) {
            ListenButton(listOf(t.photoStep, photoMessage, name, ingredient, strength, form,
                t.dose, dose, note, times.joinToString { MedicationRules.formatTime(it) }, error).joinToString(". "), "medicamento")
        }
        Column(Modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            FormStep(1, t.photoStep) {
                PhotoOcrSection(photo, busy, if (preparing) t.savingPhoto else t.readPhoto,
                    ::takePhoto, ::chooseFromGallery, { photo = ""; photoResult = ""; ocr.clear() })
                if (photoMessage.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    val success = photoResult == "confirmar"
                    StatusMessage(photoMessage, if (success) GreenTone else Tone(WarningBackground, WarningText),
                        if (success) AppIcons.Check else AppIcons.Info)
                }
            }

            MedicationForm(
                name, dose, ingredient, strength, form, note,
                onName = { name = it; error = "" }, onDose = { dose = it },
                onIngredient = { ingredient = it }, onStrength = { strength = it },
                onForm = { form = it }, onNote = { note = it },
            )

            ScheduleSection(times, ::changeTimes) { chooseTime = true }

            if (error.isNotEmpty()) {
                Text(error, style = MaterialTheme.typography.bodyLarge, color = EmergencyText)
            }

            PrimaryButton(
                enabled = !busy,
                text = t.review,
                icon = AppIcons.Check,
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.length < 2) {
                        error = t.invalidName
                    } else {
                        confirmReading = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )

            if (medication != null) {
                OutlineButton(
                    text = t.deleteMedication,
                    onClick = { confirmDelete = true },
                    icon = AppIcons.Trash,
                    color = EmergencyText,
                )
            }
        }
    }

    if (confirmReading) {
        val fields = listOf(t.name to name, t.dose to dose, t.ingredient to ingredient, t.strength to strength,
            t.form to form, t.note to note, t.times to times.joinToString { MedicationRules.formatTime(it) }.ifBlank { t.noTimes })
            .filter { it.second.isNotBlank() }
        AppDialog(t.confirmDetails, { confirmReading = false }) {
            ListenButton(fields.joinToString(". ") { "${it.first}, ${it.second}" }, "confirmar-medicamento")
            for ((label, value) in fields) {
                HorizontalDivider(color = DividerColor)
                Column {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = SecondaryText)
                    Text(value, style = MaterialTheme.typography.bodyLarge)
                }
            }
            PrimaryButton(t.confirmAndSave, { confirmReading = false; saveConfirmed() })
            OutlineButton(t.correct, { confirmReading = false })
        }
    }
    if (chooseTime) TimePickerSection({ chooseTime = false }) { changeTimes(times + it) }

    if (confirmDelete && medication != null) {
        AppDialog(t.deletionTitleFor(medication.name), { confirmDelete = false }) {
            Text(t.deletionText, style = MaterialTheme.typography.bodyLarge)
            PrimaryButton(t.delete, {
                confirmDelete = false
                onDelete(medication.id)
                onBack()
            }, background = EmergencyText)
            OutlineButton(t.cancel, { confirmDelete = false })
        }
    }
}
