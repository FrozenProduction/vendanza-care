package pt.upca.vendanzacare.domain

import pt.upca.vendanzacare.models.ExtractedField
import pt.upca.vendanzacare.models.OcrExtraction
import pt.upca.vendanzacare.models.OcrLine
import pt.upca.vendanzacare.models.TextBounds

/** Extracts brand, ingredient, printed strength, dosage form, and optional printed schedule/dose/duration. Uncertain fields stay blank. */
class MedicationExtractor(entries: Map<String, List<String>>, private val threshold: Double = OCR_THRESHOLD) {
    companion object {
        const val OCR_THRESHOLD = 0.75
        private const val MORNING = 8 * 60
        private const val LUNCH = 13 * 60
        private const val DINNER = 20 * 60
        private const val BEDTIME = 22 * 60
        private const val MAX_SUGGESTED_TIMES = 6
        private const val INTERVAL_TOLERANCE_MINUTES = 2 * 60
        private const val MAX_DURATION_DAYS = 365
    }

    private data class Alias(val key: String, val brand: String?, val ingredient: String)
    private data class Match(val alias: Alias, val score: Double, val line: Int)
    private data class ScheduleResult(
        val dose: ExtractedField,
        val suggestedTimes: List<Int>,
        val note: ExtractedField,
        val durationDays: Int?,
    )

    private val words = Regex("[a-z0-9]+")
    private val aliases = entries.flatMap { (brand, ingredients) ->
        val ingredient = ingredients.joinToString(" + ")
        listOf(Alias(key(brand), brand, ingredient), Alias(key(ingredient), null, ingredient))
    }.distinct().filter { it.key.isNotBlank() }.groupBy { it.key.length }

    private val dose = Regex("""(?<![\w.,/+-])(\d+(?:[.,]\d+)?)\s*(microgramas?|mcg|[µμ]g|mg|ml|ui|g)\b""")
    private val form = Regex(
        """\b(comprimidos?|capsulas?|saquetas?|xarope|pomada|creme|gel|colirio|gotas?|inalador|supositorios?|solucao oral|suspensao oral)\b""",
    )
    private val formModifiers = Regex(
        """\b(?:revestid\w*|por\s+pelicula|gastrorresistent\w*|moles?|duras?|efervescent\w*|mastigav\w*|orodispersiv\w*|de\s+libertacao\s+(?:prolongada|modificada)|libertacao\s+(?:prolongada|modificada)|em\s+po|para\s+(?:solucao|suspensao)\s+oral|generico|mg)\b""",
    )
    private val instruction = Regex("""\b(tom[ae]\w*|administr\w*|aplicar|posologia|dia|dias|semanas?|horas?|manha|noite|jejum|diari\w*|almoco|jantar|deitar|sos|durante|tratamento)\b""")
    private val prn = Regex("""\b(?:s\.?\s*o\.?\s*s\b\.?|se\s+necessario\b|em\s+caso\s+de\b|quando\s+tiver\b)""")
    private val negation = Regex("""\b(?:nao|nunca|evitar|sem)\b""")
    private val separator = Regex("""[/+%]|\bpor\s+(?!pelicula\b)\w+|[-\u2013]\s*\d""")

