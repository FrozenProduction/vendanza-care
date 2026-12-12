package pt.upca.vendanzacare.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import pt.upca.vendanzacare.R

val Atkinson = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_semibold, FontWeight.SemiBold),
    Font(R.font.atkinson_bold, FontWeight.Bold),
    Font(R.font.atkinson_extrabold, FontWeight.ExtraBold),
)

/** @param spacing tracking as a fraction of the size (-0.01 = -1 %). */
private fun textStyleFor(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = Atkinson,
    fontFeatureSettings = "tnum",
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    // in sp, not em: Material's text field animates its label between our styles and its own defaults,
    // which are in sp, and lerping em with sp throws IllegalArgumentException
    letterSpacing = (spacing * size).sp,
)

val AppTypography = Typography(
    displayLarge = textStyleFor(56, 60, FontWeight.ExtraBold, -0.02),
    displayMedium = textStyleFor(48, 52, FontWeight.ExtraBold, -0.02),
    displaySmall = textStyleFor(36, 42, FontWeight.ExtraBold, -0.015),
    headlineLarge = textStyleFor(34, 40, FontWeight.ExtraBold, -0.01),
    headlineMedium = textStyleFor(30, 36, FontWeight.ExtraBold, -0.01),
    headlineSmall = textStyleFor(25, 31, FontWeight.Bold, -0.01),
    titleLarge = textStyleFor(22, 28, FontWeight.Bold),
    titleMedium = textStyleFor(20, 26, FontWeight.Bold),
    titleSmall = textStyleFor(18, 24, FontWeight.SemiBold),
    bodyLarge = textStyleFor(19, 29, FontWeight.Normal),
    bodyMedium = textStyleFor(17, 25, FontWeight.Normal),
    // every slot is set: an unset one falls back to Roboto (the text-field label floats into bodySmall)
    bodySmall = textStyleFor(15, 21, FontWeight.Normal),
    labelLarge = textStyleFor(18, 22, FontWeight.Bold),
    labelMedium = textStyleFor(15, 19, FontWeight.SemiBold, 0.01),
    labelSmall = textStyleFor(14, 18, FontWeight.Bold, 0.04),
)

const val MAX_TEXT_SCALE = 2.0f
