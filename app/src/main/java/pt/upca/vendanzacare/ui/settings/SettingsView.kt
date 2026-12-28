package pt.upca.vendanzacare.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.Locale
import pt.upca.vendanzacare.R
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.domain.MAX_TEXT_SCALE
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.domain.normalizeTextScale
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.GuestImportSummary
import pt.upca.vendanzacare.ui.account.isoDate
import pt.upca.vendanzacare.ui.components.ActionLink
import pt.upca.vendanzacare.ui.components.AppDialog
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.CircleIcon
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.OutlineButton
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.PrivacyNote
import pt.upca.vendanzacare.ui.components.RoundButton
import pt.upca.vendanzacare.ui.components.ScreenTitle
import pt.upca.vendanzacare.ui.components.SectionTitle
import pt.upca.vendanzacare.ui.components.sideStripe
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.EmergencyText
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.PreviewTheme

private val WHITESPACE_REGEX = Regex("\\s+")
private val UnselectedRadioBorder = BorderStroke(2.dp, SecondaryText)

@Composable
fun SettingsView(
    guest: Boolean,
    email: String,
    onOpenAccount: () -> Unit,
    scale: Float,
    onScaleChange: (Float) -> Unit,
    language: String,
    onLanguageChange: (String) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    dateOfBirth: String,
    onBirthDateChange: (String) -> Unit,
    cloudAiEnabled: Boolean = true,
    onCloudAiChange: (Boolean) -> Unit = {},
    guestImport: GuestImportSummary = GuestImportSummary(),
    onRequestGuestImport: () -> Unit = {},
) {
    val t = LocalAppStrings.current
    val context = LocalContext.current
    var datePickerOpen by remember { mutableStateOf(false) }

    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }

    SettingsViewContent(guest, email, onOpenAccount, scale, onScaleChange, language, onLanguageChange,
        name, onNameChange, dateOfBirth, { datePickerOpen = true }, cloudAiEnabled, onCloudAiChange,
        version, guestImport, onRequestGuestImport)
    if (datePickerOpen) {
        val parts = dateOfBirth.split("-")
        var day by rememberSaveable { mutableStateOf(parts.getOrNull(2).orEmpty()) }
        var month by rememberSaveable { mutableStateOf(parts.getOrNull(1).orEmpty()) }
        var year by rememberSaveable { mutableStateOf(parts.firstOrNull().orEmpty()) }
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val iso = isoDate("${day.padStart(2, '0')}/${month.padStart(2, '0')}/$year")
            ?.takeIf { year.toIntOrNull() in 1900..currentYear }
        val dateInvalid = day.isNotBlank() && month.isNotBlank() && year.length == 4 && iso == null
        AppDialog(t.birthDate, { datePickerOpen = false }) {
            DateField(t.day, day, 1..31, 2) { day = it }
            DateField(t.month, month, 1..12, 2) { month = it }
            DateField(t.year, year, 1900..currentYear, 4) { year = it }
            if (dateInvalid) {
                Text(t.invalidDate, style = MaterialTheme.typography.bodyMedium, color = EmergencyText)
            }
            PrimaryButton(t.save, { iso?.let(onBirthDateChange); datePickerOpen = false }, enabled = iso != null)
            OutlineButton(t.cancel, { datePickerOpen = false })
        }
    }
}

