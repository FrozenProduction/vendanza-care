package pt.upca.vendanzacare

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.EmergencyCardFormatter
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.services.local.clearEmergencyPdfs
import pt.upca.vendanzacare.services.local.emergencyPdfFile
import pt.upca.vendanzacare.services.local.pdfPageBreaks
import pt.upca.vendanzacare.ui.contacts.ContactsViewModel
import pt.upca.vendanzacare.ui.medication.MedicationViewModel
import pt.upca.vendanzacare.ui.navigation.isEmergencyCardReady
import pt.upca.vendanzacare.ui.util.EnglishStrings
import pt.upca.vendanzacare.ui.util.PortugueseStrings

/** JVM tests for the offline Emergency Medication Card & QR payload formatter. */
class EmergencyCardFormatterTest {

    private val today = "2026-12-25"

    private val medications = ResultWrapper.Success(MedicationViewModel.UiState(uid = "account", day = today))
    private val contacts = ResultWrapper.Success(ContactsViewModel.UiState("account", emptyList()))

    @Test
    fun cardAllowsEmptyListsOnlyAfterBothReadsSucceed() {
        assertTrue(isEmergencyCardReady("account", medications, contacts))
        assertFalse(isEmergencyCardReady("account", ResultWrapper.Loading, contacts))
        assertFalse(isEmergencyCardReady("account", medications, ResultWrapper.Loading))
    }

    @Test
    fun cardRejectsEitherReadError() {
        val medicationError = ResultWrapper.Error(UiError.MEDICATION_READ_FAILED)
        val contactError = ResultWrapper.Error(UiError.CONTACT_READ_FAILED)
        assertFalse(isEmergencyCardReady("account", medicationError, contacts))
        assertFalse(isEmergencyCardReady("account", medications, contactError))
    }

    @Test
    fun cardRejectsStaleMedicationOrContactDataFromAnotherUser() {
        val guestMedications = ResultWrapper.Success(medications.data.copy(uid = GUEST_UID))
        val guestContacts = ResultWrapper.Success(contacts.data.copy(uid = GUEST_UID))
        assertFalse(isEmergencyCardReady("account", guestMedications, contacts))
        assertFalse(isEmergencyCardReady("account", medications, guestContacts))
        assertFalse(isEmergencyCardReady("account", guestMedications, guestContacts))
    }

    @Test
    fun pdfPathUsesAnOpaqueStableFolderPerUserAndKeepsTheSharedFilename() {
        val exports = File("exports")
        val uid = "signed-in-user"
        val pdf = emergencyPdfFile(exports, uid)
        assertEquals(pdf, emergencyPdfFile(exports, uid))
        assertEquals("vendanzacare-medicacao.pdf", pdf.name)
        val folder = checkNotNull(pdf.parentFile)
        assertEquals(exports, folder.parentFile)
        assertTrue(folder.name.matches(Regex("[0-9a-f]{16}")))
        assertFalse(pdf.path.contains(uid))
        val guest = emergencyPdfFile(exports, GUEST_UID)
        assertFalse(guest.path.contains(GUEST_UID))
        assertNotEquals(folder, guest.parentFile)
        assertNotEquals(folder, emergencyPdfFile(exports, "another-user").parentFile)
    }

    @Test(expected = IllegalArgumentException::class)
    fun pdfPathRejectsBlankUserIds() {
        emergencyPdfFile(File("exports"), "  ")
    }

    @Test
    fun pdfCleanupRevokesAndRemovesOnlyTheTargetAndLegacyExports() {
        val exports = createTempDirectory("exports").toFile()
        try {
            fun export(uid: String) = emergencyPdfFile(exports, uid).apply {
                checkNotNull(parentFile).mkdirs()
                writeText("card")
            }
            val account = export("account")
            val guest = export(GUEST_UID)
            val other = export("other")
            val legacy = File(exports, account.name).apply { writeText("legacy") }
            File(account.parentFile, "card-old.tmp").writeText("incomplete")
            val revoked = mutableListOf<File>()

            assertFalse(clearEmergencyPdfs(exports, " ") { revoked += it })
            assertTrue(revoked.isEmpty())
            assertTrue(clearEmergencyPdfs(exports, "account") { revoked += it })
            assertEquals(listOf(account, legacy), revoked)
            assertFalse(checkNotNull(account.parentFile).exists())
            assertFalse(legacy.exists())
            assertTrue(clearEmergencyPdfs(exports, "account") { revoked += it })
            assertEquals(listOf(account, legacy, account), revoked)
            assertEquals("card", guest.readText())
            assertEquals("card", other.readText())
        } finally {
            exports.deleteRecursively()
        }
    }