    private val interval12h = Regex("""\b(?:12\s*/\s*12\s*h|12\s+em\s+12\s*(?:h|horas?))\b""")
    private val twiceDaily = Regex("""\b(?:2\s*x\s*/?\s*dia|(?:2|duas)\s+vezes\s+(?:ao|por)\s+dia)\b""")
    private val interval8h = Regex("""\b(?:8\s*/\s*8\s*h|8\s+em\s+8\s*(?:h|horas?))\b""")
    private val threeTimesDaily = Regex("""\b(?:3\s*x\s*/?\s*dia|(?:3|tres)\s+vezes\s+(?:ao|por)\s+dia)\b""")
    private val interval6h = Regex("""\b(?:6\s*/\s*6\s*h|6\s+em\s+6\s*(?:h|horas?))\b""")
    private val intervals = listOf(
        interval12h to listOf(MORNING, DINNER),
        twiceDaily to listOf(MORNING, DINNER),
        interval8h to listOf(0, MORNING, 16 * 60),
        threeTimesDaily to listOf(MORNING, LUNCH, DINNER),
        interval6h to listOf(0, 6 * 60, 12 * 60, 18 * 60),
    )
    private val clockTime = Regex("""(?<![/\d])([01]?\d|2[0-3])\s*(?::\s*([0-5]\d)|h(?:\s*([0-5]\d))?)\b""")
    private val morningWord = Regex("""\b(?:pequeno[- ]almoco|manha|jejum)\b""")
    private val lunchWord = Regex("""(?<!pequeno[- ])\balmoco\b""")
    private val dinnerWord = Regex("""\bjantar\b""")
    private val bedtimeWord = Regex("""\b(?:deitar|noite)\b""")
    private val doseAmount = Regex(
        """\b(?<![\d/.,])(1/2|meio|meia|um|uma|dois|duas|\d+(?:[.,]\d+)?)\s*(comprimidos?|comp\.?|capsulas?|caps\.?|gotas?|saquetas?|ml|colher(?:es)?(?:\s+de\s+(?:cha|sopa))?)\b""",
    )
    private val incompleteQuantity = Regex("""(?:/|\d\s*(?:[-\u2013\u2014]|a|ate)?)\s*$""")
    private val durationPattern = Regex(
        """\b(?:durante|por|tratamento(?:\s+de)?|toma\s+de)\s+(\d{1,3})\s*(dias?|semanas?|mes(?:es)?)\b""",
    )
    private val durationRangeGuard = Regex("""\b\d+\s*(?:[-\u2013\u2014]|a|ate)\s*\d+\s*(?:dias?|semanas?|mes(?:es)?)\b""")
    private val notePatterns = listOf(
        Regex("""\bem\s+jejum\b""") to "em jejum",
        Regex("""\bcom\s+alimentos\b""") to "com alimentos",
        Regex("""\bcom\s+comida\b""") to "com comida",
        Regex("""\bcom\s+as\s+refeicoes\b""") to "com as refeições",
        Regex("""\b(?:apos|depois)\s+as\s+refeicoes\b""") to "após as refeições",
        Regex("""\bantes\s+das\s+refeicoes\b""") to "antes das refeições",
        Regex("""\bcom\s+agua\b""") to "com água",
    )

    init { require(threshold in 0.0..1.0) }

