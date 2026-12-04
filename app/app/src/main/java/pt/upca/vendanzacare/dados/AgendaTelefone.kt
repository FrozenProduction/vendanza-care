package pt.upca.vendanzacare.dados

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract

/**
 * Reads a name and number from the system contact picker.
 *
 * Separate from the storage layer: this only touches the OS provider and never writes anything. The picked
 * pair is then saved through [pt.upca.vendanzacare.dominio.repositorios.ContactoRepositorio] like any other
 * contact typed by hand.
 */
object AgendaTelefone {

    /** Name and number of the picked row; null if the picker handed back something unreadable. */
    fun ler(contexto: Context, uri: Uri): Pair<String, String>? = runCatching {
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
