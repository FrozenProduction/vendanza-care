package pt.upca.vendanzacare.domain

import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.Medication

/** Display labels supplied by the UI layer when formatting the emergency card. */
data class EmergencyCardLabels(
    val qrHeader: String = "VENDANZACARE - EMERGENCY CARD",
    val shareHeader: String = "VendanzaCare - Emergency Medication Card",
    val datePrefix: String = "Date",
    val patientPrefix: String = "Patient",
    val contactPrefix: String = "Contact",
    val emergencyContactPrefix: String = "Emergency contact",
    val activeQrHeading: String = "ACTIVE:",
    val recentQrHeading: String = "FINISHED <=14D:",
    val activeShareHeading: String = "Active medication:",
    val recentShareHeading: String = "Recently finished (last 14 days):",
    val noneQr: String = "- None",
    val noneShare: String = "• None listed",
    val untilWord: String = "until",
    val endedQrWord: String = "ended",
    val endedShareWord: String = "finished",
    val moreSuffix: String = "more...",
)

/** Snapshot rendered in the Emergency Card dialog, QR payload and plain-text share summary. */
data class EmergencyCardData(
    val patientName: String,
    val dateOfBirth: String,
    val activeMedications: List<Medication>,
    val recentlyFinishedMedications: List<Medication>,
    val primaryContact: Contact?,
    val language: String = AppLanguages.PT,
    val generatedDay: String,
)

/** Formats an offline Emergency Medication Card and compact QR payload (<= 900 chars). */
object EmergencyCardFormatter {

    const val MAX_QR_CHARS = 900
    private const val MAX_HEADER_VALUE = 60
    const val RECENTLY_FINISHED_DAYS = 14