    fun extract(lines: List<OcrLine>): OcrExtraction {
        val matches = mutableListOf<Match>()
        for ((i, line) in lines.withIndex()) {
            val tokens = words.findAll(MedicationRules.normalize(line.text)).map { it.value }.toList()
            for (start in tokens.indices) {
                for (n in 1..minOf(5, tokens.size - start)) {
                    val token = tokens.subList(start, start + n).joinToString("")
                    if (token.length < 4) continue
                    // Require exact matches for short names and multi-token aliases.
                    val errors = if (n == 1 && token.length >= 5) minOf(2, token.length / 5) else 0
                    for (size in token.length - errors..token.length + errors) {
                        for (alias in aliases[size].orEmpty()) {
                            val d = if (token == alias.key) 0 else {
                                if (errors == 0) continue
                                distance(token, alias.key)
                            }
                            if (d > errors) continue
                            val score = minOf(line.confidence.coerceIn(0.0, 1.0), 1.0 - d.toDouble() / maxOf(size, token.length))
                            matches += Match(alias, score, i)
                        }
                    }
                }
            }
        }
        // Reject conflicting ingredients, allowing a combination product to subsume its own component matches.
        val ingredient = resolveSingleIngredient(matches) ?: return OcrExtraction()
        // A single recognised ingredient cannot identify an explicitly combined product.
        if (" + " !in ingredient && lines.any { '+' in it.text }) return OcrExtraction()
        val relevantMatches = matches.filter { it.alias.ingredient == ingredient }
        val best = relevantMatches.maxOfOrNull { it.score } ?: return OcrExtraction()
        if (!best.isFinite() || best < threshold) return OcrExtraction()

        val brands = relevantMatches
            .filter { it.alias.brand != null && it.score >= threshold }
            .map { it.copy(alias = it.alias.copy(brand = MedicationRules.sanitizeGenericBrand(it.alias.brand.orEmpty()).ifBlank { null })) }
            .filter { it.alias.brand != null }
        if (brands.map { it.alias.brand }.distinct().size > 1) return OcrExtraction()
        val name = brands.maxByOrNull { it.score }

        val identities = relevantMatches.filter { it.score >= threshold }.map { it.line }.toSet()
        val linkedLines = identities.toMutableSet()
        val strengthMatches = mutableListOf<ExtractedField>()
        val forms = mutableListOf<ExtractedField>()
        val comboParts = if (" + " in ingredient) ingredient.split(" + ").size else 1
        var ambiguousDose = false

        for ((i, line) in lines.withIndex()) {
            val text = MedicationRules.normalize(line.text)
            if (instruction.containsMatchIn(text)) continue
            val strengths = dose.findAll(text).toList()
            val printedForms = form.findAll(text).toList()
            val remainder = formModifiers
                .replace(form.replace(dose.replace(text, ""), ""), "")
                .replace(Regex("""[+,.;:/()\-\u2013\u2014\s]+"""), "")
                .trim()
            val isolated = (strengths.isNotEmpty() || printedForms.isNotEmpty()) &&
                remainder.isEmpty() &&
                i - 1 in linkedLines &&
                neighbors(lines[i - 1].bounds, line.bounds)
            if (i !in identities && !isolated) {
                if (strengths.isNotEmpty()) ambiguousDose = true
                continue
            }
            if (isolated) linkedLines += i

            val isValidComboStrength = comboParts > 1 &&
                strengths.size == comboParts &&
                isPlusJoinedStrengths(text, strengths)

            if (isValidComboStrength) {
                val formatted = strengths.mapNotNull { m ->
                    if (isAmbiguousStrengthMatch(text, m)) return@mapNotNull null
                    formatStrength(m)
                }
                if (formatted.size == comboParts) {
                    strengthMatches += ExtractedField(formatted.joinToString(" + "), line.confidence)
                } else {
                    ambiguousDose = true
                }
            } else {
                if (strengths.isNotEmpty() && (strengths.size > 1 || separator.containsMatchIn(text.substring(strengths.first().range.first)))) {
                    ambiguousDose = true
                }
                for (m in strengths) {
                    if (isAmbiguousStrengthMatch(text, m)) ambiguousDose = true
                    strengthMatches += ExtractedField(formatStrength(m), line.confidence)
                }
            }
            for (m in printedForms) {
                forms += ExtractedField(normalizeForm(m.value), line.confidence)
            }
        }
        val schedule = extractPrintedSchedule(lines)
        return OcrExtraction(
            brand = name?.let { ExtractedField(MedicationRules.sanitizeGenericBrand(it.alias.brand.orEmpty()), it.score) }
                ?.takeIf { it.text.isNotBlank() } ?: ExtractedField(),
            ingredient = ExtractedField(ingredient, best),
            strength = if (ambiguousDose) ExtractedField() else unique(strengthMatches),
            form = unique(forms),
            dose = schedule.dose,
            suggestedTimes = schedule.suggestedTimes,
            note = schedule.note,
            durationDays = schedule.durationDays,
        )
    }

    private fun resolveSingleIngredient(matches: List<Match>): String? {
        val distinct = matches.map { it.alias.ingredient }.distinct()
        if (distinct.isEmpty()) return null
        if (distinct.size == 1) return distinct.single()
        val combos = distinct.filter { " + " in it }
        if (combos.size == 1) {
            val combo = combos.single()
            val parts = combo.split(" + ").map(String::trim).toSet()
            val others = distinct.filter { it != combo }
            if (others.all { it in parts }) return combo
        }
        return null
    }

