package pt.upca.vendanzacare.dados.repositorios

import android.content.Context
import pt.upca.vendanzacare.dados.EspacoLocal
import pt.upca.vendanzacare.dominio.repositorios.PreferenciasRepositorio

/**
 * `SharedPreferences`, one file per person, for the handful of settings that are not clinical rows.
 *
 * Same `EspacoLocal` scoping the app already used, so an existing installation keeps its text scale, language
 * and chosen questions. Not a Room table on purpose: see [PreferenciasRepositorio].
 */
class SharedPreferencesRepositorio(private val context: Context) : PreferenciasRepositorio {

    private fun prefs(userId: String) =
        EspacoLocal.preferencias(context, ARQUIVO, userId)

    override fun escalaTexto(userId: String): Float =
        prefs(userId).getFloat(CHAVE_ESCALA, 1f).coerceIn(1f, ESCALA_MAXIMA)

    override fun guardarEscalaTexto(userId: String, valor: Float) {
        prefs(userId).edit().putFloat(CHAVE_ESCALA, valor.coerceIn(1f, ESCALA_MAXIMA)).apply()
    }

    override fun idioma(userId: String): String = prefs(userId).getString(CHAVE_IDIOMA, "pt") ?: "pt"

    override fun guardarIdioma(userId: String, valor: String) {
        prefs(userId).edit().putString(CHAVE_IDIOMA, valor).apply()
    }

    override fun nome(userId: String): String = prefs(userId).getString(CHAVE_NOME, "").orEmpty()

    override fun guardarNome(userId: String, valor: String) {
        prefs(userId).edit().putString(CHAVE_NOME, valor.trim()).apply()
    }

    override fun nascimento(userId: String): String = prefs(userId).getString(CHAVE_NASCIMENTO, "").orEmpty()

    override fun guardarNascimento(userId: String, valor: String) {
        prefs(userId).edit().putString(CHAVE_NASCIMENTO, valor).apply()
    }

    override fun perguntasEscolhidas(userId: String): Set<String> =
        prefs(userId).getStringSet(CHAVE_PERGUNTAS, emptySet()) ?: emptySet()

    override fun guardarPerguntasEscolhidas(userId: String, ids: Set<String>) {
        // a fresh HashSet: SharedPreferences keeps the reference and mutating it afterwards is undefined
        prefs(userId).edit().putStringSet(CHAVE_PERGUNTAS, HashSet(ids)).apply()
    }

    private companion object {
        const val ARQUIVO = "vendanzacare_prefs"
        const val ESCALA_MAXIMA = 2f
        const val CHAVE_ESCALA = "escala_texto"
        const val CHAVE_IDIOMA = "idioma"
        const val CHAVE_NOME = "nome"
        const val CHAVE_NASCIMENTO = "nascimento"
        const val CHAVE_PERGUNTAS = "perguntas"
    }
}
