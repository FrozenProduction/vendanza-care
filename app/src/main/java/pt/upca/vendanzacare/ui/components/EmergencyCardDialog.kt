package pt.upca.vendanzacare.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import pt.upca.vendanzacare.domain.EmergencyCardData
import pt.upca.vendanzacare.domain.EmergencyCardFormatter
import pt.upca.vendanzacare.domain.EmergencyCardLabels
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.repositories.EmergencyPdfExporter
import pt.upca.vendanzacare.repositories.QrCodeEncoder
import pt.upca.vendanzacare.ui.theme.CareTeal
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.EmergencyText
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.WarningBackground
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

private const val QR_CARD_SIZE_PX = 640
private const val QR_FULLSCREEN_SIZE_PX = 960

val LocalQrEncoder = staticCompositionLocalOf<QrCodeEncoder> { QrCodeEncoder { _, _ -> null } }
val LocalPdfExporter = staticCompositionLocalOf<EmergencyPdfExporter> {
    object : EmergencyPdfExporter {
        override suspend fun exportPdf(
            userId: String,
            data: EmergencyCardData,
            labels: EmergencyCardLabels,
            qrPayload: String,
        ): String? = null
    }
}

/** Offline emergency medication card with scannable QR code, share summary and TTS readout. */
@Composable
fun EmergencyCardDialog(
    userId: String,
    cardData: EmergencyCardData,
    onClose: () -> Unit,
) {
    val t = LocalAppStrings.current
    val context = LocalContext.current
    val qrEncoder = LocalQrEncoder.current
    val pdfExporter = LocalPdfExporter.current
    var fullScreenQr by rememberSaveable { mutableStateOf(false) }
    var exporting by rememberSaveable { mutableStateOf(false) }
    var exportFailed by rememberSaveable { mutableStateOf(false) }

    val cardLabels = remember(t) { t.emergencyCardLabels() }
    val qrPayload = remember(cardData, cardLabels) { EmergencyCardFormatter.formatQrPayload(cardData, cardLabels) }
    val shareText = remember(cardData, cardLabels) { EmergencyCardFormatter.formatShareText(cardData, cardLabels) }
    val qrBitmap by produceState<ImageBitmap?>(initialValue = null, qrEncoder, qrPayload) {
        value = qrEncoder.encode(qrPayload, QR_CARD_SIZE_PX)?.asImageBitmap()
    }

    val hasName = cardData.patientName.isNotBlank()
    val hasBirthDate = cardData.dateOfBirth.isNotBlank()

    LaunchedEffect(exporting) {
        if (!exporting) return@LaunchedEffect
        val uri = pdfExporter.exportPdf(userId, cardData, cardLabels, qrPayload)
        exportFailed = uri == null || !sharePdf(context, cardLabels.shareHeader, uri)
        exporting = false
    }

    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.large, color = Paper) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DialogTitleRow(
                    title = t.emergencyCard,
                    headerAction = {
                        ListenButton("$shareText\n${t.shareSummary}. ${t.exportPdf}.", "cartao-urgencia")
                    },
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (hasName || hasBirthDate || cardData.primaryContact != null) {
                        Surface(
                            color = MidnightBlue,
                            contentColor = Paper,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (hasName) {
                                    Text(cardData.patientName, style = MaterialTheme.typography.titleMedium, color = Paper)
                                }
                                if (hasBirthDate) {
                                    Text(
                                        text = MedicationRules.formatDate(cardData.dateOfBirth),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Paper.copy(alpha = 0.9f),
                                    )
                                }
                                cardData.primaryContact?.let { c ->
                                    Text(
                                        text = "${t.emergencyCardContact}: ${c.name} · ${c.number}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Paper.copy(alpha = 0.9f),
                                    )
                                }
                            }
                        }
                    }

                    qrBitmap?.let { bitmap ->
                        Surface(
                            color = Color.White,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(2.dp, VendanzaBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button, onClickLabel = t.qrTapToEnlarge) { fullScreenQr = true },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = t.qrFullScreenTitle,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(188.dp),
                                )
                                Text(
                                    text = t.qrTapToEnlarge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VendanzaBlue,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    SectionTitle(t.emergencyCardActive)
                    if (cardData.activeMedications.isEmpty()) {
                        Text(t.noActiveMedications, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                    } else {
                        cardData.activeMedications.forEachIndexed { index, med ->
                            if (index > 0) HorizontalDivider(color = DividerColor)
                            EmergencyMedicationRow(med, finished = false)
                        }
                    }

                    if (cardData.recentlyFinishedMedications.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        SectionTitle(t.emergencyCardRecent)
                        cardData.recentlyFinishedMedications.forEachIndexed { index, med ->
                            if (index > 0) HorizontalDivider(color = DividerColor)
                            EmergencyMedicationRow(med, finished = true)
                        }
                    }
                }

                HorizontalDivider(color = DividerColor)
                SecondaryButton(
                    text = t.shareSummary,
                    onClick = { sharePlainText(context, t.emergencyCard, shareText) },
                    icon = if (largeText()) null else AppIcons.Share,
                    tone = TealTone,
                    enabled = !exporting,
                )
                if (exportFailed) {
                    Text(
                        t.pdfExportError,
                        color = EmergencyText,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    ListenButton(t.pdfExportError, "pdf-error")
                }
                SecondaryButton(
                    text = if (exporting) t.exportingPdf else t.exportPdf,
                    enabled = !exporting,
                    onClick = {
                        exportFailed = false
                        exporting = true
                    },
                    icon = if (largeText()) null else AppIcons.Import,
                )
                PrimaryButton(t.close, onClose)
            }
        }
    }

    if (fullScreenQr) {
        FullScreenQrDialog(
            title = t.qrFullScreenTitle,
            hint = t.qrFullScreenHint,
            payload = qrPayload,
            onClose = { fullScreenQr = false },
        )
    }
}

