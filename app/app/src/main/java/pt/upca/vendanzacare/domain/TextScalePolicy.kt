package pt.upca.vendanzacare.domain

/** Supported accessibility text-scaling tiers (WCAG 2.1 AA 1.4.4 up to 200%). */
const val NORMAL_TEXT_SCALE = 1.0f
const val LARGE_TEXT_SCALE = 1.5f
const val MAX_TEXT_SCALE = 2.0f

/** Maps current and legacy saved scales (e.g. 1.3 -> 1.5, 1.6 -> 2.0) onto the 3 supported tiers. */
fun normalizeTextScale(value: Float): Float = when {
    value < 1.25f -> NORMAL_TEXT_SCALE
    value < 1.55f -> LARGE_TEXT_SCALE
    else -> MAX_TEXT_SCALE
}
