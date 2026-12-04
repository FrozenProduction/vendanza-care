package pt.upca.vendanzacare.dominio

/**
 * The brand → active-ingredient table the OCR reads against, as a type a container can inject.
 *
 * A bare `Map<String, List<String>>` cannot be a Hilt binding without a qualifier, and a qualifier used once
 * is just indirection. This is also the more honest name: the thing being injected is the dictionary, not any
 * map that happens to have that shape.
 */
data class DicionarioMarcas(val entradas: Map<String, List<String>> = emptyMap()) {
    val vazio: Boolean get() = entradas.isEmpty()
}
