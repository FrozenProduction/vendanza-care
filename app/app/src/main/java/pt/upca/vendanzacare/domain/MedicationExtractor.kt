package pt.upca.vendanzacare.domain

import pt.upca.vendanzacare.models.ExtractedField
import pt.upca.vendanzacare.models.OcrExtraction
import pt.upca.vendanzacare.models.OcrLine
import pt.upca.vendanzacare.models.TextBounds

/** Extracts brand, ingredient, printed strength and dosage form. Uncertain fields stay blank. */
class MedicationExtractor(entries: Map<String, List<String>>, private val threshold: Double = OCR_THRESHOLD) {
    companion object { const val OCR_THRESHOLD = 0.75 }
    private data class Alias(val key: String, val brand: String?, val ingredient: String)
    private data class Match(val alias: Alias, val score: Double, val line: Int)
    private val words = Regex("[a-z0-9]+")
    private val aliases = entries.flatMap { (brand, ingredients) ->
        val ingredient = ingredients.joinToString(" + ")
        listOf(Alias(key(brand), brand, ingredient), Alias(key(ingredient), null, ingredient))
    }.distinct().filter { it.key.isNotBlank() }.groupBy { it.key.length }
    private val dose = Regex("""(?<![\w.,/+-])(\d+(?:[.,]\d+)?)\s*(mcg|[µμ]g|mg|ml|ui|g)\b""")
    private val form = Regex("""\b(comprimidos?|capsulas?|xarope|pomada|creme|solucao oral|suspensao oral)\b""")
    private val instruction = Regex("""\b(tom[ae]\w*|administr\w*|aplicar|posologia|dia|dias|horas?|manha|noite|jejum|diari\w*|almoco|jantar|sos)\b""")
    private val separator = Regex("""[/+%]|\bpor\b|[-–]\s*\d""")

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
        // Reject conflicting ingredients even if one match has low confidence.
        val ingredient = matches.map { it.alias.ingredient }.distinct().singleOrNull() ?: return OcrExtraction()
        // A single recognised ingredient cannot identify an explicitly combined product.
        if (" + " !in ingredient && lines.any { '+' in it.text }) return OcrExtraction()
        val best = matches.maxOf { it.score }
        if (!best.isFinite() || best < threshold) return OcrExtraction()
        val brands = matches.filter { it.alias.brand != null && it.score >= threshold }
        if (brands.map { it.alias.brand }.distinct().size > 1) return OcrExtraction()
        val name = brands.maxByOrNull { it.score }
        val identities = matches.filter { it.score >= threshold }.map { it.line }.toSet()
        val strengthMatches = mutableListOf<ExtractedField>()
        val forms = mutableListOf<ExtractedField>()
        var ambiguousDose = false
        for ((i, line) in lines.withIndex()) {
            val text = MedicationRules.normalize(line.text)
            if (instruction.containsMatchIn(text)) continue
            val strengths = dose.findAll(text).toList()
            val printedForms = form.findAll(text).toList()
            val remainder = form.replace(dose.replace(text, ""), "").trim()
            val isolated = remainder.isEmpty() && i - 1 in identities && neighbors(lines[i - 1].bounds, line.bounds)
            if (i !in identities && !isolated) {
                if (strengths.isNotEmpty()) ambiguousDose = true
                continue
            }
            if (strengths.isNotEmpty() && (strengths.size > 1 || separator.containsMatchIn(text.substring(strengths.first().range.first)))) ambiguousDose = true
            for (m in strengths) {
                val prefix = text.take(m.range.first).trimEnd()
                if (prefix.lastOrNull()?.isDigit() == true || prefix.endsWith("/") ||
                    Regex("""\d\s*(?:[-–—]|a|até|ate|x)$""").containsMatchIn(prefix) ||
                    Regex("""[1-9]\d*[.,]\d{3}""").matches(m.groupValues[1])) ambiguousDose = true
                val unit = when (val u = m.groupValues[2]) { "ui" -> "UI"; "µg", "μg" -> "mcg"; else -> u }
                strengthMatches += ExtractedField(m.groupValues[1].replace('.', ',') + " " + unit, line.confidence)
            }
            for (m in printedForms) {
                val f = when {
                    m.value.startsWith("capsula") -> "cápsulas"
                    m.value.startsWith("comprimido") -> "comprimidos"
                    m.value == "solucao oral" -> "solução oral"
                    m.value == "suspensao oral" -> "suspensão oral"
                    else -> m.value
                }
                forms += ExtractedField(f, line.confidence)
            }
        }
        return OcrExtraction(name?.let { ExtractedField(it.alias.brand.orEmpty(), it.score) } ?: ExtractedField(),
            ExtractedField(ingredient, best), if (ambiguousDose) ExtractedField() else unique(strengthMatches), unique(forms))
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
