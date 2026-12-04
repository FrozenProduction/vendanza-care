package pt.upca.vendanzacare.dados

import android.content.Context

/** Private settings for the current UID. The guest can keep a local consultation header. */
class Preferencias(context: Context, userId: String) {

    private val prefs = EspacoLocal.preferencias(context, "vendanzacare_prefs", userId)

    var escalaTexto: Float
        get() = prefs.getFloat(CHAVE_ESCALA, 1f)
        set(valor) = prefs.edit().putFloat(CHAVE_ESCALA, valor.coerceIn(1f, 2f)).apply()

    /** "pt" or "en". Only the interface follows it — see [pt.upca.vendanzacare.ui.Textos]. */
    var idioma: String
        get() = prefs.getString(CHAVE_IDIOMA, "pt") ?: "pt"
        set(valor) = prefs.edit().putString(CHAVE_IDIOMA, valor).apply()

    var nome: String
        get() = prefs.getString(CHAVE_NOME, "").orEmpty()
        set(valor) = prefs.edit().putString(CHAVE_NOME, valor.trim()).apply()

    /** ISO `yyyy-mm-dd`, or empty. Read once per appointment, never queried — text is enough. */
    var nascimento: String
        get() = prefs.getString(CHAVE_NASCIMENTO, "").orEmpty()
        set(valor) = prefs.edit().putString(CHAVE_NASCIMENTO, valor).apply()

    fun perguntasEscolhidas(): Set<String> = prefs.getStringSet(CHAVE_PERGUNTAS, emptySet()) ?: emptySet()

    fun guardarPerguntas(ids: Set<String>) {
        // a fresh set: SharedPreferences does not copy it, and mutating the returned one is undefined
        prefs.edit().putStringSet(CHAVE_PERGUNTAS, HashSet(ids)).apply()
    }

    private companion object {
        const val CHAVE_ESCALA = "escala_texto"
        const val CHAVE_IDIOMA = "idioma"
        const val CHAVE_NOME = "nome"
        const val CHAVE_NASCIMENTO = "nascimento"
        const val CHAVE_PERGUNTAS = "perguntas"
    }
}
