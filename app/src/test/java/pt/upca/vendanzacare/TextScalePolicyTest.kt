package pt.upca.vendanzacare

import org.junit.Assert.assertEquals
import org.junit.Test
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.domain.MAX_TEXT_SCALE
import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.domain.normalizeTextScale

class TextScalePolicyTest {

    @Test
    fun normalizesCurrentLegacyAndOutOfRangeScales() {
        assertEquals(NORMAL_TEXT_SCALE, normalizeTextScale(0.5f), 0.0001f)
        assertEquals(NORMAL_TEXT_SCALE, normalizeTextScale(1.0f), 0.0001f)
        assertEquals(NORMAL_TEXT_SCALE, normalizeTextScale(1.24f), 0.0001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.25f), 0.0001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.3f), 0.0001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.5f), 0.0001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.54f), 0.0001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(1.55f), 0.0001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(1.6f), 0.0001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(2.0f), 0.0001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(3.0f), 0.0001f)
    }
}
