package pt.upca.vendanzacare.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp
import pt.upca.vendanzacare.ui.theme.BlueTone
import pt.upca.vendanzacare.ui.theme.GreenTone
import pt.upca.vendanzacare.ui.theme.OchreTone
import pt.upca.vendanzacare.ui.theme.TealTone
import pt.upca.vendanzacare.ui.theme.Tone

object AppIcons {
    val Home by lazy { icon("M3.5 10.5 12 3.5l8.5 7", "M5.5 9v11h13V9", "M10 20v-5h4v5") }
    val Guides by lazy {
        icon(
            "M12 6.5C10 5 7 4.5 3.5 4.5v14c3.5 0 6.5.5 8.5 2 2-1.5 5-2 8.5-2v-14c-3.5 0-6.5.5-8.5 2z",
            "M12 6.5v14",
        )
    }
    val Pill by lazy { icon("M7 8.5h10a3.5 3.5 0 0 1 0 7H7a3.5 3.5 0 0 1 0-7z", "M12 8.5v7", rotation = -45f) }
    val Controls by lazy {
        icon(
            "M4 7h9", "M17 7h3", "M13 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0z",
            "M4 17h3", "M11 17h9", "M7 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0z",
        )
    }
    val Back by lazy { icon("M15 5l-7 7 7 7") }
    val Eye by lazy { icon("M2 12c4-8 16-8 20 0-4 8-16 8-20 0z", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0z") }
    val HiddenEye by lazy { icon("M3 9c4 7 14 7 18 0", "M6 13l-2 3", "M12 15v3", "M18 13l2 3") }
    val Next by lazy { icon("M9.5 5.5 16 12l-6.5 6.5") }
    val Share by lazy {
        icon("M12 3.5v11", "M7.5 8 12 3.5 16.5 8", "M5 12.5v6a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-6")
    }
    val Import by lazy {
        icon("M12 3.5v11", "M7.5 10 12 14.5 16.5 10", "M5 12.5v6a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-6")
    }
    val Phone by lazy {
        icon(
            "M5 3.5h3.5l1.8 4.5-2.3 1.4a11 11 0 0 0 6.1 6.1l1.4-2.3 4.5 1.8V19a2 2 0 0 1-2 2A16.5 16.5 0 0 1 3 5.5a2 2 0 0 1 2-2z",
        )
    }
    val Microphone by lazy {
        icon("M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0z", "M5 10v1a7 7 0 0 0 14 0v-1", "M12 18v3", "M9 21h6")
    }
    val Listen by lazy {
        icon("M4 9.5h3.5L12 5.5v13l-4.5-4H4z", "M15.5 9a4 4 0 0 1 0 6", "M18.5 6.5a7.5 7.5 0 0 1 0 11")
    }
    val Stop by lazy { icon(filled = "M7 6h10a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z") }
    val Play by lazy { icon(filled = "M7 5.5l12 6.5-12 6.5z") }
    val Pause by lazy { icon("M8 5.5v13", "M16 5.5v13") }
    val Replay by lazy { icon("M4.5 12a7.5 7.5 0 1 0 2.2-5.3L4.5 9", "M4.5 4.5V9H9") }
    val Video by lazy {
        icon(
            "M4 6h16a1.5 1.5 0 0 1 1.5 1.5v9A1.5 1.5 0 0 1 20 18H4a1.5 1.5 0 0 1-1.5-1.5v-9A1.5 1.5 0 0 1 4 6z",
            filled = "M10 9.2l5.5 2.8-5.5 2.8z",
        )
    }
    val Minus by lazy { icon("M5 12h14") }
    val Plus by lazy { icon("M12 5v14", "M5 12h14") }
    val Check by lazy { icon("M5 12.5l4.5 4.5L19 7.5") }
    val Close by lazy { icon("M6.5 6.5l11 11", "M17.5 6.5l-11 11") }
    val Clock by lazy { icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0z", "M12 7.5V12l3 2") }
    val Trash by lazy {
        icon("M4.5 7h15", "M9.5 7V4.5h5V7", "M6.5 7l1 13h9l1-13", "M10 11v5.5", "M14 11v5.5")
    }
    val Camera by lazy {
        icon(
            "M4 7.5h3l1.5-2.5h7L17 7.5h3a1 1 0 0 1 1 1V19a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8.5a1 1 0 0 1 1-1z",
            "M8.5 13a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0z",
        )
    }
    val Picture by lazy {
        icon(
            "M5 4.5h14a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1-1.5 1.5H5A1.5 1.5 0 0 1 3.5 18V6A1.5 1.5 0 0 1 5 4.5z",
            "M3.5 16.5l5-5 4 4 2.5-2.5 5.5 5.5",
            "M14.5 9a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0z",
        )
    }
    val Lock by lazy {
        icon(
            "M7 11h10a1 1 0 0 1 1 1v7.5a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V12a1 1 0 0 1 1-1z",
            "M8.5 11V8a3.5 3.5 0 0 1 7 0v3",
        )
    }
    val Bell by lazy { icon("M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15z", "M10 20.5a2 2 0 0 0 4 0") }
    val Question by lazy {
        icon(
            "M5 4.5h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2h-8l-5 3.5v-3.5H5a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2z",
            "M10 9a2 2 0 1 1 2.8 1.8c-.5.3-.8.7-.8 1.3",
            "M12 14.6v.01",
        )
    }
    val CalendarUtils by lazy {
        icon(
            "M5.5 5.5h13a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-13a1 1 0 0 1-1-1v-13a1 1 0 0 1 1-1z",
            "M4.5 10h15", "M8.5 3.5v4", "M15.5 3.5v4",
        )
    }
    val Pencil by lazy { icon("M4 20h4L19 9l-4-4L4 16z", "M13 7l4 4") }
    val Globe by lazy {
        icon(
            "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0z", "M3 12h18",
            "M12 3c2.5 2.5 3.5 5.5 3.5 9s-1 6.5-3.5 9c-2.5-2.5-3.5-5.5-3.5-9s1-6.5 3.5-9z",
        )
    }
    val Info by lazy { icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0z", "M12 11v5.5", "M12 7.8v.01") }
    val TextSize by lazy { icon("M3 19l5-13 5 13", "M4.8 14.5h6.4", "M14 19l3.5-9 3.5 9", "M15.2 16h4.6") }

    val Person by lazy { icon("M8 8a4 4 0 1 0 8 0a4 4 0 1 0-8 0z", "M4.5 20.5c.8-3.8 3.9-6 7.5-6s6.7 2.2 7.5 6") }
    val Conversation by lazy {
        icon(
            "M5 4.5h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2h-8l-5 3.5v-3.5H5a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2z",
            "M8 9.5h8", "M8 13h5",
        )
    }
    val Scales by lazy {
        icon(
            "M12 4v16", "M8 20h8", "M5 7h14",
            "M5 7l-3 6.5a3 3 0 0 0 6 0z", "M19 7l-3 6.5a3 3 0 0 0 6 0z",
        )
    }
    val Drop by lazy {
        icon(
            "M12 3.5c3.2 4.2 6 7.4 6 10.8a6 6 0 0 1-12 0c0-3.4 2.8-6.6 6-10.8z",
            "M9.3 14.5a2.7 2.7 0 0 0 2.7 2.7",
        )
    }
    val Bed by lazy {
        icon("M3 6v14", "M3 16h18", "M21 20v-6.5a3 3 0 0 0-3-3h-7.5V16", "M5.5 11.5a2 2 0 1 0 4 0a2 2 0 1 0-4 0z")
    }
    val Alert by lazy {
        icon(
            "M10.3 4.2 2.6 17.5a2 2 0 0 0 1.7 3h15.4a2 2 0 0 0 1.7-3L13.7 4.2a2 2 0 0 0-3.4 0z",
            "M12 9.5v4.5", "M12 17.2v.01",
        )
    }
    val Bottle by lazy {
        icon(
            "M7.5 3.5h9v3.5h-9z",
            "M6 7h12v12.5a1.5 1.5 0 0 1-1.5 1.5h-9A1.5 1.5 0 0 1 6 19.5z",
            "M12 11v6", "M9 14h6",
        )
    }
    val Steps by lazy { icon("M3.5 20.5h5v-5h5v-5h5v-5h2", "M3.5 20.5h17") }
    val Child by lazy {
        icon(
            "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0z",
            "M9 10.5v.01", "M15 10.5v.01", "M8.8 14.5a4 4 0 0 0 6.4 0",
            "M12 3c-1.5 1.5-1 3 .5 3",
        )
    }
    val Shield by lazy {
        icon(
            "M12 3 19.5 6v5.5c0 4.6-3.2 8.3-7.5 9.5-4.3-1.2-7.5-4.9-7.5-9.5V6z",
            "M8.8 12.2l2.2 2.2 4.2-4.4",
        )
    }
    val Syringe by lazy {
        icon(
            "M7 9h9v6H7a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1z",
            "M2.5 12H6", "M2.5 9.5v5", "M9.5 9v2.5", "M12.5 9v2.5", "M16 12h5.5",
            rotation = -45f,
        )
    }
}

fun guideIcon(key: String): ImageVector = when (key) {
    "pessoa" -> AppIcons.Person
    "falar" -> AppIcons.Conversation
    "direitos" -> AppIcons.Scales
    "maos" -> AppIcons.Drop
    "cirurgia" -> AppIcons.Bed
    "medicacao" -> AppIcons.Pill
    "erro" -> AppIcons.Alert
    "caixa" -> AppIcons.Bottle
    "queda" -> AppIcons.Steps
    "crianca" -> AppIcons.Child
    "escudo" -> AppIcons.Shield
    "vacina" -> AppIcons.Syringe
    else -> AppIcons.Info
}

fun guideTone(key: String): Tone = when (key) {
    "pessoa", "direitos", "cirurgia" -> BlueTone
    "falar", "maos", "escudo" -> TealTone
    "vacina", "crianca", "queda" -> GreenTone
    "medicacao", "caixa", "erro" -> OchreTone
    else -> BlueTone
}

private fun icon(vararg strokePaths: String, filled: String? = null, rotation: Float = 0f): ImageVector =
    ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        group(rotate = rotation, pivotX = 12f, pivotY = 12f) {
            for (strokePath in strokePaths) {
                addPath(
                    pathData = addPathNodes(strokePath),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
            if (filled != null) addPath(pathData = addPathNodes(filled), fill = SolidColor(Color.Black))
        }
    }.build()
