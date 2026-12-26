package pt.upca.vendanzacare.domain

import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.Medication

/** Structured snapshot rendered in the Emergency Card dialog, QR payload and plain-text share summary. */
data class EmergencyCardData(
    val patientName: String,
    val dateOfBirth: String,
    val activeMedications: List<Medication>,
    val recentlyFinishedMedications: List<Medication>,
    val primaryContact: Contact?,
    val language: String = "pt",
    val generatedDay: String,
)

/**
 * Formats an offline Emergency Medication Card for clinical handover (ULSBE ER / appointments).
 * Keeps QR payloads compact (<= 900 chars) so any phone camera can scan them reliably offline.
 */
object EmergencyCardFormatter {

    const val MAX_QR_CHARS = 900
    const val RECENTLY_FINISHED_DAYS = 14

    fun buildCardData(
        medications: List<Medication>,
        contacts: List<Contact>,
        patientName: String,
        dateOfBirth: String,
        today: String,
        language: String = "pt",
    ): EmergencyCardData {
        val active = medications
            .filter { MedicationRules.isActive(it, today) }
            .sortedBy { MedicationRules.normalize(it.name) }
        val recent = medications
            .filter { MedicationRules.isRecentlyFinished(it, today, RECENTLY_FINISHED_DAYS) }
            .sortedWith(compareByDescending<Medication> { it.endDate }.thenBy { MedicationRules.normalize(it.name) })
        return EmergencyCardData(
            patientName = patientName.trim(),
            dateOfBirth = dateOfBirth.trim(),
            activeMedications = active,
            recentlyFinishedMedications = recent,
            primaryContact = contacts.firstOrNull(),
            language = if (language == "en") "en" else "pt",
            generatedDay = today,
        )
    }

    /** Generates a compact plain-text summary capped at [maxChars] characters for offline QR scanning. */
    fun formatQrPayload(data: EmergencyCardData, maxChars: Int = MAX_QR_CHARS): String {
        val en = data.language == "en"
        val headerLines = buildList {
            add(if (en) "VENDANZACARE — EMERGENCY CARD" else "VENDANZACARE — CARTÃO DE URGÊNCIA")
            if (data.generatedDay.isNotBlank()) {
                val formatted = MedicationRules.formatDate(data.generatedDay)
                add(if (en) "Date: $formatted" else "Data: $formatted")
            }
            val identity = formatIdentity(data.patientName, data.dateOfBirth)
            if (identity.isNotBlank()) {
                add(if (en) "Patient: $identity" else "Utente: $identity")
            }
            data.primaryContact?.let { c ->
                val contactText = listOf(c.name.trim(), c.number.trim()).filter(String::isNotBlank).joinToString(" ")
                if (contactText.isNotBlank()) {
                    add(if (en) "Contact: $contactText" else "Contacto: $contactText")
                }
            }
        }

        val activeHeading = if (en) "ACTIVE:" else "ATIVA:"
        val recentHeading = if (en) "FINISHED <=14D:" else "TERMINADA <=14D:"
        val activeItems = data.activeMedications.map { formatMedicationLine(it, en, includeEnd = true) }
        val recentItems = data.recentlyFinishedMedications.map { formatMedicationLine(it, en, includeFinished = true) }

        val full = assembleSections(headerLines, activeHeading, activeItems, recentHeading, recentItems, en)
        if (full.length <= maxChars) return full

        return fitWithinLimit(headerLines, activeHeading, activeItems, recentHeading, recentItems, en, maxChars)
    }

    /** Generates a complete plain-text summary suitable for WhatsApp, SMS or caregiver sharing. */
    fun formatShareText(data: EmergencyCardData): String {
        val en = data.language == "en"
        val sb = StringBuilder()
        sb.appendLine(if (en) "VendanzaCare — Emergency Medication Card" else "VendanzaCare — Cartão de Urgência")
        if (data.generatedDay.isNotBlank()) {
            val formatted = MedicationRules.formatDate(data.generatedDay)
            sb.appendLine(if (en) "Date: $formatted" else "Data: $formatted")
        }
        val identity = formatIdentity(data.patientName, data.dateOfBirth)
        if (identity.isNotBlank()) {
            sb.appendLine(if (en) "Patient: $identity" else "Utente: $identity")
        }
        data.primaryContact?.let { c ->
            val contactText = listOf(c.name.trim(), c.number.trim()).filter(String::isNotBlank).joinToString(" · ")
            if (contactText.isNotBlank()) {
                sb.appendLine(if (en) "Emergency contact: $contactText" else "Contacto de urgência: $contactText")
            }
        }

        sb.appendLine()
        sb.appendLine(if (en) "Active medication:" else "Medicação ativa:")
        if (data.activeMedications.isEmpty()) {
            sb.appendLine(if (en) "• None listed" else "• Nenhuma registada")
        } else {
            for (m in data.activeMedications) {
                sb.append("• ").append(formatDetailedMedicationLine(m, en, finished = false)).appendLine()
            }
        }

        if (data.recentlyFinishedMedications.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine(if (en) "Recently finished (last 14 days):" else "Terminada recentemente (últimos 14 dias):")
            for (m in data.recentlyFinishedMedications) {
                sb.append("• ").append(formatDetailedMedicationLine(m, en, finished = true)).appendLine()
            }
        }

        return sb.toString().trim()
    }