    private fun isPlusJoinedStrengths(text: String, strengths: List<MatchResult>): Boolean {
        for (idx in 0 until strengths.size - 1) {
            val between = text.substring(strengths[idx].range.last + 1, strengths[idx + 1].range.first).trim()
            if (between != "+") return false
        }
        val tail = text.substring(strengths.last().range.last + 1)
        return !Regex("""[/+%]|\bpor\b|[-\u2013]\s*\d""").containsMatchIn(tail)
    }

    private fun isAmbiguousStrengthMatch(text: String, m: MatchResult): Boolean {
        val prefix = text.take(m.range.first).trimEnd()
        return prefix.lastOrNull()?.isDigit() == true ||
            prefix.endsWith("/") ||
            Regex("""\d\s*(?:[-\u2013\u2014]|a|até|ate|x)$""").containsMatchIn(prefix) ||
            Regex("""[1-9]\d*[.,]\d{3}""").matches(m.groupValues[1])
    }

    private fun formatStrength(m: MatchResult): String {
        val unit = when (val u = m.groupValues[2]) {
            "ui" -> "UI"
            "µg", "μg", "micrograma", "microgramas" -> "mcg"
            else -> u
        }
        return m.groupValues[1].replace('.', ',') + " " + unit
    }

    private fun normalizeForm(raw: String): String = when {
        raw.startsWith("capsula") -> "cápsulas"
        raw.startsWith("comprimido") -> "comprimidos"
        raw.startsWith("saqueta") -> "saquetas"
        raw.startsWith("gota") -> "gotas"
        raw.startsWith("supositorio") -> "supositórios"
        raw == "colirio" -> "colírio"
        raw == "solucao oral" -> "solução oral"
        raw == "suspensao oral" -> "suspensão oral"
        else -> raw
    }

