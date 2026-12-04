package pt.upca.vendanzacare.dominio

object Perguntar {
    const val SEM_RESPOSTA = "Não tenho essa informação. Fale com o seu médico ou ligue para o SNS 24."
    const val LIMIAR = 0.85

    /** Jaccard similarity over complete normalised tokens. Only reviewed entries are searchable. */
    fun procurar(texto: String, perguntas: List<Pergunta>): String {
        fun tokens(s: String) = Regex("[a-z0-9]+").findAll(Regras.normalizar(s)).map { it.value }.toSet()
        val consulta = tokens(texto)
        if (consulta.size < 2) return SEM_RESPOSTA
        fun qualificadores(tokens: Set<String>) = tokens.filter {
            it in setOf("nao", "nunca", "sem", "com") || it.any(Char::isDigit)
        }.toSet()
        val candidatos = perguntas.filter { it.validadaULSBE && !it.resposta.isNullOrBlank() }.map { p ->
            val titulo = tokens(p.texto)
            val score = if (qualificadores(titulo) != qualificadores(consulta)) 0.0 else
                consulta.intersect(titulo).size.toDouble() / consulta.union(titulo).size
            p to score
        }.filter { it.second >= LIMIAR }
        return candidatos.singleOrNull()?.first?.resposta ?: SEM_RESPOSTA
    }
}
