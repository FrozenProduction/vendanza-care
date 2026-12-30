package pt.upca.vendanzacare.ui.account

import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.first
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.GuestImportResult
import pt.upca.vendanzacare.models.GuestImportSummary
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.components.ActionLink
import pt.upca.vendanzacare.ui.components.AppDialog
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
import pt.upca.vendanzacare.ui.components.clearThumbnailCache
import pt.upca.vendanzacare.ui.session.launchAccountDataChange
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
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.PreviewTheme

private val DATE_SEPARATOR_PATTERN = Regex("[-.\\s]+")
private val DATE_INPUT_PATTERN = Regex("([0-9]{1,2})/([0-9]{1,2})/([0-9]{4})")

internal enum class AccountValidationField {
    NONE,
    EMAIL,
    PASSWORD,
    NAME,
    BIRTH_DATE,
    CONSENT,
}

@Composable
fun AccountView(
    onBack: () -> Unit,
    guestImport: GuestImportSummary = GuestImportSummary(),
    importState: ResultWrapper<GuestImportResult>? = null,
    onImportGuestData: () -> Unit = {},
    onClearImportResult: () -> Unit = {},
    onRefreshGuestImport: () -> Unit = {},
    onDeleteAllDataSuccess: () -> Unit = {},
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val account by viewModel.account.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val deleteDataState by viewModel.deleteDataState.collectAsStateWithLifecycle()
    val deleteAccountState by viewModel.deleteAccountState.collectAsStateWithLifecycle()
    val t = LocalAppStrings.current
    val guest = account.uid == GUEST_UID

    var registration by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by rememberSaveable(account.displayName) { mutableStateOf(account.displayName) }
    var birthDateText by rememberSaveable(account.birthDate) { mutableStateOf(MedicationRules.formatDate(account.birthDate)) }
    var validationMessage by remember { mutableStateOf("") }
    var errorField by remember { mutableStateOf(AccountValidationField.NONE) }
    var showPassword by remember { mutableStateOf(false) }
    var cloudConsent by rememberSaveable { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }
    var confirmDeleteData by remember { mutableStateOf(false) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }
    val latestImportState by rememberUpdatedState(importState)

    DisposableEffect(Unit) {
        onDispose {
            if (latestImportState !is ResultWrapper.Loading) onClearImportResult()
            viewModel.clearDeleteDataState()
            viewModel.clearDeleteAccountState()
        }
    }

    LaunchedEffect(result) {
        if (result is ResultWrapper.Success) password = ""
    }

    LaunchedEffect(deleteDataState) {
        if (deleteDataState is ResultWrapper.Success) {
            confirmDeleteData = false
            clearThumbnailCache()
            onDeleteAllDataSuccess()
            onRefreshGuestImport()
        }
    }

    LaunchedEffect(deleteAccountState) {
        if (deleteAccountState is ResultWrapper.Success) {
            confirmDeleteAccount = false
            clearThumbnailCache()
        }
    }

    val submitAction = {
        val iso = isoDate(birthDateText)
        viewModel.clearResult()
        val (message, invalidField) = when {
            guest && !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() ->
                t.invalidEmail to AccountValidationField.EMAIL
            guest && (password.isEmpty() || (registration && password.length < 6)) ->
                t.invalidPassword to AccountValidationField.PASSWORD
            (registration || !guest) && name.isBlank() ->
                t.invalidProfileName to AccountValidationField.NAME
            (registration || !guest) && iso == null ->
                t.invalidDate to AccountValidationField.BIRTH_DATE
            guest && registration && !cloudConsent ->
                t.cloudConsentRequired to AccountValidationField.CONSENT
            else -> "" to AccountValidationField.NONE
        }
        validationMessage = message
        errorField = invalidField
        if (message.isEmpty()) {
            when {
                !guest -> viewModel.saveProfile(name, iso!!)
                registration -> viewModel.register(email, password, name, iso!!)
                else -> viewModel.signIn(email, password)
            }
        }
    }

    AccountViewContent(
        account = account,
        result = result,
        loginEnabled = viewModel.loginEnabled,
        form = AccountForm(
            registration = registration,
            email = email,
            password = password,
            name = name,
            birthDateText = birthDateText,
            validationMessage = validationMessage,
            errorField = errorField,
            showPassword = showPassword,
            cloudConsent = cloudConsent,
        ),
        guestImport = guestImport,
        importState = importState,
        deleteDataState = deleteDataState,
        onRequestImport = { confirmImport = true },
        onRequestDeleteData = {
            viewModel.clearDeleteDataState()
            confirmDeleteData = true
        },
        onRequestDeleteAccount = {
            viewModel.clearDeleteAccountState()
            confirmDeleteAccount = true
        },
        onBack = onBack,
        onSignOut = viewModel::signOut,
        onEmail = {
            email = it
            if (errorField == AccountValidationField.EMAIL) {
                errorField = AccountValidationField.NONE
                validationMessage = ""
            }
        },
        onPassword = {
            password = it
            if (errorField == AccountValidationField.PASSWORD) {
                errorField = AccountValidationField.NONE
                validationMessage = ""
            }
        },
        onName = {
            name = it.take(120)
            if (errorField == AccountValidationField.NAME) {
                errorField = AccountValidationField.NONE
                validationMessage = ""
            }
        },
        onBirthDate = {
            birthDateText = it
            if (errorField == AccountValidationField.BIRTH_DATE) {
                errorField = AccountValidationField.NONE
                validationMessage = ""
            }
        },
        onTogglePassword = { showPassword = !showPassword },
        onToggleConsent = {
            cloudConsent = !cloudConsent
            if (errorField == AccountValidationField.CONSENT) {
                errorField = AccountValidationField.NONE
                validationMessage = ""
            }
        },
        onSubmit = submitAction,
        onSwitchMode = {
            registration = !registration
            validationMessage = ""
            errorField = AccountValidationField.NONE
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

    if ((confirmDeleteData || deleteDataState is ResultWrapper.Loading) && !guest) {
        DeleteAllDataDialog(
            state = deleteDataState,
            onConfirm = {
                viewModel.viewModelScope.launchAccountDataChange {
                    viewModel.deleteAllData()
                    viewModel.deleteDataState.first { it !is ResultWrapper.Loading }
                }
            },
            onDismiss = {
                if (deleteDataState !is ResultWrapper.Loading) {
                    confirmDeleteData = false
                    viewModel.clearDeleteDataState()
                }
            },
        )
    }

    if ((confirmDeleteAccount || deleteAccountState is ResultWrapper.Loading) && !guest) {
        DeleteAccountDialog(
            state = deleteAccountState,
            onConfirm = { currentPassword ->
                viewModel.viewModelScope.launchAccountDataChange {
                    viewModel.deleteAccount(currentPassword)
                    viewModel.deleteAccountState.first { it !is ResultWrapper.Loading }
                }
            },
            onDismiss = {
                if (deleteAccountState !is ResultWrapper.Loading) {
                    confirmDeleteAccount = false
                    viewModel.clearDeleteAccountState()
                }
            },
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
    val errorField: AccountValidationField = AccountValidationField.NONE,
    val showPassword: Boolean = false,
    val cloudConsent: Boolean = false,
)

@Composable
internal fun AccountViewContent(
    account: Account,
    result: ResultWrapper<Unit>?,
    loginEnabled: Boolean,
    form: AccountForm,
    onBack: () -> Unit,
    onSignOut: () -> Unit,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onName: (String) -> Unit,
    onBirthDate: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onToggleConsent: () -> Unit,
    onSubmit: () -> Unit,
    onSwitchMode: () -> Unit,
    guestImport: GuestImportSummary = GuestImportSummary(),
    importState: ResultWrapper<GuestImportResult>? = null,
    deleteDataState: ResultWrapper<Unit>? = null,
    onRequestImport: () -> Unit = {},
    onRequestDeleteData: () -> Unit = {},
    onRequestDeleteAccount: () -> Unit = {},
) {
    val t = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val guest = account.uid == GUEST_UID
    val (registration, email, password, name, birthDateText, validationMessage, errorField, showPassword, cloudConsent) = form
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
    val listenText = remember(
        title,
        instruction,
        account.email,
        name,
        birthDateText,
        guest,
        registration,
        t.cloudConsentLabel,
        guestImportSummary,
        notice,
        accountNotice,
        t.dataAndPrivacyIntro,
    ) {
        listOf(
            title,
            instruction,
            account.email,
            name,
            birthDateText,
            if (guest && registration) t.cloudConsentLabel else "",
            guestImportSummary,
            if (!guest) t.dataAndPrivacyIntro else "",
            notice,
            accountNotice,
        ).filter(String::isNotBlank).joinToString(". ")
    }

    Column(
        Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Header(title, onBack) {
            ListenButton(listenText, "conta")
        }
        Column(
            Modifier.padding(start = PageMargin, end = PageMargin, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GroupedCard {
                // Tinted instruction strip explaining what this screen does before any fields.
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
                            OutlinedTextField(
                                value = email,
                                onValueChange = onEmail,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge,
                                label = { Text(t.email, style = MaterialTheme.typography.bodyMedium) },
                                isError = errorField == AccountValidationField.EMAIL,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next,
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                ),
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = onPassword,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge,
                                label = { Text(t.password, style = MaterialTheme.typography.bodyMedium) },
                                isError = errorField == AccountValidationField.PASSWORD,
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = onTogglePassword) {
                                        Icon(
                                            imageVector = if (showPassword) AppIcons.HiddenEye else AppIcons.Eye,
                                            contentDescription = if (showPassword) t.hidePassword else t.showPassword,
                                            tint = SecondaryText,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (registration) ImeAction.Next else ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    onDone = {
                                        focusManager.clearFocus()
                                        if (!busy) onSubmit()
                                    },
                                ),
                            )
                        } else {
                            val large = largeText()
                            Text(
                                account.email,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = if (large) Int.MAX_VALUE else 1,
                                overflow = if (large) TextOverflow.Clip else TextOverflow.Ellipsis,
                            )
                        }
                        if (registration || !guest) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = onName,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge,
                                isError = errorField == AccountValidationField.NAME,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                ),
                                label = { Text(t.yourName, style = MaterialTheme.typography.bodyMedium) },
                            )
                            OutlinedTextField(
                                value = birthDateText,
                                onValueChange = onBirthDate,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(t.birthDate, style = MaterialTheme.typography.bodyMedium) },
                                supportingText = { Text(t.dateExample, style = MaterialTheme.typography.bodySmall) },
                                isError = errorField == AccountValidationField.BIRTH_DATE,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        if (!busy) onSubmit()
                                    },
                                ),
                            )
                        }
                        if (guest && registration) {
                            ConsentCheckboxRow(
                                checked = cloudConsent,
                                text = t.cloudConsentLabel,
                                isError = errorField == AccountValidationField.CONSENT,
                                onToggle = onToggleConsent,
                            )
                        }
                        if (notice.isNotBlank()) {
                            StatusMessage(
                                notice,
                                if (success) GreenTone else Tone(EmergencyBackground, EmergencyText),
                                if (success) AppIcons.Check else AppIcons.Alert,
                            )
                        }
                        if (busy) CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        PrimaryButton(if (guest) title else t.saveProfile, onSubmit, enabled = !busy)
                        if (guest && !busy) {
                            ActionLink(if (registration) t.alreadyRegistered else t.create, onSwitchMode, AppIcons.Person)
                        }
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
                val canErase = importState !is ResultWrapper.Loading
                GroupedCard(borderColor = DividerColor) {
                    Box(Modifier.fillMaxWidth().background(BlueTone.background).padding(16.dp)) {
                        Text(t.dataAndPrivacyTitle, style = MaterialTheme.typography.titleSmall, color = MidnightBlue)
                    }
                    HorizontalDivider(color = DividerColor)
                    AccountActionRow(
                        title = t.signOut,
                        subtitle = t.signOutSubtitle,
                        icon = AppIcons.Person,
                        onClick = onSignOut,
                    )
                    HorizontalDivider(color = DividerColor)
                    Column(
                        Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(t.dataAndPrivacyIntro, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                        if (deleteDataState is ResultWrapper.Success) {
                            StatusMessage(t.deleteAllDataSuccess, GreenTone, AppIcons.Check)
                        }
                    }
                    HorizontalDivider(color = DividerColor)
                    AccountActionRow(
                        title = t.deleteAllDataButton,
                        subtitle = t.deleteAllDataSubtitle,
                        icon = AppIcons.Trash,
                        destructive = true,
                        enabled = canErase,
                        onClick = onRequestDeleteData,
                    )
                    HorizontalDivider(color = DividerColor)
                    AccountActionRow(
                        title = t.deleteAccountButton,
                        subtitle = t.deleteAccountSubtitle,
                        icon = AppIcons.Alert,
                        destructive = true,
                        enabled = canErase,
                        onClick = onRequestDeleteAccount,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val accent = when {
        !enabled -> SecondaryText
        destructive -> EmergencyText
        else -> VendanzaBlue
    }
    val large = largeText()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (destructive && enabled) EmergencyBackground.copy(alpha = 0.45f) else Paper)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = if (large) 12.dp else 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (large) 8.dp else 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = accent)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
        }
        Icon(AppIcons.Next, contentDescription = null, tint = SecondaryText, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun DeleteAllDataDialog(
    state: ResultWrapper<Unit>?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalAppStrings.current
    val busy = state is ResultWrapper.Loading
    AppDialog(t.deleteAllDataTitle, close = { if (!busy) onDismiss() }) {
        Text(t.deleteAllDataBody, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
        if (state is ResultWrapper.Error) {
            StatusMessage(
                text = t.messageFor(state.reason),
                tone = Tone(EmergencyBackground, EmergencyText),
                icon = AppIcons.Alert,
            )
        }
        if (busy) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = EmergencyText, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                Text(t.deleteAllDataInProgress, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
            }
        } else {
            PrimaryButton(
                text = t.deleteAllDataConfirm,
                onClick = onConfirm,
                icon = AppIcons.Trash,
                background = EmergencyText,
            )
            OutlineButton(t.cancel, onDismiss)
        }
    }
}

@Composable
private fun DeleteAccountDialog(
    state: ResultWrapper<Unit>?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var missingPassword by remember { mutableStateOf(false) }
    val busy = state is ResultWrapper.Loading

    fun submit() {
        if (password.isBlank()) {
            missingPassword = true
            return
        }
        focusManager.clearFocus()
        onConfirm(password)
    }

    AppDialog(t.deleteAccountTitle, close = { if (!busy) onDismiss() }) {
        Text(t.deleteAccountBody, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
        Text(t.deleteAccountPasswordPrompt, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                missingPassword = false
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
            textStyle = MaterialTheme.typography.bodyLarge,
            label = { Text(t.password, style = MaterialTheme.typography.bodyMedium) },
            isError = missingPassword || state is ResultWrapper.Error,
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }, enabled = !busy) {
                    Icon(
                        imageVector = if (showPassword) AppIcons.HiddenEye else AppIcons.Eye,
                        contentDescription = if (showPassword) t.hidePassword else t.showPassword,
                        tint = SecondaryText,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (!busy) submit() },
            ),
        )
        val errorText = when {
            missingPassword -> t.enterCurrentPassword
            state is ResultWrapper.Error -> t.messageFor(state.reason)
            else -> ""
        }
        if (errorText.isNotBlank()) {
            StatusMessage(
                text = errorText,
                tone = Tone(EmergencyBackground, EmergencyText),
                icon = AppIcons.Alert,
            )
        }
        if (busy) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = EmergencyText, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                Text(t.deleteAccountInProgress, style = MaterialTheme.typography.bodyLarge, color = MidnightBlue)
            }
        } else {
            PrimaryButton(
                text = t.deleteAccountConfirm,
                onClick = ::submit,
                icon = AppIcons.Alert,
                background = EmergencyText,
            )
            OutlineButton(t.cancel, onDismiss)
        }
    }
}

internal fun isoDate(text: String): String? {
    val match = DATE_INPUT_PATTERN.matchEntire(text.trim().replace(DATE_SEPARATOR_PATTERN, "/")) ?: return null
    val day = match.groupValues[1].padStart(2, '0')
    val month = match.groupValues[2].padStart(2, '0')
    val yearText = match.groupValues[3]
    val year = yearText.toIntOrNull() ?: return null
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    if (year !in 1900..currentYear) return null
    val normalized = "$day/$month/$yearText"
    val format = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply { isLenient = false }
    val data = runCatching { format.parse(normalized) }.getOrNull() ?: return null
    if (data.after(Date())) return null
    return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(data)
}

@Composable
private fun ConsentCheckboxRow(
    checked: Boolean,
    text: String,
    isError: Boolean = false,
    onToggle: () -> Unit,
) {
    val border = when {
        isError && !checked -> EmergencyText
        checked -> VendanzaBlue
        else -> DividerColor
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (checked) BlueTone.background else Paper,
        border = BorderStroke(1.dp, border),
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
                border = if (checked) null else BorderStroke(2.dp, if (isError) EmergencyText else SecondaryText),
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
