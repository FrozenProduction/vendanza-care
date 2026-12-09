package pt.upca.vendanzacare.dominio.repositorios

import kotlinx.coroutines.flow.Flow
import pt.upca.vendanzacare.dominio.Contacto
import pt.upca.vendanzacare.dominio.Medicamento
import pt.upca.vendanzacare.dominio.Modulo
import pt.upca.vendanzacare.dominio.Pergunta

/**
 * The medicine list, as the presentation layer sees it.
 *
 * Pure Kotlin on purpose: the interface names no Android type, so a ViewModel can be exercised on the JVM with
 * an in-memory implementation. `dados/` provides the Room-backed one, the only place that knows a table exists.
 */
interface MedicamentoRepositorio {
    /** Live list for [userId]; emits again after every write. */
    fun observar(userId: String): Flow<List<Medicamento>>

    suspend fun listar(userId: String): List<Medicamento>

    suspend fun porId(userId: String, id: String): Medicamento?

    suspend fun guardar(userId: String, medicamento: Medicamento)

    suspend fun apagar(userId: String, id: String)
}

/**
 * The doses marked taken. One row per (person, day, dose), so today's ticks and the 14-day window are both
 * queries rather than in-memory bookkeeping.
 */
interface TomaRepositorio {
    /**
     * The dose keys marked taken on [dia]. The flow re-emits when a mark changes here or from the notification,
     * which is what makes the home screen update by itself while the app is open.
     */
    fun observar(userId: String, dia: String): Flow<Set<String>>

    suspend fun tomadas(userId: String, dia: String): Set<String>

    suspend fun marcar(userId: String, dia: String, chaves: Collection<String>, tomada: Boolean)

    /** Drops days older than [RegistoTomas.DIAS_GUARDADOS]; called on every write. */
    suspend fun limparAntigos(userId: String, corte: String)
}

/** The person's own emergency numbers. The national ones are constants in the UI, not rows. */
interface ContactoRepositorio {
    fun observar(userId: String): Flow<List<Contacto>>

    suspend fun listar(userId: String): List<Contacto>

    suspend fun guardar(userId: String, contacto: Contacto)

    suspend fun apagar(userId: String, id: String)
}

/**
 * The lightweight UI preferences that are not clinical rows: text scale, language, the chosen questions, and
 * the guest's own identifying details.
 *
 * These stay in `SharedPreferences` deliberately. They are read on the first frame of every launch and written
 * one value at a time; a table with one row per setting would add a database round trip to drawing the screen
 * without making anything more testable. They are still scoped by `userId`, exactly like the Room tables.
 */
interface PreferenciasRepositorio {
    fun escalaTexto(userId: String): Float
    fun guardarEscalaTexto(userId: String, valor: Float)

    fun idioma(userId: String): String
    fun guardarIdioma(userId: String, valor: String)

    fun nome(userId: String): String
    fun guardarNome(userId: String, valor: String)

    fun nascimento(userId: String): String
    fun guardarNascimento(userId: String, valor: String)

    fun perguntasEscolhidas(userId: String): Set<String>
    fun guardarPerguntasEscolhidas(userId: String, ids: Set<String>)
}

/** Bundled educational guides and consultation questions, hidden behind a pure domain contract. */
interface ConteudoRepositorio {
    fun modulos(): List<Modulo>
    fun modulo(id: String): Modulo?
    fun perguntas(): List<Pergunta>
}