    /** Extracts dose, schedule times, duration and short notes ONLY when explicitly printed on high-confidence instruction lines. */
    private fun extractPrintedSchedule(lines: List<OcrLine>): ScheduleResult {
        val doses = mutableListOf<ExtractedField>()
        val times = linkedSetOf<Int>()
        val notes = linkedSetOf<String>()
        val durations = mutableListOf<Int>()
        var noteConfidence = 0.0

        for (line in lines) {
            if (line.confidence !in threshold..1.0) continue
            val text = MedicationRules.normalize(line.text)
            val negated = negation.containsMatchIn(text)
            if (negated) continue
            // An as-needed qualifier can appear on a separate line before or after the dose.
            if (prn.containsMatchIn(text)) return ScheduleResult(ExtractedField(), emptyList(), ExtractedField(), null)

            val isInstruction = instruction.containsMatchIn(text)
            val printedIntervals = intervals.filter { (pattern, _) -> pattern.containsMatchIn(text) }
            val hasInterval = printedIntervals.isNotEmpty()
            val hasDuration = durationPattern.containsMatchIn(text)
            if (!isInstruction && !hasInterval && !hasDuration) continue

            if (isInstruction || hasInterval) {
                for (m in doseAmount.findAll(text)) {
                    if (incompleteQuantity.containsMatchIn(text.take(m.range.first))) continue
                    val qty = when (m.groupValues[1]) {
                        "um", "uma" -> "1"
                        "dois", "duas" -> "2"
                        "meio", "meia" -> "1/2"
                        else -> m.groupValues[1].replace('.', ',')
                    }
                    val rawUnit = m.groupValues[2].trimEnd('.')
                    val unit = when (rawUnit) {
                        "comp" -> if (qty == "1") "comprimido" else "comprimidos"
                        "caps" -> if (qty == "1") "cápsula" else "cápsulas"
                        else -> rawUnit.replace("capsula", "cápsula").replace("cha", "chá")
                    }
                    doses += ExtractedField("$qty $unit", line.confidence)
                }
            }

            if (hasDuration && !durationRangeGuard.containsMatchIn(text)) {
                for (m in durationPattern.findAll(text)) {
                    val count = m.groupValues[1].toIntOrNull() ?: continue
                    val unit = m.groupValues[2]
                    val days = when {
                        unit.startsWith("semana") -> count * 7
                        unit.startsWith("mes") -> count * 30
                        else -> count
                    }
                    if (days in 1..MAX_DURATION_DAYS) durations += days
                }
            }

            if (!isInstruction && !hasInterval) continue
            val remainder = printedIntervals.fold(text) { lineText, (pattern, _) -> pattern.replace(lineText, " ") }

            val explicitClocks = mutableSetOf<Int>()
            for (m in clockTime.findAll(remainder)) {
                val hour = m.groupValues[1].toIntOrNull() ?: continue
                val minute = m.groupValues[2].ifEmpty { m.groupValues[3] }.toIntOrNull() ?: 0
                if (hour in 0..23 && minute in 0..59) explicitClocks += hour * 60 + minute
            }
            if (explicitClocks.isNotEmpty()) {
                val clocks = explicitClocks.sorted()
                val consistent = printedIntervals.all { (pattern, defaults) ->
                    defaults.size == clocks.size &&
                        (pattern == twiceDaily || pattern == threeTimesDaily || matchesInterval(clocks))
                }
                if (consistent) times += clocks
            } else if (hasInterval) {
                printedIntervals.map { it.second }.distinct().singleOrNull()?.let { times += it }
            } else {
                if (morningWord.containsMatchIn(remainder)) times += MORNING
                if (lunchWord.containsMatchIn(remainder)) times += LUNCH
                if (dinnerWord.containsMatchIn(remainder)) times += DINNER
                if (bedtimeWord.containsMatchIn(remainder)) times += BEDTIME
            }

            for ((pattern, label) in notePatterns) {
                if (pattern.containsMatchIn(text)) {
                    notes += label
                    noteConfidence = maxOf(noteConfidence, line.confidence)
                }
            }
        }

        val noteField = if (notes.isEmpty()) ExtractedField() else ExtractedField(notes.joinToString(", "), noteConfidence)
        val durationDays = durations.distinct().singleOrNull()
        return ScheduleResult(unique(doses), times.sorted().take(MAX_SUGGESTED_TIMES), noteField, durationDays)
    }

    /** Check every gap, including the one between the last dose and tomorrow's first dose. */
    private fun matchesInterval(clocks: List<Int>): Boolean {
        val expected = MedicationRules.MINUTES_PER_DAY / clocks.size
        val nextDay = clocks.first() + MedicationRules.MINUTES_PER_DAY
        return (clocks + nextDay).zipWithNext().all { (start, end) ->
            kotlin.math.abs(end - start - expected) <= INTERVAL_TOLERANCE_MINUTES
        }
    }

    /** When both lines have bounds, require horizontal overlap and at most one line of vertical separation. */
    private fun neighbors(above: TextBounds?, below: TextBounds?): Boolean {
        if (above == null || below == null) return true
        val height = maxOf(above.bottom - above.top, below.bottom - below.top)
        val overlap = minOf(above.right, below.right) - maxOf(above.left, below.left)
        return overlap > 0 && below.top >= above.top && below.top - above.bottom <= height
    }

    private fun unique(fields: List<ExtractedField>): ExtractedField {
        if (fields.map { it.text }.distinct().size != 1) return ExtractedField()
        return fields.maxByOrNull { it.confidence }?.takeIf { it.confidence in threshold..1.0 } ?: ExtractedField()
    }

    private fun key(s: String) = words.findAll(MedicationRules.normalize(s)).joinToString("") { it.value }

    private fun distance(a: String, b: String): Int {
        var before = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in a.indices) {
            current[0] = i + 1
            for (j in b.indices) current[j + 1] = minOf(current[j] + 1, before[j + 1] + 1,
                before[j] + if (a[i] == b[j]) 0 else 1)
            val swap = before
            before = current
            current = swap
        }
        return before.last()
    }
}
