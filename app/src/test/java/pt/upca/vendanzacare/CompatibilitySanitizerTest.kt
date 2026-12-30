package pt.upca.vendanzacare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.upca.vendanzacare.domain.CompatibilitySanitizer
import pt.upca.vendanzacare.models.CompatibilitySeverity

class CompatibilitySanitizerTest {
    private fun parse(fields: String) = CompatibilitySanitizer.parseResponseJson(
        """{"notes":[{"title":"Timing","detail":"Check timing"$fields}]}""",
    )

    @Test fun rejectsUnknownSeverity() {
        for (value in listOf("\"urgent\"", "null", "1", "true", "[]")) {
            assertNull(value, parse(""","severity":$value"""))
        }
    }

    @Test fun rejectsMissingSeverity() {
        assertNull(parse(""))
    }

    @Test fun rejectsMalformedMedicationLists() {
        for (value in listOf("null", "{}", "\"A\"", """["A",1]""", "[false]", "[null]", "[{}]", "[[]]")) {
            assertNull(value, parse(""","severity":"info","medications":$value"""))
        }
    }

    @Test fun acceptsMixedCaseSeverityAndOptionalMedicationNames() {
        val info = requireNotNull(parse(""","severity":"InFo"""")).single()
        assertEquals(CompatibilitySeverity.INFO, info.severity)
        assertEquals(emptyList<String>(), info.medications)
        val warning = requireNotNull(parse(""","severity":"ATTENTION","medications":[" A ","A"]""")).single()
        assertEquals(CompatibilitySeverity.ATTENTION, warning.severity)
        assertEquals(listOf("A"), warning.medications)
    }
}
