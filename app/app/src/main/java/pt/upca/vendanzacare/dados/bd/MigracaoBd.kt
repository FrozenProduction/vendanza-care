package pt.upca.vendanzacare.dados.bd

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import pt.upca.vendanzacare.dados.EspacoLocal
import pt.upca.vendanzacare.dominio.Contacto
import pt.upca.vendanzacare.dominio.Medicamento

/**
 * One-time import of the SharedPreferences JSON the app used before Room.
 *
 * The old files (`vendanzacare_medicacao_<uid>`, `vendanzacare_contactos_<uid>`, `vendanzacare_tomas_<uid>`)
 * are still on disk after an update. This reads them, writes the same rows into Room and only then clears the
 * old keys — so an interrupted migration repeats safely instead of losing someone's medication list.
 *
 * The success mark is a boolean in `vendanzacare_bd_<uid>`; a second call returns immediately. Nothing here
 * touches the network and nothing leaves the phone.
 */
object MigracaoBd {

    private const val MEDICACAO = "vendanzacare_medicacao"
    private const val CONTACTOS = "vendanzacare_contactos"
    private const val TOMAS = "vendanzacare_tomas"
    private const val MARCA = "vendanzacare_bd"

    suspend fun migrar(context: Context, userId: String, bd: VendanzaDatabase) = withContext(Dispatchers.IO) {
        val estado = context.getSharedPreferences("${MARCA}_$userId", Context.MODE_PRIVATE)
        if (estado.getBoolean(CHAVE_CONCLUIDA, false)) return@withContext

        migrarMedicamentos(context, userId, bd, estado)
        migrarContactos(context, userId, bd)
        migrarTomas(context, userId, bd)
        estado.edit().putBoolean(CHAVE_CONCLUIDA, true).commit()
    }

    private suspend fun migrarMedicamentos(
        context: Context,
        userId: String,
        bd: VendanzaDatabase,
        estado: SharedPreferences,
    ) {
        val antigo = prefs(context, MEDICACAO, userId) ?: return
        val bruto = antigo.getString(CHAVE_LISTA, null) ?: return
        val entidades = runCatching {
            val array = JSONArray(bruto)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                val horas = o.optJSONArray("horas")
                MedicamentoEntity(
                    userId = userId,
                    id = id,
                    nome = o.optString("nome"),
                    dose = o.optString("dose"),
                    horas = if (horas == null) {
                        ""
                    } else {
                        (0 until horas.length()).map { horas.optInt(it) }.distinct().sorted().joinToString(",")
                    },
                    nota = o.optString("nota"),
                    foto = o.optString("foto").ifBlank { null },
                    principioAtivo = o.optString("principioAtivo"),
                    dosagem = o.optString("dosagem"),
                    forma = o.optString("forma"),
                )
            }
        }.getOrDefault(emptyList())

        // Copy first, clear second: a crash between the two leaves the old JSON, and the retry upserts the same
        // ids, which is harmless.
        for (e in entidades) bd.medicamentos().guardar(e)
        if (entidades.isNotEmpty()) antigo.edit().remove(CHAVE_LISTA).commit()
        estado.edit().putBoolean(CHAVE_MEDICACAO, true).commit()
    }

    private suspend fun migrarContactos(context: Context, userId: String, bd: VendanzaDatabase) {
        val antigo = prefs(context, CONTACTOS, userId) ?: return
        val bruto = antigo.getString(CHAVE_LISTA, null) ?: return
        val entidades = runCatching {
            val array = JSONArray(bruto)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                ContactoEntity(
                    userId = userId,
                    id = id,
                    nome = o.optString("nome"),
                    numero = o.optString("numero"),
                    ordem = i.toLong(),
                )
            }
        }.getOrDefault(emptyList())
        for (e in entidades) bd.contactos().guardar(e)
        if (entidades.isNotEmpty()) antigo.edit().remove(CHAVE_LISTA).commit()
    }

    private suspend fun migrarTomas(context: Context, userId: String, bd: VendanzaDatabase) {
        val antigo = prefs(context, TOMAS, userId) ?: return
        // Every other key is an ISO day; the migration marker lives in its own file, so no key is reserved here.
        for (dia in antigo.all.keys) {
            if (!dia.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) continue
            val chaves = antigo.getStringSet(dia, emptySet()).orEmpty()
            for (chave in chaves) {
                val separador = chave.lastIndexOf('@')
                val hora = chave.substring(separador + 1).toIntOrNull() ?: continue
                bd.tomas().marcar(
                    TomaEntity(
                        userId = userId,
                        dia = dia,
                        chave = chave,
                        idMedicamento = chave.substring(0, separador),
                        hora = hora,
                    ),
                )
            }
            antigo.edit().remove(dia).commit()
        }
    }

    /**
     * The old file for [userId]. `EspacoLocal` already moved pre-Room installs onto the per-person filename, so
     * this is a plain lookup and the legacy fallback lives in one place.
     */
    private fun prefs(context: Context, ficheiro: String, userId: String) =
        EspacoLocal.preferencias(context, ficheiro, userId)

    private const val CHAVE_CONCLUIDA = "concluida"
    private const val CHAVE_MEDICACAO = "medicacao"
    private const val CHAVE_LISTA = "lista"

    /** Kept for the tests and the reports: the row shape the migration writes, in domain terms. */
    internal fun paraDominio(e: MedicamentoEntity) = Medicamento(
        id = e.id,
        nome = e.nome,
        dose = e.dose,
        horas = e.horas.split(',').mapNotNull { it.toIntOrNull() },
        nota = e.nota,
        foto = e.foto,
        principioAtivo = e.principioAtivo,
        dosagem = e.dosagem,
        forma = e.forma,
    )

    internal fun paraDominio(e: ContactoEntity) = Contacto(id = e.id, nome = e.nome, numero = e.numero)
}