@Composable
fun SettingsViewContent(
    guest: Boolean,
    email: String,
    onOpenAccount: () -> Unit,
    scale: Float,
    onScaleChange: (Float) -> Unit,
    language: String,
    onLanguageChange: (String) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    dateOfBirth: String,
    onChooseDate: () -> Unit,
    cloudAiEnabled: Boolean,
    onCloudAiChange: (Boolean) -> Unit,
    version: String,
    guestImport: GuestImportSummary = GuestImportSummary(),
    onRequestGuestImport: () -> Unit = {},
) {
    val t = LocalAppStrings.current
    val formattedBirthDate = remember(dateOfBirth) { MedicationRules.formatDate(dateOfBirth) }
    val listenText = remember(t, name, formattedBirthDate, email) {
        listOf(
            t.settings, t.accountProfile, name, formattedBirthDate, email,
            t.textSize, t.languageTitle, t.cloudAiTitle, t.cloudAiHelp, t.aboutText,
        ).joinToString(". ")
    }
    val normalizedScale = normalizeTextScale(scale)
    val bodyMedium = MaterialTheme.typography.bodyMedium
    val titleLarge = MaterialTheme.typography.titleLarge
    val headlineMedium = MaterialTheme.typography.headlineMedium
    val sizes = remember(t, bodyMedium, titleLarge, headlineMedium) {
        listOf(
            Triple(NORMAL_TEXT_SCALE, t.normal, bodyMedium),
            Triple(LARGE_TEXT_SCALE, t.large, titleLarge),
            Triple(MAX_TEXT_SCALE, t.veryLarge, headlineMedium),
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PageMargin, end = PageMargin, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title", contentType = "header") {
            ScreenTitle(t.settings, horizontalInset = 0.dp) {
                ListenButton(listenText, "definicoes")
            }
        }

        item(key = "profile", contentType = "profile") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(t.accountProfile)
                GroupedCard {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(BlueTone.background)
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(name)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            if (name.isBlank()) {
                                // Explain how the name will be used until the user enters one.
                                Text(t.yourNameHelp, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                            } else {
                                Text(name, style = MaterialTheme.typography.titleLarge, color = MidnightBlue)
                            }
                            if (dateOfBirth.isNotBlank()) {
                                Text(formattedBirthDate, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                            }
                            if (!guest && email.isNotBlank()) {
                                val large = largeText()
                                Text(
                                    email,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SecondaryText,
                                    maxLines = if (large) Int.MAX_VALUE else 1,
                                    overflow = if (large) TextOverflow.Clip else TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (guest) {
                        HorizontalDivider(color = DividerColor)
                        Column(
                            Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = onNameChange,
                                label = { Text(t.yourName, style = MaterialTheme.typography.bodyMedium) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                shape = MaterialTheme.shapes.small,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VendanzaBlue, focusedLabelColor = VendanzaBlue),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Surface(
                                onClick = onChooseDate,
                                shape = MaterialTheme.shapes.small,
                                color = Paper,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp),
                            ) {
                                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(AppIcons.CalendarUtils, contentDescription = null, tint = VendanzaBlue)
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(t.birthDate, style = MaterialTheme.typography.labelMedium, color = SecondaryText)
                                        Text(
                                            if (dateOfBirth.isBlank()) t.chooseDate else formattedBirthDate,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MidnightBlue,
                                        )
                                    }
                                    Icon(AppIcons.Next, contentDescription = null, tint = SecondaryText)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = DividerColor)
                    Box(Modifier.padding(horizontal = 18.dp)) {
                        ActionLink(if (guest) t.openAccount else t.manageAccount, onOpenAccount, AppIcons.Person)
                    }
                    if (!guest && guestImport.hasData) {
                        HorizontalDivider(color = DividerColor)
                        Box(Modifier.padding(horizontal = 18.dp)) {
                            ActionLink(t.guestImportSettingsLink, onRequestGuestImport, AppIcons.Import)
                        }
                    }
                }
            }
        }

        item(key = "text-size", contentType = "choice-group") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(t.textSize, Modifier.padding(top = 8.dp))
                Text(t.sampleText, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                ChoiceGroup {
                    for ((value, label, sample) in sizes) {
                        ChoiceRow(
                            selected = normalizedScale == value,
                            label = label,
                            onClick = { onScaleChange(value) },
                            start = { TextSample(t.sample, sample) },
                        )
                    }
                }
            }
        }

        item(key = "language", contentType = "choice-group") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(t.languageTitle, Modifier.padding(top = 8.dp))
                ChoiceGroup {
                    ChoiceRow(language == AppLanguages.PT, t.portuguese, { onLanguageChange(AppLanguages.PT) }) {
                        TextSample(AppLanguages.PT.uppercase(Locale.ROOT), MaterialTheme.typography.labelLarge)
                    }
                    ChoiceRow(language == AppLanguages.EN, t.english, { onLanguageChange(AppLanguages.EN) }) {
                        TextSample(AppLanguages.EN.uppercase(Locale.ROOT), MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        item(key = "cloud-ai", contentType = "toggle") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(t.cloudAiTitle, Modifier.padding(top = 8.dp))
                GroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = cloudAiEnabled,
                                role = Role.Switch,
                                onValueChange = onCloudAiChange,
                            )
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(t.cloudAiToggle, style = MaterialTheme.typography.titleSmall, color = MidnightBlue)
                            Text(t.cloudAiHelp, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = cloudAiEnabled,
                            onCheckedChange = null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Paper,
                                checkedTrackColor = VendanzaBlue,
                            ),
                        )
                    }
                }
            }
        }

        item(key = "about", contentType = "about") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(t.about, Modifier.padding(top = 8.dp))
                GroupedCard {
                    Column(Modifier.padding(20.dp)) {
                        // Keep the vertical logo on its white background.
                        Image(
                            painter = painterResource(R.drawable.marca_vertical),
                            contentDescription = t.brand,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .size(132.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(t.aboutText, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                        Spacer(Modifier.height(12.dp))
                        Text(String.format(t.version, version), style = MaterialTheme.typography.labelMedium, color = SecondaryText)
                    }
                }
            }
        }

        item(key = "privacy", contentType = "privacy") {
            PrivacyNote(if (guest) t.listOnPhoneOnly else t.cloudSyncPrivacyNote, Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun DateField(label: String, value: String, range: IntRange, digits: Int, change: (String) -> Unit) {
    val t = LocalAppStrings.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value,
            { if (it.length <= digits && it.all(Char::isDigit)) change(it) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        val current = value.toIntOrNull()
        RoundButton(AppIcons.Minus, "${t.decrease} $label", {
            change(((current?.minus(1) ?: range.last).coerceIn(range)).toString())
        })
        RoundButton(AppIcons.Plus, "${t.increase} $label", {
            change(((current?.plus(1) ?: range.first).coerceIn(range)).toString())
        })
    }
}

/** Initials when there is a name, a person outline when there is not. */
@Composable
private fun Avatar(name: String) {
    val initials = remember(name) {
        name.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
            .let { p -> (p.firstOrNull()?.take(1).orEmpty() + if (p.size > 1) p.last().take(1) else "").uppercase() }
    }
    if (initials.isBlank()) {
        CircleIcon(AppIcons.Person, BlueTone, size = 64.dp)
    } else {
        Box(
            Modifier
                .size(64.dp)
                .background(VendanzaBlue, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(initials, style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
    }
}

/** Group related settings with dividers and no outer padding. */
@Composable
private fun ChoiceGroup(content: @Composable () -> Unit) {
    GroupedCard {
        Column(Modifier.selectableGroup()) { content() }
    }
}

@Composable
private fun TextSample(text: String, textStyleFor: TextStyle) {
    Box(Modifier.widthIn(min = 56.dp), contentAlignment = Alignment.CenterStart) {
        Text(text, style = textStyleFor, color = MidnightBlue)
    }
}

/** The entire row acts as a radio button. A side stripe and a filled indicator show the selection. */
@Composable
private fun ChoiceRow(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    start: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(BlueTone.background) else Modifier)
            .then(if (selected) Modifier.sideStripe(VendanzaBlue, 4.dp) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        start()
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) VendanzaBlue else MidnightBlue,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .size(26.dp)
                .background(if (selected) VendanzaBlue else Paper, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(10.dp)
                        .background(Paper, CircleShape),
                )
            } else {
                Surface(shape = CircleShape, color = Paper, border = UnselectedRadioBorder, modifier = Modifier.size(26.dp)) {}
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsViewPreview() {
    PreviewTheme {
        SettingsViewContent(true, "", {}, 1f, {}, AppLanguages.PT, {}, "Ana", {}, "", {}, true, {}, "1.0")
    }
}
