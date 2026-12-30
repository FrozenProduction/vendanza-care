package pt.upca.vendanzacare.ui.contacts

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.util.UUID
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.NationalContacts
import pt.upca.vendanzacare.ui.components.AppDialog
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.CircleIcon
import pt.upca.vendanzacare.ui.components.DividerBorder
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.Header
import pt.upca.vendanzacare.ui.components.HighlightCard
import pt.upca.vendanzacare.ui.components.ListenButton
import pt.upca.vendanzacare.ui.components.OutlineButton
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.PrivacyNote
import pt.upca.vendanzacare.ui.components.RoundButton
import pt.upca.vendanzacare.ui.components.SecondaryButton
import pt.upca.vendanzacare.ui.components.SectionTitle
import pt.upca.vendanzacare.ui.components.TouchTarget
import pt.upca.vendanzacare.ui.components.sideStripe
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.EmergencyBackground
import pt.upca.vendanzacare.ui.theme.EmergencyBorder
import pt.upca.vendanzacare.ui.theme.EmergencyText
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Paper
import pt.upca.vendanzacare.ui.theme.SecondaryText
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.PreviewTheme
import pt.upca.vendanzacare.ui.util.openDialer

private val EmergencyCardBorder = BorderStroke(1.5.dp, EmergencyBorder)
private const val CONTACT_NAME_LIMIT = 120
private const val CONTACT_NUMBER_LIMIT = 40

@Composable
fun ContactsView(
    contacts: List<Contact>,
    readContact: suspend (Uri) -> Pair<String, String>?,
    onSave: (Contact) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    guest: Boolean = true,
) {
    val t = LocalAppStrings.current
    var dialogOpen by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf("") }
    var draftName by rememberSaveable { mutableStateOf("") }
    var draftNumber by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Contact?>(null) }
    var pickerUnavailable by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun openEditor(contact: Contact) {
        editingId = contact.id
        draftName = contact.name.take(CONTACT_NAME_LIMIT)
        draftNumber = contact.number.take(CONTACT_NUMBER_LIMIT)
        dialogOpen = true
    }

    fun closeEditor() {
        dialogOpen = false
        editingId = ""
        draftName = ""
        draftNumber = ""
    }

    val pick = rememberLauncherForActivityResult(PickPhoneNumber()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val picked = readContact(uri)
            if (picked == null) {
                pickerUnavailable = true
            } else {
                pickerUnavailable = false
                openEditor(Contact(id = "", name = picked.first, number = picked.second))
            }
        }
    }

    ContactsViewContent(contacts, pickerUnavailable, ::openEditor, onBack, guest) {
        runCatching { pick.launch(Unit) }.onFailure { pickerUnavailable = true }
    }
    if (dialogOpen) {
        ContactDialog(
            isNew = editingId.isBlank(),
            name = draftName,
            number = draftNumber,
            onName = { draftName = it.take(CONTACT_NAME_LIMIT) },
            onNumber = { draftNumber = it.take(CONTACT_NUMBER_LIMIT) },
            onSave = {
                val number = draftNumber.trim()
                onSave(Contact(
                    id = editingId.ifBlank { UUID.randomUUID().toString() },
                    name = draftName.trim().ifBlank { number },
                    number = number,
                ))
                closeEditor()
            },
            onDelete = {
                pendingDelete = contacts.firstOrNull { it.id == editingId }
                closeEditor()
            },
            onClose = ::closeEditor,
        )
    }
    pendingDelete?.let { contact ->
        AppDialog(t.deletionTitleFor(contact.name), { pendingDelete = null }) {
            Text(t.deleteContactText, style = MaterialTheme.typography.bodyLarge)
            PrimaryButton(
                text = t.delete,
                onClick = {
                    pendingDelete = null
                    onDelete(contact.id)
                },
                background = EmergencyText,
            )
            OutlineButton(t.cancel, { pendingDelete = null })
        }
    }
}

