package pt.upca.vendanzacare.domain

import pt.upca.vendanzacare.models.Question

object QuestionMatcher {
    const val THRESHOLD = 0.85

    /** Jaccard similarity over complete normalised tokens. Only reviewed entries are searchable. */
    fun search(text: String, questions: List<Question>): String? {
        fun tokens(s: String) = Regex("[a-z0-9]+").findAll(MedicationRules.normalize(s)).map { it.value }.toSet()
        val query = tokens(text)
        if (query.size < 2) return null
        fun qualifiers(tokens: Set<String>) = tokens.filter {
            it in setOf("nao", "nunca", "sem", "com", "not", "never", "without", "with") || it.any(Char::isDigit)
        }.toSet()
        val candidates = questions.filter { it.approvedByULSBE && !it.answer.isNullOrBlank() }.map { p ->
            val title = tokens(p.text)
            val score = if (qualifiers(title) != qualifiers(query)) 0.0 else
                query.intersect(title).size.toDouble() / query.union(title).size
            p to score
        }.filter { it.second >= THRESHOLD }
        return candidates.singleOrNull()?.first?.answer
    }
}
