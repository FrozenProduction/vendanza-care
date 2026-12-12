package pt.upca.vendanzacare.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.R
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.largeText
import pt.upca.vendanzacare.ui.util.LocalAppStrings

@Composable
fun ScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    horizontalInset: Dp = PageMargin,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalInset, end = horizontalInset, top = 20.dp, bottom = 4.dp),
    ) {
        val titleContent: @Composable (Modifier) -> Unit = {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MidnightBlue,
                modifier = it.semantics { heading() })
        }
        if (largeText() && action != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { action() }
            titleContent(Modifier)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                titleContent(Modifier.weight(1f))
                if (action != null) {
                    Spacer(Modifier.width(10.dp))
                    action()
                }
            }
        }
        // under the row, not beside the title: next to an action button it wrapped one word per line
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** Header of a pushed screen: round back button + title. Replaces Material's TopAppBar, which ellipsised long titles. */
@Composable
fun Header(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, horizontalInset: Dp = PageMargin, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(start = horizontalInset, end = horizontalInset, top = 8.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            RoundButton(AppIcons.Back, LocalAppStrings.current.back, onBack)
            action?.invoke()
        }
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MidnightBlue,
            modifier = Modifier.semantics { heading() })
    }
}

/** Section label inside a screen. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MidnightBlue,
        modifier = modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

@Composable
fun BrandBar(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.marca_horizontal),
        contentDescription = LocalAppStrings.current.brand,
        modifier = modifier.height(26.dp),
    )
}