@Composable
fun ContactsViewContent(
    contacts: List<Contact>,
    pickerUnavailable: Boolean,
    onEdit: (Contact) -> Unit,
    onBack: () -> Unit,
    guest: Boolean = true,
    onPick: () -> Unit,
) {
    val t = LocalAppStrings.current
    val listenText = remember(t, contacts) {
        (listOf(
            t.contactsIntro, t.emergency, NationalContacts.EMERGENCY_112, t.callSns24, t.poisonCentre,
            NationalContacts.POISON_CENTRE_DISPLAY,
        ) + contacts.flatMap { listOf(it.name, it.number) }).joinToString(". ")
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = PageMargin, end = PageMargin, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header", contentType = "header") {
                Header(t.emergencyContacts, onBack, horizontalInset = 0.dp) {
                    ListenButton(listenText, "contactos")
                }
                Text(t.contactsIntro, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
            }

            // Show the emergency number before other contacts.
            item(key = "emergency-112", contentType = "emergency") { EmergencyCard(Modifier.padding(top = 8.dp)) }

            item(key = "national-title", contentType = "section-header") {
                SectionTitle(t.nationalNumbers, Modifier.padding(top = 12.dp))
            }
            item(key = "national-group", contentType = "contacts-group") {
                GroupedCard {
                    ContactRow(
                        title = t.sns24,
                        number = NationalContacts.SNS24_DISPLAY,
                        detail = t.sns24Text,
                        icon = AppIcons.Conversation,
                        tone = BlueTone,
                        accent = BlueTone.ink,
                    )
                    HorizontalDivider(color = DividerColor)
                    ContactRow(
                        title = t.poisonCentre,
                        number = NationalContacts.POISON_CENTRE_DISPLAY,
                        detail = t.poisonCentreText,
                        icon = AppIcons.Bottle,
                        tone = TealTone,
                        accent = TealTone.ink,
                    )
                }
            }

            item(key = "personal-title", contentType = "section-header") {
                SectionTitle(t.myContacts, Modifier.padding(top = 12.dp))
            }
            if (contacts.isEmpty()) {
                item(key = "personal-empty", contentType = "empty") {
                    Text(t.emptyContacts, style = MaterialTheme.typography.bodyLarge, color = SecondaryText)
                }
            } else {
                item(key = "personal-group", contentType = "contacts-group") {
                    GroupedCard {
                        contacts.forEachIndexed { index, c ->
                            if (index > 0) HorizontalDivider(color = DividerColor)
                            ContactRow(
                                title = c.name,
                                number = c.number,
                                icon = AppIcons.Person,
                                tone = TealTone,
                                accent = TealTone.ink,
                                onEdit = { onEdit(c) },
                            )
                        }
                    }
                }
            }
            if (pickerUnavailable) {
                item(key = "picker-warning", contentType = "warning") { HighlightCard(t.noContacts) }
            }
            item(key = "actions", contentType = "actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    PrimaryButton(
                        text = t.addContact,
                        onClick = { onEdit(Contact(id = "", name = "", number = "")) },
                        icon = AppIcons.Plus,
                    )
                    SecondaryButton(
                        text = t.fromPhone,
                        onClick = onPick,
                        icon = AppIcons.Person,
                    )
                }
            }
            item(key = "privacy", contentType = "privacy") {
                PrivacyNote(if (guest) t.contactsOnPhoneOnly else t.contactsSyncedInCloud)
            }
        }
    }
}