    @Test
    fun pdfCleanupReportsFailureIfTheLegacyPathCannotBeRemoved() {
        val exports = createTempDirectory("exports").toFile()
        try {
            val account = emergencyPdfFile(exports, "account")
            checkNotNull(account.parentFile).mkdirs()
            account.writeText("card")
            val legacy = File(exports, account.name).apply { mkdir() }
            File(legacy, "unexpected").writeText("keep")

            assertFalse(clearEmergencyPdfs(exports, "account") {})
            assertFalse(account.exists())
            assertTrue(legacy.exists())
        } finally {
            exports.deleteRecursively()
        }
    }

    @Test
    fun paginationKeepsShortEntriesTogetherAndSplitsLongNotesOnlyBetweenLines() {
        assertEquals(emptyList<Int>(), pdfPageBreaks(listOf(0, 15, 30), remaining = 30, capacity = 60))
        assertEquals(listOf(0), pdfPageBreaks(listOf(0, 15, 30), remaining = 29, capacity = 60))
        val longNote = (0..12).map { it * 15 }
        assertEquals(listOf(2, 6, 10), pdfPageBreaks(longNote, remaining = 35, capacity = 60))
        assertEquals(listOf(0, 4, 8), pdfPageBreaks(longNote, remaining = 0, capacity = 60))
        assertEquals(listOf(2), pdfPageBreaks(listOf(0, 10, 28, 62), remaining = 30, capacity = 60))
    }

    @Test
    fun pdfLabelsIncludeTheLocalizedDisclaimerAndGenerationDate() {
        val pt = PortugueseStrings.emergencyCardLabels()
        val en = EnglishStrings.emergencyCardLabels()
        assertEquals(
            "Documento informativo gerado pela aplicação VendanzaCare · Confirme sempre com o seu profissional de saúde.",
            pt.pdfDisclaimer,
        )
        assertEquals(
            "Information sheet generated by the VendanzaCare app · Always check with your healthcare professional.",
            en.pdfDisclaimer,
        )
        val card = EmergencyCardFormatter.buildCardData(emptyList(), emptyList(), " ", "", today)
        assertEquals(listOf("Data: 25/12/2026"), EmergencyCardFormatter.formatPdfDetails(card, pt))
        val withDetails = card.copy(patientName = "A", dateOfBirth = "1950-01-02", primaryContact = Contact("c", "B", "123"))
        assertEquals(
            listOf("Date: 25/12/2026", "Patient: A", "Date of birth: 02/01/1950", "Emergency contact: B · 123"),
            EmergencyCardFormatter.formatPdfDetails(withDetails, en),
        )
        assertFalse(EmergencyCardFormatter.formatQrPayload(withDetails, pt).contains(pt.pdfDisclaimer))
    }

    @Test
    fun pdfMedicationDetailsKeepNotesAndDistinguishFinishedTreatments() {
        val medicine = Medication(
            "a", "Brand", activeIngredient = "Ingredient", strength = "5 mg", form = "tablet",
            dose = "1 tablet", times = listOf(480, 1200), endDate = "2026-12-11", note = "With food",
        )
        val labels = EnglishStrings.emergencyCardLabels()
        assertEquals(
            "Brand · Ingredient · 5 mg · tablet · 1 tablet · 08:00, 20:00 · until 11/12/2026 · With food",
            EmergencyCardFormatter.formatDetailedMedicationLine(medicine, labels, finished = false),
        )
        val card = EmergencyCardFormatter.buildCardData(
            listOf(medicine, medicine.copy(id = "b", endDate = "2026-12-10")), emptyList(), "", "", today,
        )
        assertEquals(
            "Brand · Ingredient · 5 mg · tablet · finished 11/12/2026",
            EmergencyCardFormatter.formatDetailedMedicationLine(card.recentlyFinishedMedications.single(), labels, true),
        )
    }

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
