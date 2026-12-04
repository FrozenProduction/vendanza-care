package pt.upca.vendanzacare.dados

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import org.json.JSONArray
import org.json.JSONObject
import pt.upca.vendanzacare.dominio.Contacto

/**
 * The person's own emergency contacts, as one JSON string in private SharedPreferences — same shape and same
 * rules as [MedicacaoStore]: no backup, no network, in the order they were added.
 */
class ContactosStore(context: Context, userId: String) {

    private val prefs = EspacoLocal.preferencias(context, "vendanzacare_contactos", userId)

    fun listar(): List<Contacto> {
        val bruto = prefs.getString(CHAVE, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(bruto)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                Contacto(id = o.getString("id"), nome = o.getString("nome"), numero = o.getString("numero"))
            }
        }.getOrElse { emptyList() }
    }

    /** Replaces the contact with the same id in place, or adds it at the end. */
    fun guardar(contacto: Contacto) {
        val lista = listar()
        val novo = if (lista.any { it.id == contacto.id }) {
            lista.map { if (it.id == contacto.id) contacto else it }
        } else {
            lista + contacto
        }
        gravar(novo)
    }

    fun apagar(id: String) = gravar(listar().filterNot { it.id == id })

    private fun gravar(lista: List<Contacto>) {
        val array = JSONArray()
        for (c in lista) {
            array.put(JSONObject().apply {
                put("id", c.id)
                put("nome", c.nome)
                put("numero", c.numero)
            })
        }
        prefs.edit().putString(CHAVE, array.toString()).apply()
    }

    companion object {
        private const val CHAVE = "lista"

        /** Name and number of the picked row; null if the picker handed back something unreadable. */
        fun lerTelefone(contexto: Context, uri: Uri): Pair<String, String>? = runCatching {
            val colunas = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            )
            contexto.contentResolver.query(uri, colunas, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                val numero = c.getString(1).orEmpty()
                if (numero.isBlank()) null else c.getString(0).orEmpty() to numero
            }
        }.getOrNull()
    }
}
