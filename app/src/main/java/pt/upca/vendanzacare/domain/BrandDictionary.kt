package pt.upca.vendanzacare.domain

class BrandDictionary(val entries: Map<String, List<String>>) {
    private val brands = entries.mapKeys { key(it.key) }
        .mapValues { (_, ingredients) -> ingredients.map(MedicationRules::normalize) }
    private val labels = entries.values.flatten().associateBy(MedicationRules::normalize)

    fun brand(words: List<String>): List<String>? {
        for (size in minOf(3, words.size) downTo 1) {
            brands[key(words.take(size).joinToString(""))]?.let { return it }
        }
        return null
    }

    fun displayLabel(ingredient: String): String = labels[ingredient] ?: ingredient

    private fun key(text: String) = MedicationRules.normalize(text).filter(Char::isLetterOrDigit)
}