@Composable
private fun EmergencyMedicationRow(medication: Medication, finished: Boolean) {
    val t = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = medication.name,
            style = MaterialTheme.typography.titleMedium,
            color = if (finished) SecondaryText else MidnightBlue,
        )
        val meta = listOf(medication.activeIngredient, medication.strength, medication.form)
            .filter(String::isNotBlank)
            .joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(meta, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
        }
        if (!finished) {
            val schedule = listOf(
                medication.dose,
                medication.times.joinToString(" · ") { MedicationRules.formatTime(it) },
            ).filter(String::isNotBlank).joinToString(" · ")
            if (schedule.isNotBlank()) {
                Text(schedule, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
            }
            if (medication.endDate.isNotBlank()) {
                Text(
                    t.takeUntilLabel(MedicationRules.formatDate(medication.endDate)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CareTeal,
                )
            }
            if (medication.note.isNotBlank()) {
                Text(medication.note, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
            }
        } else if (medication.endDate.isNotBlank()) {
            LabelChip(
                text = t.finishedOnLabel(MedicationRules.formatDate(medication.endDate)),
                background = WarningBackground,
                ink = WarningText,
            )
        }
    }
}

@Composable
private fun FullScreenQrDialog(
    title: String,
    hint: String,
    payload: String,
    onClose: () -> Unit,
) {
    val t = LocalAppStrings.current
    val qrEncoder = LocalQrEncoder.current
    val highRes by produceState<ImageBitmap?>(initialValue = null, qrEncoder, payload) {
        value = qrEncoder.encode(payload, QR_FULLSCREEN_SIZE_PX)?.asImageBitmap()
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = Color.White,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Shield, contentDescription = null, tint = VendanzaBlue, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(title, style = MaterialTheme.typography.titleLarge, color = MidnightBlue)
                }
                highRes?.let { bitmap ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                    textAlign = TextAlign.Center,
                )
                PrimaryButton(t.close, onClose)
            }
        }
    }
}

private fun sharePdf(context: Context, subject: String, uriString: String): Boolean {
    val uri = Uri.parse(uriString)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, subject)
        clipData = ClipData.newRawUri(subject, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return runCatching {
        if (intent.resolveActivity(context.packageManager) == null) return false
        val chooser = Intent.createChooser(intent, subject).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }.isSuccess
}

private fun sharePlainText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, subject)) }
}