    private fun formatIdentity(name: String, dob: String): String {
        val formattedDob = if (dob.isNotBlank()) MedicationRules.formatDate(dob) else ""
        return when {
            name.isNotBlank() && formattedDob.isNotBlank() -> "$name ($formattedDob)"
            name.isNotBlank() -> name
            formattedDob.isNotBlank() -> formattedDob
            else -> ""
        }
    }

    private fun formatMedicationLine(
        m: Medication,
        en: Boolean,
        includeEnd: Boolean = false,
        includeFinished: Boolean = false,
    ): String {
        val parts = mutableListOf<String>()
        parts += m.name.trim()
        if (m.activeIngredient.isNotBlank() &&
            !MedicationRules.normalize(m.name).contains(MedicationRules.normalize(m.activeIngredient))
        ) {
            parts += m.activeIngredient.trim()
        }
        if (m.strength.isNotBlank()) parts += m.strength.trim()
        if (includeEnd && m.times.isNotEmpty()) {
            parts += m.times.joinToString(",") { MedicationRules.formatTime(it) }
        }
        if (includeEnd && m.endDate.isNotBlank()) {
            val d = MedicationRules.formatDate(m.endDate)
            parts += if (en) "until $d" else "até $d"
        }
        if (includeFinished && m.endDate.isNotBlank()) {
            val d = MedicationRules.formatDate(m.endDate)
            parts += if (en) "ended $d" else "fim $d"
        }
        return "- " + parts.filter(String::isNotBlank).joinToString(" | ")
    }

    private fun formatDetailedMedicationLine(m: Medication, en: Boolean, finished: Boolean): String {
        val parts = mutableListOf<String>()
        parts += m.name.trim()
        if (m.activeIngredient.isNotBlank()) parts += m.activeIngredient.trim()
        if (m.strength.isNotBlank()) parts += m.strength.trim()
        if (m.form.isNotBlank()) parts += m.form.trim()
        if (!finished && m.dose.isNotBlank()) parts += m.dose.trim()
        if (!finished && m.times.isNotEmpty()) {
            parts += m.times.joinToString(", ") { MedicationRules.formatTime(it) }
        }
        if (m.endDate.isNotBlank()) {
            val d = MedicationRules.formatDate(m.endDate)
            parts += when {
                finished && en -> "finished $d"
                finished -> "terminou em $d"
                en -> "until $d"
                else -> "até $d"
            }
        }
        if (!finished && m.note.isNotBlank()) parts += m.note.trim()
        return parts.filter(String::isNotBlank).joinToString(" · ")
    }

    private fun assembleSections(
        header: List<String>,
        activeHeading: String,
        activeItems: List<String>,
        recentHeading: String,
        recentItems: List<String>,
        en: Boolean,
    ): String = buildList {
        addAll(header)
        add(activeHeading)
        if (activeItems.isEmpty()) add(if (en) "- None" else "- Nenhuma") else addAll(activeItems)
        if (recentItems.isNotEmpty()) {
            add(recentHeading)
            addAll(recentItems)
        }
    }.joinToString("\n")

    private fun fitWithinLimit(
        header: List<String>,
        activeHeading: String,
        activeItems: List<String>,
        recentHeading: String,
        recentItems: List<String>,
        en: Boolean,
        maxChars: Int,
    ): String {
        val lines = mutableListOf<String>()
        lines.addAll(header)
        lines.add(activeHeading)
        if (activeItems.isEmpty()) {
            lines.add(if (en) "- None" else "- Nenhuma")
        }

        fun currentLength(extra: String = ""): Int {
            val base = lines.joinToString("\n").length
            return if (extra.isEmpty()) base else base + 1 + extra.length
        }

        val omittedActive = appendFittingItems(lines, activeItems, maxChars, en, ::currentLength)
        if (omittedActive == 0 && recentItems.isNotEmpty()) {
            val probe = if (en) "- +${recentItems.size} more..." else "- +${recentItems.size} mais..."
            if (currentLength("$recentHeading\n$probe") <= maxChars) {
                lines.add(recentHeading)
                appendFittingItems(lines, recentItems, maxChars, en, ::currentLength)
            }
        }
        return lines.joinToString("\n").take(maxChars)
    }

    private fun appendFittingItems(
        target: MutableList<String>,
        items: List<String>,
        maxChars: Int,
        en: Boolean,
        currentLength: (String) -> Int,
    ): Int {
        var added = 0
        for ((index, item) in items.withIndex()) {
            val remainingAfter = items.size - index - 1
            val tailReserve = if (remainingAfter > 0) {
                val tail = if (en) "- +$remainingAfter more..." else "- +$remainingAfter mais..."
                tail.length + 1
            } else {
                0
            }
            if (currentLength(item) + tailReserve <= maxChars) {
                target.add(item)
                added++
            } else {
                val omitted = items.size - added
                val tail = if (en) "- +$omitted more..." else "- +$omitted mais..."
                if (currentLength(tail) <= maxChars) target.add(tail)
                return omitted
            }
        }
        return 0
    }
}
