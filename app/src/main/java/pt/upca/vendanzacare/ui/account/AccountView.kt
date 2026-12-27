package pt.upca.vendanzacare.ui.account

import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.GuestImportResult
import pt.upca.vendanzacare.models.GuestImportSummary
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.components.ActionLink
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.GuestImportConfirmDialog
import pt.upca.vendanzacare.ui.components.Header
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.OutlineButton
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.StatusMessage
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.CareTeal
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.EmergencyBackground
import pt.upca.vendanzacare.ui.theme.EmergencyText
import pt.upca.vendanzacare.ui.theme.GreenTone
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.WarningBackground
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.PreviewTheme

@Composable
fun AccountView(
    onBack: () -> Unit,
    guestImport: GuestImportSummary = GuestImportSummary(),
    importState: ResultWrapper<GuestImportResult>? = null,
    onImportGuestData: () -> Unit = {},
    onClearImportResult: () -> Unit = {},
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val account by viewModel.account.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val t = LocalAppStrings.current
    val guest = account.uid == GUEST_UID

    var registration by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by rememberSaveable(account.displayName) { mutableStateOf(account.displayName) }
    var birthDateText by rememberSaveable(account.birthDate) { mutableStateOf(MedicationRules.formatDate(account.birthDate)) }
    var validationMessage by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var cloudConsent by rememberSaveable { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }
    val latestImportState by rememberUpdatedState(importState)

    DisposableEffect(Unit) {
        onDispose {
            if (latestImportState !is ResultWrapper.Loading) onClearImportResult()
        }
    }

    LaunchedEffect(result) {
        if (result is ResultWrapper.Success) password = ""
    }
    AccountViewContent(
        account = account, result = result, loginEnabled = viewModel.loginEnabled,
        form = AccountForm(registration, email, password, name, birthDateText, validationMessage, showPassword, cloudConsent),
        guestImport = guestImport,
        importState = importState,
        onRequestImport = { confirmImport = true },
        onBack = onBack, onSignOut = viewModel::signOut,
        onEmail = { email = it }, onPassword = { password = it }, onName = { name = it.take(120) },
        onBirthDate = { birthDateText = it }, onTogglePassword = { showPassword = !showPassword },
        onToggleConsent = { cloudConsent = !cloudConsent; validationMessage = "" },
        onSubmit = {
            val iso = isoDate(birthDateText)
            viewModel.clearResult()
            validationMessage = when {
                guest && !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> t.invalidEmail
                guest && (password.isEmpty() || (registration && password.length < 6)) -> t.invalidPassword
                (registration || !guest) && name.isBlank() -> t.invalidProfileName
                (registration || !guest) && iso == null -> t.invalidDate
                guest && registration && !cloudConsent -> t.cloudConsentRequired
                else -> ""
            }
            if (validationMessage.isEmpty()) {
                when {
                    !guest -> viewModel.saveProfile(name, iso!!)
                    registration -> viewModel.register(email, password, name, iso!!)
                    else -> viewModel.signIn(email, password)
                }
            }

        },
        onSwitchMode = {
            registration = !registration
            validationMessage = ""
            viewModel.clearResult()
            password = ""
            showPassword = false
            cloudConsent = false
        },
    )
    if (confirmImport && !guest && guestImport.hasData) {
        GuestImportConfirmDialog(
            summary = guestImport,
            importing = false,
            onConfirm = {
                confirmImport = false
                onImportGuestData()
            },
            onDismiss = { confirmImport = false },
        )
    }
}

internal data class AccountForm(
    val registration: Boolean = false,
    val email: String = "",
    val password: String = "",
    val name: String = "",
    val birthDateText: String = "",
    val validationMessage: String = "",
    val showPassword: Boolean = false,
    val cloudConsent: Boolean = false,
)

