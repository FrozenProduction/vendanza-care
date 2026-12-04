package pt.upca.vendanzacare.dominio

data class CaixaTexto(val esquerda: Int, val topo: Int, val direita: Int, val fundo: Int)
data class LinhaOcr(val texto: String, val confianca: Double, val caixa: CaixaTexto? = null)
data class CampoExtraido(val texto: String = "", val confianca: Double = 0.0)
data class Extracao(
    val marca: CampoExtraido = CampoExtraido(),
    val principio: CampoExtraido = CampoExtraido(),
    val dosagem: CampoExtraido = CampoExtraido(),
    val forma: CampoExtraido = CampoExtraido(),
)

/** Reads printed identity and strength only. Blank is a valid result for every field. */
class ExtratorMedicamento(entradas: Map<String, List<String>>, private val limiar: Double = LIMIAR_OCR) {
    companion object { const val LIMIAR_OCR = 0.75 }
    private data class Alias(val chave: String, val marca: String?, val principio: String)
    private data class Acerto(val alias: Alias, val score: Double, val linha: Int)
    private val palavras = Regex("[a-z0-9]+")
    private val aliases = entradas.flatMap { (marca, principios) ->
        val principio = principios.joinToString(" + ")
        listOf(Alias(chave(marca), marca, principio), Alias(chave(principio), null, principio))
    }.distinct().filter { it.chave.isNotBlank() }.groupBy { it.chave.length }
    private val dose = Regex("""(?<![\w.,/+-])(\d+(?:[.,]\d+)?)\s*(mcg|[µμ]g|mg|ml|ui|g)\b""")
    private val forma = Regex("""\b(comprimidos?|capsulas?|xarope|pomada|creme|solucao oral|suspensao oral)\b""")
    private val instrucao = Regex("""\b(tom[ae]\w*|administr\w*|aplicar|posologia|dia|dias|horas?|manha|noite|jejum|diari\w*|almoco|jantar|sos)\b""")
    private val separador = Regex("""[/+%]|\bpor\b|[-–]\s*\d""")

    init { require(limiar in 0.0..1.0) }

