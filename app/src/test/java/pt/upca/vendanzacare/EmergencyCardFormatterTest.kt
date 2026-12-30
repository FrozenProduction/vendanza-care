package pt.upca.vendanzacare

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.EmergencyCardFormatter
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.ui.util.EnglishStrings
import pt.upca.vendanzacare.ui.util.PortugueseStrings

/** JVM tests for the offline Emergency Medication Card & QR payload formatter. */
class EmergencyCardFormatterTest {

    private val today = "2026-12-25"

    @Test
    fun longIdentityAndContactLeaveSpaceForActiveMedication() {
        val card = EmergencyCardFormatter.buildCardData(
            listOf(Medication("m", "Brufen", times = listOf(540))),
            listOf(Contact("c", "C".repeat(950), "123456789")), "A".repeat(950), "", today,
        )
        val qr = EmergencyCardFormatter.formatQrPayload(card)
        assertTrue(qr.length <= 900)
        assertTrue(qr.contains("Brufen | 09:00"))
        assertTrue(qr.contains("123456789"))
        for (prefix in listOf("Patient: ", "Contact: ")) {
            assertTrue(qr.lines().single { it.startsWith(prefix) }.removePrefix(prefix).length <= 60)
        }
        assertTrue(EmergencyCardFormatter.formatShareText(card).contains("C".repeat(950)))
        val withBirthDate = EmergencyCardFormatter.formatQrPayload(card.copy(dateOfBirth = "1970-01-02"))
        assertTrue(withBirthDate.contains("(02/01/1970)"))
        assertTrue(withBirthDate.lines().single { it.startsWith("Patient: ") }.removePrefix("Patient: ").length <= 60)
    }

    @Test
    fun separatesActiveRecentlyFinishedAndOlderMedications() {
        val meds = listOf(
            Medication(
                id = "a",
                name = "Metformina",
                activeIngredient = "metformina",
                strength = "850 mg",
                times = listOf(480, 1200),
            ),
            Medication(
                id = "b",
                name = "Amoxicilina",
                activeIngredient = "amoxicilina",
                strength = "500 mg",
                times = listOf(480, 960, 0),
                endDate = "2026-12-20", // finished 5 days ago -> included in <= 14d
            ),
            Medication(
                id = "c",
                name = "Doxiciclina",
                activeIngredient = "doxiciclina",
                strength = "100 mg",
                endDate = "2026-12-01", // finished 24 days ago -> excluded from <= 14d
            ),
        )
        val contacts = listOf(
            Contact("c1", "Filha Ana", "912345678"),
            Contact("c2", "Centro de Saúde", "253000000"),
        )

        val card = EmergencyCardFormatter.buildCardData(
            medications = meds,
            contacts = contacts,
            patientName = "Maria Silva",
            dateOfBirth = "1948-03-12",
            today = today,
            language = AppLanguages.PT,
        )

        assertEquals(listOf("Metformina"), card.activeMedications.map { it.name })
        assertEquals(listOf("Amoxicilina"), card.recentlyFinishedMedications.map { it.name })
        assertEquals("Filha Ana", card.primaryContact?.name)

        val qr = EmergencyCardFormatter.formatQrPayload(card, PortugueseStrings.emergencyCardLabels())
        assertTrue(qr.length <= EmergencyCardFormatter.MAX_QR_CHARS)
        assertTrue(qr.contains("Maria Silva (12/03/1948)"))
        assertTrue(qr.contains("Filha Ana 912345678"))
        assertTrue(qr.contains("Metformina"))
        assertTrue(qr.contains("08:00,20:00"))
        assertTrue(qr.contains("Amoxicilina"))
        assertTrue(qr.contains("fim 20/12/2026"))
        assertFalse(qr.contains("Doxiciclina"))

        // Verify the generated payload encodes cleanly into a standard ZXing QR BitMatrix offline.
        val matrix = QRCodeWriter().encode(
            qr,
            BarcodeFormat.QR_CODE,
            256,
            256,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"),
        )
        assertEquals(256, matrix.width)
        assertEquals(256, matrix.height)
    }

    @Test
    fun capsLargeListsAtMaximumQrPayloadLengthWithOverflowTail() {
        val manyMeds = (1..25).map { idx ->
            Medication(
                id = "m$idx",
                name = "Medicamento Exemplo Numero $idx",
                activeIngredient = "substancia ativa numero $idx",
                strength = "${idx * 10} mg",
                times = listOf(480, 780, 1200),
                endDate = "2027-01-31",
            )
        }
        val card = EmergencyCardFormatter.buildCardData(
            medications = manyMeds,
            contacts = listOf(Contact("c1", "Family", "910000000")),
            patientName = "John Doe",
            dateOfBirth = "1950-05-01",
            today = today,
            language = AppLanguages.EN,
        )

        val qr = EmergencyCardFormatter.formatQrPayload(card, EnglishStrings.emergencyCardLabels())
        assertTrue("QR payload exceeded limit: ${qr.length}", qr.length <= EmergencyCardFormatter.MAX_QR_CHARS)
        assertTrue("Expected overflow indicator in: $qr", qr.contains("more..."))
        assertTrue(qr.contains("EMERGENCY CARD"))
        assertTrue(qr.contains("John Doe (01/05/1950)"))

        // Share text stays complete without QR truncation.
        val share = EmergencyCardFormatter.formatShareText(card, EnglishStrings.emergencyCardLabels())
        assertTrue(share.contains("Medicamento Exemplo Numero 25"))
    }
}