@Composable
internal fun AccountViewContent(
    account: Account, result: ResultWrapper<Unit>?, loginEnabled: Boolean, form: AccountForm,
    onBack: () -> Unit, onSignOut: () -> Unit, onEmail: (String) -> Unit, onPassword: (String) -> Unit,
    onName: (String) -> Unit, onBirthDate: (String) -> Unit, onTogglePassword: () -> Unit,
    onToggleConsent: () -> Unit,
    onSubmit: () -> Unit, onSwitchMode: () -> Unit,
    guestImport: GuestImportSummary = GuestImportSummary(),
    importState: ResultWrapper<GuestImportResult>? = null,
    onRequestImport: () -> Unit = {},
) {
    val t = LocalAppStrings.current
    val guest = account.uid == GUEST_UID
    val (registration, email, password, name, birthDateText, validationMessage, showPassword, cloudConsent) = form
    val busy = result is ResultWrapper.Loading
    val success = result is ResultWrapper.Success
    val notice = when {
        validationMessage.isNotBlank() -> validationMessage
        result is ResultWrapper.Success -> t.saved
        result is ResultWrapper.Error -> t.messageFor(result.reason)
        else -> ""
    }

    val title = if (!guest) t.accountTitle else if (registration) t.create else t.signIn
    val instruction = if (guest) t.accountInstructions else t.profileInstructions
    val accountNotice = t.messageFor(account.notice)
    val guestImportSummary = if (!guest && guestImport.hasData) t.guestImportSummaryText(guestImport) else ""
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Header(title, onBack) {
            ListenButton(listOf(
                title,
                instruction,
                account.email,
                name,
                birthDateText,
                if (guest && registration) t.cloudConsentLabel else "",
                guestImportSummary,
                notice,
                accountNotice,
            ).filter(String::isNotBlank).joinToString(". "), "conta")
        }
        Column(Modifier.padding(start = PageMargin, end = PageMargin, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GroupedCard {
                // tinted instruction strip: what this screen is for, before any field
                Box(Modifier.fillMaxWidth().background(BlueTone.background).padding(16.dp)) {
                    Text(instruction, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
                }
                HorizontalDivider(color = DividerColor)
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (loginEnabled) {
                        if (guest) {
                            OutlinedTextField(email, onEmail, Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge,
                                label = { Text(t.email, style = MaterialTheme.typography.bodyMedium) },
                                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                            OutlinedTextField(password, onPassword, Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge,
                                label = { Text(t.password, style = MaterialTheme.typography.bodyMedium) },
                                singleLine = true, visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = onTogglePassword) {
                                        Icon(
                                            imageVector = if (showPassword) AppIcons.HiddenEye else AppIcons.Eye,
                                            contentDescription = if (showPassword) t.hidePassword else t.showPassword,
                                            tint = SecondaryText,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                        } else Text(account.email, style = MaterialTheme.typography.titleMedium)
                        if (registration || !guest) {
                            OutlinedTextField(name, onName, Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge, singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                label = { Text(t.yourName, style = MaterialTheme.typography.bodyMedium) })
                            OutlinedTextField(birthDateText, onBirthDate, Modifier.fillMaxWidth(),
                                label = { Text(t.birthDate, style = MaterialTheme.typography.bodyMedium) },
                                supportingText = { Text(t.dateExample, style = MaterialTheme.typography.bodySmall) },
                                textStyle = MaterialTheme.typography.bodyLarge, singleLine = true)
                        }
                        if (guest && registration) {
                            ConsentCheckboxRow(
                                checked = cloudConsent,
                                text = t.cloudConsentLabel,
                                onToggle = onToggleConsent,
                            )
                        }
                        if (notice.isNotBlank()) StatusMessage(notice,
                            if (success) GreenTone else Tone(EmergencyBackground, EmergencyText),
                            if (success) AppIcons.Check else AppIcons.Alert)
                        if (busy) CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        PrimaryButton(if (guest) title else t.saveProfile, onSubmit, enabled = !busy)
                        if (guest && !busy) ActionLink(if (registration) t.alreadyRegistered else t.create, onSwitchMode, AppIcons.Person)
                    }
                    val alert = if (loginEnabled) accountNotice else t.accountsUnavailable
                    if (alert.isNotBlank()) StatusMessage(alert, Tone(WarningBackground, WarningText), AppIcons.Info)
                }
            }
            if (guest) {
                Box(Modifier.padding(top = 4.dp)) { ActionLink(t.continueAsGuest, onBack, AppIcons.Person) }
            } else {
                if (guestImport.hasData || importState != null) {
                    GroupedCard(borderColor = CareTeal.copy(alpha = 0.35f)) {
                        Box(Modifier.fillMaxWidth().background(TealTone.background).padding(16.dp)) {
                            Text(t.guestImportTitle, style = MaterialTheme.typography.titleSmall, color = CareTeal)
                        }
                        HorizontalDivider(color = DividerColor)
                        Column(
                            Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (guestImportSummary.isNotBlank()) {
                                Text(guestImportSummary, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
                            }
                            when (importState) {
                                ResultWrapper.Loading -> Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = CareTeal,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Text(
                                        t.guestImportInProgress,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MidnightBlue,
                                    )
                                }
                                is ResultWrapper.Success -> StatusMessage(
                                    text = t.guestImportSuccess,
                                    tone = GreenTone,
                                    icon = AppIcons.Check,
                                )
                                is ResultWrapper.Error -> StatusMessage(
                                    text = t.messageFor(importState.reason),
                                    tone = Tone(EmergencyBackground, EmergencyText),
                                    icon = AppIcons.Alert,
                                )
                                null -> Unit
                            }
                            if (guestImport.hasData && importState !is ResultWrapper.Loading) {
                                SecondaryButton(
                                    text = t.guestImportButton,
                                    onClick = onRequestImport,
                                    icon = AppIcons.Import,
                                    tone = TealTone,
                                )
                            }
                        }
                    }
                }
                OutlineButton(t.signOut, onSignOut, color = EmergencyText)
            }
        }
    }
}

internal fun isoDate(text: String): String? {
    val normalized = text.trim().replace('-', '/')
    if (!normalized.matches(Regex("[0-9]{2}/[0-9]{2}/[0-9]{4}"))) return null
    val format = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply { isLenient = false }
    val data = runCatching { format.parse(normalized) }.getOrNull() ?: return null
    if (data.after(Date())) return null
    return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(data)
}

@Composable
private fun ConsentCheckboxRow(
    checked: Boolean,
    text: String,
    onToggle: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (checked) BlueTone.background else Paper,
        border = BorderStroke(1.dp, if (checked) VendanzaBlue else DividerColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
                .heightIn(min = 56.dp)
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = if (checked) BlueTone.ink else Paper,
                border = if (checked) null else BorderStroke(2.dp, SecondaryText),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(28.dp),
            ) {
                if (checked) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Check, contentDescription = null, tint = Paper, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MidnightBlue, modifier = Modifier.weight(1f))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AccountViewPreview() {
    PreviewTheme {
        AccountViewContent(Account(), null, false, AccountForm(), {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}
