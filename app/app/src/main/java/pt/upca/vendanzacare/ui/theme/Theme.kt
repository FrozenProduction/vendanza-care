package pt.upca.vendanzacare.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.domain.MAX_TEXT_SCALE
import pt.upca.vendanzacare.ui.components.TouchTarget

private val LightColors = lightColorScheme(
    primary = VendanzaBlue,
    onPrimary = Color.White,
    primaryContainer = BlueTone.background,
    onPrimaryContainer = Color(0xFF06355C),
    secondary = CareTeal,
    onSecondary = Color.White,
    secondaryContainer = TealTone.background,
    onSecondaryContainer = DarkTeal,
    tertiary = DarkTeal,
    onTertiary = Color.White,
    background = Sand,
    onBackground = PrimaryText,
    surface = Paper,
    onSurface = PrimaryText,
    surfaceVariant = Color(0xFFEFEBE3),
    onSurfaceVariant = SecondaryText,
    surfaceContainerHigh = Paper,
    surfaceContainerHighest = Color(0xFFEFEBE3),
    outline = Color(0xFF6E747A), // 4.2:1 on Sand: text-field borders need ≥ 3:1
    outlineVariant = DividerColor,
    error = EmergencyText,
    onError = Color.White,
    errorContainer = EmergencyBackground,
    onErrorContainer = EmergencyText,
)

/** Shared corner radii for controls and grouped surfaces. */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp),
)

/** Combined font scale at which [largeText] switches responsive layouts to one column. */
const val SINGLE_COLUMN_SCALE = 1.3f

@Composable
fun VendanzaCareTheme(scale: Float = 1f, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val total = (density.fontScale * scale).coerceAtMost(maxOf(MAX_TEXT_SCALE, density.fontScale))
    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides TouchTarget,
        LocalDensity provides Density(density.density, total),
    ) {
        MaterialTheme(colorScheme = LightColors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

/** True when text is big enough that side-by-side layouts would squeeze words onto one-word lines. */
@Composable
fun largeText(): Boolean = LocalDensity.current.fontScale >= SINGLE_COLUMN_SCALE
