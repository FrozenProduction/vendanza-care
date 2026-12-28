package pt.upca.vendanzacare.ui.medication.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.SectionTitle
import pt.upca.vendanzacare.ui.theme.DividerColor
import pt.upca.vendanzacare.ui.theme.VendanzaBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

@Composable
internal fun FormStep(number: Int, title: String, content: @Composable () -> Unit) {
    GroupedCard {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .sizeIn(minWidth = 30.dp, minHeight = 30.dp)
                        .background(VendanzaBlue, CircleShape)
                        .padding(horizontal = if (largeText()) 8.dp else 0.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$number", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                SectionTitle(title)
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
internal fun FormField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    help: String = "",
    words: Boolean = false,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val handleAction = onImeAction ?: {
        if (imeAction == ImeAction.Next) {
            focusManager.moveFocus(FocusDirection.Down)
        } else {
            focusManager.clearFocus()
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        supportingText = if (help.isBlank()) null else ({ Text(help, style = MaterialTheme.typography.bodySmall) }),
        isError = isError,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(
            capitalization = if (words) KeyboardCapitalization.Words else KeyboardCapitalization.Sentences,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onNext = { handleAction() },
            onDone = { handleAction() },
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VendanzaBlue,
            focusedLabelColor = VendanzaBlue,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun MedicationForm(
    name: String, dose: String, ingredient: String, strength: String, form: String, note: String,
    onName: (String) -> Unit, onDose: (String) -> Unit, onIngredient: (String) -> Unit,
    onStrength: (String) -> Unit, onForm: (String) -> Unit, onNote: (String) -> Unit,
    nameError: Boolean = false,
) {
    val t = LocalAppStrings.current
    FormStep(2, t.detailsStep) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FormField(name, onName, t.name, t.nameHelp, words = true, isError = nameError)
            FormField(ingredient, onIngredient, t.ingredient)
            FormField(strength, onStrength, t.strength)
            FormField(form, onForm, t.form)
            HorizontalDivider(color = DividerColor)
            FormField(dose, onDose, t.dose, t.doseHelp)
            FormField(note, onNote, t.note, t.noteHelp, imeAction = ImeAction.Done)
        }
    }
}
