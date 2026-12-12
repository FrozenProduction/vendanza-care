package pt.upca.vendanzacare.services.local

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract

object PhoneContactsReader {

    /** Name and number of the picked row; null if the picker handed back something unreadable. */
    fun read(context: Context, uri: Uri): Pair<String, String>? = runCatching {
        val columns = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        context.contentResolver.query(uri, columns, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return@use null
            val number = c.getString(1).orEmpty()
            if (number.isBlank()) null else c.getString(0).orEmpty() to number
        }
    }.getOrNull()
}