    fun buildCardData(
        medications: List<Medication>,
        contacts: List<Contact>,
        patientName: String,
        dateOfBirth: String,
        today: String,
        language: String = AppLanguages.PT,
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
            language = AppLanguages.normalize(language),
            generatedDay = today,
        )
    }

    /** Generates a compact plain-text summary capped at [maxChars] characters for offline QR scanning. */
    fun formatQrPayload(
        data: EmergencyCardData,
        labels: EmergencyCardLabels = EmergencyCardLabels(),
        maxChars: Int = MAX_QR_CHARS,
    ): String {
        val headerLines = buildList {
            add(labels.qrHeader)
            if (data.generatedDay.isNotBlank()) {
                add("${labels.datePrefix}: ${MedicationRules.formatDate(data.generatedDay)}")
            }
            val identity = formatIdentity(data.patientName, data.dateOfBirth, MAX_HEADER_VALUE)
            if (identity.isNotBlank()) {
                add("${labels.patientPrefix}: $identity")
            }
            data.primaryContact?.let { c ->
                val contactText = headerValue(c.name.trim(), c.number.trim(), MAX_HEADER_VALUE)
                if (contactText.isNotBlank()) {
                    add("${labels.contactPrefix}: $contactText")
                }
            }
        }

        val activeItems = data.activeMedications.map { formatMedicationLine(it, labels, includeEnd = true) }
        val recentItems = data.recentlyFinishedMedications.map { formatMedicationLine(it, labels, includeFinished = true) }

        val full = assembleSections(headerLines, activeItems, recentItems, labels)
        if (full.length <= maxChars) return full

        return fitWithinLimit(headerLines, activeItems, recentItems, labels, maxChars)
    }

    /** Generates a complete plain-text summary suitable for caregiver or clinician sharing. */
    fun formatShareText(
        data: EmergencyCardData,
        labels: EmergencyCardLabels = EmergencyCardLabels(),
    ): String {
        val sb = StringBuilder()
        sb.appendLine(labels.shareHeader)
        if (data.generatedDay.isNotBlank()) {
            sb.appendLine("${labels.datePrefix}: ${MedicationRules.formatDate(data.generatedDay)}")
        }
        val identity = formatIdentity(data.patientName, data.dateOfBirth)
        if (identity.isNotBlank()) {
            sb.appendLine("${labels.patientPrefix}: $identity")
        }
        data.primaryContact?.let { c ->
            val contactText = listOf(c.name.trim(), c.number.trim()).filter(String::isNotBlank).joinToString(" · ")
            if (contactText.isNotBlank()) {
                sb.appendLine("${labels.emergencyContactPrefix}: $contactText")
            }
        }

        sb.appendLine()
        sb.appendLine(labels.activeShareHeading)
        if (data.activeMedications.isEmpty()) {
            sb.appendLine(labels.noneShare)
        } else {
            for (m in data.activeMedications) {
                sb.append("• ").append(formatDetailedMedicationLine(m, labels, finished = false)).appendLine()
            }
        }

        if (data.recentlyFinishedMedications.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine(labels.recentShareHeading)
            for (m in data.recentlyFinishedMedications) {
                sb.append("• ").append(formatDetailedMedicationLine(m, labels, finished = true)).appendLine()
            }
        }

        return sb.toString().trim()
    }

    private fun headerValue(name: String, detail: String, limit: Int): String {
        if (detail.isBlank()) return name.take(limit)
        val shortName = name.take((limit - detail.length - 1).coerceAtLeast(0)).trimEnd()
        return if (shortName.isBlank()) detail.take(limit) else "$shortName $detail"
    }

    private fun formatIdentity(name: String, dob: String, limit: Int = Int.MAX_VALUE): String {
        val formattedDob = if (dob.isNotBlank()) MedicationRules.formatDate(dob) else ""
        val detail = if (name.isNotBlank() && formattedDob.isNotBlank()) "($formattedDob)" else formattedDob
        return headerValue(name, detail, limit)
    }

    private fun formatMedicationLine(
        m: Medication,
        labels: EmergencyCardLabels,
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
            parts += "${labels.untilWord} ${MedicationRules.formatDate(m.endDate)}"
        }
        if (includeFinished && m.endDate.isNotBlank()) {
            parts += "${labels.endedQrWord} ${MedicationRules.formatDate(m.endDate)}"
        }
        return "- " + parts.filter(String::isNotBlank).joinToString(" | ")
    }

    private fun formatDetailedMedicationLine(
        m: Medication,
        labels: EmergencyCardLabels,
        finished: Boolean,
    ): String {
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
            val formatted = MedicationRules.formatDate(m.endDate)
            parts += if (finished) "${labels.endedShareWord} $formatted" else "${labels.untilWord} $formatted"
        }
        if (!finished && m.note.isNotBlank()) parts += m.note.trim()
        return parts.filter(String::isNotBlank).joinToString(" · ")
    }

    private fun assembleSections(
        header: List<String>,
        activeItems: List<String>,
        recentItems: List<String>,
        labels: EmergencyCardLabels,
    ): String = buildList {
        addAll(header)
        add(labels.activeQrHeading)
        if (activeItems.isEmpty()) add(labels.noneQr) else addAll(activeItems)
        if (recentItems.isNotEmpty()) {
            add(labels.recentQrHeading)
            addAll(recentItems)
        }
    }.joinToString("\n")

    private fun fitWithinLimit(
        header: List<String>,
        activeItems: List<String>,
        recentItems: List<String>,
        labels: EmergencyCardLabels,
        maxChars: Int,
    ): String {
        val lines = mutableListOf<String>()
        lines.addAll(header)
        lines.add(labels.activeQrHeading)
        if (activeItems.isEmpty()) {
            lines.add(labels.noneQr)
        }

        fun currentLength(extra: String = ""): Int {
            val base = lines.joinToString("\n").length
            return if (extra.isEmpty()) base else base + 1 + extra.length
        }

        val omittedActive = appendFittingItems(lines, activeItems, maxChars, labels.moreSuffix, ::currentLength)
        if (omittedActive == 0 && recentItems.isNotEmpty()) {
            val probe = "- +${recentItems.size} ${labels.moreSuffix}"
            if (currentLength("${labels.recentQrHeading}\n$probe") <= maxChars) {
                lines.add(labels.recentQrHeading)
                appendFittingItems(lines, recentItems, maxChars, labels.moreSuffix, ::currentLength)
            }
        }
        return lines.joinToString("\n").take(maxChars)
    }

    private fun appendFittingItems(
        target: MutableList<String>,
        items: List<String>,
        maxChars: Int,
        moreSuffix: String,
        currentLength: (String) -> Int,
    ): Int {
        var added = 0
        for ((index, item) in items.withIndex()) {
            val remainingAfter = items.size - index - 1
            val tailReserve = if (remainingAfter > 0) {
                "- +$remainingAfter $moreSuffix".length + 1
            } else {
                0
            }
            if (currentLength(item) + tailReserve <= maxChars) {
                target.add(item)
                added++
            } else {
                val omitted = items.size - added
                val tail = "- +$omitted $moreSuffix"
                if (currentLength(tail) <= maxChars) target.add(tail)
                return omitted
            }
        }
        return 0
    }
}