    fun extrair(linhas: List<LinhaOcr>): Extracao {
        val acertos = mutableListOf<Acerto>()
        for ((i, linha) in linhas.withIndex()) {
            val tokens = palavras.findAll(Regras.normalizar(linha.texto)).map { it.value }.toList()
            for (inicio in tokens.indices) {
                for (n in 1..minOf(5, tokens.size - inicio)) {
                    val token = tokens.subList(inicio, inicio + n).joinToString("")
                    if (token.length < 4) continue
                    // Fuzzy edits on short names produce unsafe near-neighbours. Multi-token windows must match exactly.
                    val erros = if (n == 1 && token.length >= 5) minOf(2, token.length / 5) else 0
                    for (tamanho in token.length - erros..token.length + erros) {
                        for (alias in aliases[tamanho].orEmpty()) {
                            val d = if (token == alias.chave) 0 else {
                                if (erros == 0) continue
                                distancia(token, alias.chave)
                            }
                            if (d > erros) continue
                            val score = minOf(linha.confianca.coerceIn(0.0, 1.0), 1.0 - d.toDouble() / maxOf(tamanho, token.length))
                            acertos += Acerto(alias, score, i)
                        }
                    }
                }
            }
        }
        // Even a second low-quality name makes the page ambiguous. Never join two prescription rows.
        val principio = acertos.map { it.alias.principio }.distinct().singleOrNull() ?: return Extracao()
        // A single recognised ingredient cannot identify an explicitly combined product.
        if (" + " !in principio && linhas.any { '+' in it.texto }) return Extracao()
        val melhor = acertos.maxOf { it.score }
        if (!melhor.isFinite() || melhor < limiar) return Extracao()
        val marcas = acertos.filter { it.alias.marca != null && it.score >= limiar }
        if (marcas.map { it.alias.marca }.distinct().size > 1) return Extracao()
        val nome = marcas.maxByOrNull { it.score }
        val identidades = acertos.filter { it.score >= limiar }.map { it.linha }.toSet()
        val doses = mutableListOf<CampoExtraido>()
        val formas = mutableListOf<CampoExtraido>()
        var doseAmbigua = false
        for ((i, linha) in linhas.withIndex()) {
            val texto = Regras.normalizar(linha.texto)
            if (instrucao.containsMatchIn(texto)) continue
            val dosagens = dose.findAll(texto).toList()
            val formasLidas = forma.findAll(texto).toList()
            val resto = forma.replace(dose.replace(texto, ""), "").trim()
            val isolada = resto.isEmpty() && i - 1 in identidades && vizinhas(linhas[i - 1].caixa, linha.caixa)
            if (i !in identidades && !isolada) {
                if (dosagens.isNotEmpty()) doseAmbigua = true
                continue
            }
            if (dosagens.isNotEmpty() && (dosagens.size > 1 || separador.containsMatchIn(texto.substring(dosagens.first().range.first)))) doseAmbigua = true
            for (m in dosagens) {
                val prefixo = texto.take(m.range.first).trimEnd()
                if (prefixo.lastOrNull()?.isDigit() == true || prefixo.endsWith("/") ||
                    Regex("""\d\s*(?:[-–—]|a|até|ate|x)$""").containsMatchIn(prefixo) ||
                    Regex("""[1-9]\d*[.,]\d{3}""").matches(m.groupValues[1])) doseAmbigua = true
                val unidade = when (val u = m.groupValues[2]) { "ui" -> "UI"; "µg", "μg" -> "mcg"; else -> u }
                doses += CampoExtraido(m.groupValues[1].replace('.', ',') + " " + unidade, linha.confianca)
            }
            for (m in formasLidas) {
                val f = when {
                    m.value.startsWith("capsula") -> "cápsulas"
                    m.value.startsWith("comprimido") -> "comprimidos"
                    m.value == "solucao oral" -> "solução oral"
                    m.value == "suspensao oral" -> "suspensão oral"
                    else -> m.value
                }
                formas += CampoExtraido(f, linha.confianca)
            }
        }
        return Extracao(nome?.let { CampoExtraido(it.alias.marca.orEmpty(), it.score) } ?: CampoExtraido(),
            CampoExtraido(principio, melhor), if (doseAmbigua) CampoExtraido() else unico(doses), unico(formas))
    }

    /** Never borrow a strength from a different column or a distant prescription row. */
    private fun vizinhas(acima: CaixaTexto?, abaixo: CaixaTexto?): Boolean {
        if (acima == null || abaixo == null) return true
        val altura = maxOf(acima.fundo - acima.topo, abaixo.fundo - abaixo.topo)
        val sobreposicao = minOf(acima.direita, abaixo.direita) - maxOf(acima.esquerda, abaixo.esquerda)
        return sobreposicao > 0 && abaixo.topo >= acima.topo && abaixo.topo - acima.fundo <= altura
    }

    private fun unico(campos: List<CampoExtraido>): CampoExtraido {
        if (campos.map { it.texto }.distinct().size != 1) return CampoExtraido()
        return campos.maxByOrNull { it.confianca }?.takeIf { it.confianca in limiar..1.0 } ?: CampoExtraido()
    }

    private fun chave(s: String) = palavras.findAll(Regras.normalizar(s)).joinToString("") { it.value }

    private fun distancia(a: String, b: String): Int {
        var antes = IntArray(b.length + 1) { it }
        var atual = IntArray(b.length + 1)
        for (i in a.indices) {
            atual[0] = i + 1
            for (j in b.indices) atual[j + 1] = minOf(atual[j] + 1, antes[j + 1] + 1,
                antes[j] + if (a[i] == b[j]) 0 else 1)
            val troca = antes
            antes = atual
            atual = troca
        }
        return antes.last()
    }
}
