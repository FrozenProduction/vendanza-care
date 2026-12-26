package pt.upca.vendanzacare.services.local

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import org.json.JSONArray
import pt.upca.vendanzacare.models.GUEST_UID

/** Legacy data has no owner. Only the local guest can inherit it. */
object LocalStoragePaths {
    private const val MIGRATION = "vendanzacare_migracao"
    private val files = listOf("vendanzacare_medicacao", "vendanzacare_contactos", "vendanzacare_prefs", "vendanzacare_tomas")

    fun photoDirectory(context: Context, userId: String): File {
        require(userId.matches(Regex("[a-zA-Z0-9_-]+")))
        return File(File(context.filesDir, "fotos"), userId).apply { mkdirs() }
    }

    fun preferences(context: Context, file: String, userId: String): SharedPreferences {
        migrate(context)
        return context.getSharedPreferences("${file}_$userId", Context.MODE_PRIVATE)
    }

    @Synchronized
    fun migrate(context: Context) {
        val state = context.getSharedPreferences(MIGRATION, Context.MODE_PRIVATE)
        if (state.getBoolean("concluida", false)) return
        val directory = photoDirectory(context, GUEST_UID)
        val oldFiles = directory.parentFile!!.listFiles().orEmpty().filter { it.isFile }
        // Copy first. A retry can reconstruct every URI until the new stores are committed.
        for (f in oldFiles) f.copyTo(File(directory, f.name), overwrite = true)
        for (name in files) {
            val legacy = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val guestPrefs = context.getSharedPreferences("${name}_$GUEST_UID", Context.MODE_PRIVATE)
            val editor = guestPrefs.edit()
            for ((k, v) in legacy.all) {
                if (guestPrefs.contains(k)) continue
                when (v) {
                    is String -> editor.putString(k, if (name == "vendanzacare_medicacao" && k == "lista")
                        migratePhotos(context, v, directory) else v)
                    is Float -> editor.putFloat(k, v)
                    is Set<*> -> editor.putStringSet(k, v.filterIsInstance<String>().toSet())
                    is Int -> editor.putInt(k, v)
                    is Long -> editor.putLong(k, v)
                    is Boolean -> editor.putBoolean(k, v)
                }
            }
            check(editor.commit())
            check(legacy.edit().clear().commit())
        }
        for (f in oldFiles) check(f.delete() || !f.exists())
        check(state.edit().putBoolean("concluida", true).commit())
    }

    private fun migratePhotos(context: Context, list: String, directory: File): String {
        val array = runCatching { JSONArray(list) }.getOrNull() ?: return list
        for (i in 0 until array.length()) {
            val med = array.optJSONObject(i) ?: continue
            val uri = Uri.parse(med.optString("foto"))
            if (uri.authority != "${context.packageName}.fotos") {
                if (uri.scheme == "content" && context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }) {
                    val photos = PhotoStorage(GUEST_UID)
                    val copied = photos.importPhoto(context, uri)?.let { photos.confirm(context, it) }
                    if (copied != null) med.put("foto", copied)
                }
                continue
            }
            val name = uri.lastPathSegment ?: continue
            if (File(name).name != name) continue
            val f = File(directory, name)
            if (f.isFile) med.put("foto", FileProvider.getUriForFile(context, uri.authority!!, f).toString())
        }
        return array.toString()
    }
}
