package pt.upca.vendanzacare.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Brand colours and their contrast ratios against white.
val VendanzaBlue = Color(0xFF0B5FA5)      // 6.57:1 on white
val CareTeal = Color(0xFF00786B)          // 5.39:1 on white
val DarkTeal = Color(0xFF006056)          // 7.48:1 on white
val MidnightBlue = Color(0xFF0B1A2B)      // 17.55:1 on white
val OnBlueContainer = Color(0xFF06355C)

// White cards sit on a warm background.
val Sand = Color(0xFFF5F2EC)
val SurfaceSubtle = Color(0xFFEFEBE3)
val Paper = Color(0xFFFFFFFF)
val DividerColor = Color(0xFFE4DED3)
val OutlineColor = Color(0xFF6E747A)      // 4.2:1 on Sand for text-field borders

val PrimaryText = MidnightBlue
val SecondaryText = Color(0xFF4D5A63)     // 6.35:1 on Sand, 7.1:1 on white

// Emergency and warning colours.
val EmergencyBackground = Color(0xFFFDE3DF)
val EmergencyText = Color(0xFF8C1D18)     // 7.5:1 on EmergencyBackground
val EmergencyBorder = Color(0xFFE5A69E)
val WarningBackground = Color(0xFFFFF1D0)
val WarningText = Color(0xFF6B4A00)       // 7.2:1 on WarningBackground
val WarningBorder = Color(0xFFE2C068)

// Dark-surface controls and disabled states.
val SecondaryTextOnDark = Color(0xFFD5E2EC)
val DisabledDarkBackground = Color(0xFF1E3248)
val DisabledDarkBorder = Color(0xFF36506B)

val DoseGradient = Brush.linearGradient(listOf(VendanzaBlue, Color(0xFF00695E)))

/** Background and foreground colours for a guide topic. */
data class Tone(val background: Color, val ink: Color)

val BlueTone = Tone(Color(0xFFE2EDF8), VendanzaBlue)
val TealTone = Tone(Color(0xFFDCF0EB), Color(0xFF00685C))
val GreenTone = Tone(Color(0xFFE2F0DD), Color(0xFF2D6A29))
val OchreTone = Tone(Color(0xFFFBF0D9), Color(0xFF7A4E00))