/** Both the emergency card and its phone button open the dialer with 112 selected. */
@Composable
private fun EmergencyCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val t = LocalAppStrings.current
    val form = MaterialTheme.shapes.large
    Surface(
        onClick = { openDialer(context, NationalContacts.EMERGENCY_112) },
        modifier = modifier.fillMaxWidth(),
        shape = form,
        color = EmergencyBackground,
        border = EmergencyCardBorder,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .sideStripe(EmergencyText, 5.dp)
                .padding(start = 19.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t.emergency, style = MaterialTheme.typography.titleMedium, color = EmergencyText)
                Text(NationalContacts.EMERGENCY_112, style = MaterialTheme.typography.headlineMedium, color = EmergencyText)
                Text(t.emergencyText, style = MaterialTheme.typography.bodyMedium, color = EmergencyText)
            }
            Spacer(Modifier.width(12.dp))
            RoundButton(
                AppIcons.Phone,
                t.dialLabel(NationalContacts.EMERGENCY_112),
                { openDialer(context, NationalContacts.EMERGENCY_112) },
                background = EmergencyText,
                ink = Color.White,
            )
        }
    }
}

/** Tap a row to open the dialer. Personal contacts also have an edit button. */
@Composable
private fun ContactRow(
    title: String,
    number: String,
    icon: ImageVector,
    tone: Tone,
    accent: Color,
    detail: String? = null,
    onEdit: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val t = LocalAppStrings.current
    val call = { openDialer(context, MedicationRules.dialableNumber(number)) }
    Surface(
        onClick = call,
        color = Paper,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .sideStripe(accent, 4.dp)
                .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!largeText()) CircleIcon(icon, tone, size = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MidnightBlue)
                    Text(number, style = MaterialTheme.typography.titleLarge, color = tone.ink)
                }
                if (onEdit != null) RoundButton(AppIcons.Pencil, t.editContact, onEdit)
                else RoundButton(AppIcons.Phone, t.dialLabel(title), call, background = tone.background, ink = tone.ink)
            }
            if (detail != null) {
                Spacer(Modifier.height(8.dp))
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
            }
        }
    }
}

/** Create or edit a contact using name suggestions and a phone keypad. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContactDialog(
    isNew: Boolean,
    name: String,
    number: String,
    onName: (String) -> Unit,
    onNumber: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val t = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    var showError by rememberSaveable { mutableStateOf(false) }
    val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VendanzaBlue, focusedLabelColor = VendanzaBlue)
    val submitContact = {
        if (MedicationRules.isValidNumber(number)) {
            onSave()
        } else {
            showError = true
        }
    }

    AppDialog(if (isNew) t.newContact else t.editContact, onClose) {
        if (isNew) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in t.contactSuggestions) {
                    val chosen = name == s
                    Surface(
                        onClick = { onName(s) },
                        modifier = Modifier.heightIn(min = TouchTarget),
                        shape = MaterialTheme.shapes.small,
                        color = if (chosen) TealTone.ink else Paper,
                        contentColor = if (chosen) Paper else MidnightBlue,
                        border = if (chosen) null else DividerBorder,
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(s, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = onName,
            label = { Text(t.contactName, style = MaterialTheme.typography.bodyMedium) },
            supportingText = { Text(t.contactNameHelp, style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
            ),
            colors = colors,
            modifier = Modifier.fillMaxWidth(),
        )
        val error = showError && !MedicationRules.isValidNumber(number)
        OutlinedTextField(
            value = number,
            onValueChange = onNumber,
            label = { Text(t.number, style = MaterialTheme.typography.bodyMedium) },
            supportingText = {
                Text(if (error) t.invalidNumber else t.numberHelp, style = MaterialTheme.typography.bodySmall)
            },
            isError = error,
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    submitContact()
                },
            ),
            colors = colors,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!isNew) {
            TextButton(modifier = Modifier.sizeIn(minWidth = 56.dp, minHeight = 56.dp), onClick = onDelete) {
                Text(t.deleteContact, color = EmergencyText, style = MaterialTheme.typography.labelLarge)
            }
        }
        PrimaryButton(t.save, submitContact)
        OutlineButton(t.cancel, onClose)
    }
}

/** Return the selected phone row URI, or null if the picker was cancelled. */
private class PickPhoneNumber : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}

@Preview(showBackground = true)
@Composable
private fun ContactsViewPreview() {
    PreviewTheme {
        ContactsViewContent(listOf(Contact("sample", "Centro de saúde", "000")), false, {}, {}, true) {}
    }
}
