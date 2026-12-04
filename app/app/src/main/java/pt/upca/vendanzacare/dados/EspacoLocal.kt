package pt.upca.vendanzacare.dados

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File

/** Legacy data has no owner. Only the local guest can inherit it. */
object EspacoLocal {
    const val CONVIDADO = "local_guest"
    private const val MIGRACAO = "vendanzacare_migracao"
    private val ficheiros = listOf("vendanzacare_medicacao", "vendanzacare_contactos", "vendanzacare_prefs", "vendanzacare_tomas")

    fun pastaFotos(context: Context, userId: String): File {
        require(userId.matches(Regex("[a-zA-Z0-9_-]+")))
        return File(File(context.filesDir, "fotos"), userId).apply { mkdirs() }
    }

    fun preferencias(context: Context, ficheiro: String, userId: String): SharedPreferences {
        migrar(context)
        return context.getSharedPreferences("${ficheiro}_$userId", Context.MODE_PRIVATE)
    }

    @Synchronized
    fun migrar(context: Context) {
        val estado = context.getSharedPreferences(MIGRACAO, Context.MODE_PRIVATE)
        if (estado.getBoolean("concluida", false)) return
        val pasta = pastaFotos(context, CONVIDADO)
        val antigas = pasta.parentFile!!.listFiles().orEmpty().filter { it.isFile }
        // Copy first. A retry can reconstruct every URI until the new stores are committed.
        for (f in antigas) f.copyTo(File(pasta, f.name), overwrite = true)
        for (nome in ficheiros) {
            val antigo = context.getSharedPreferences(nome, Context.MODE_PRIVATE)
            val novo = context.getSharedPreferences("${nome}_$CONVIDADO", Context.MODE_PRIVATE)
            val editor = novo.edit()
            for ((k, v) in antigo.all) {
                if (novo.contains(k)) continue
                when (v) {
                    is String -> editor.putString(k, if (nome == "vendanzacare_medicacao" && k == "lista")
                        migrarFotos(context, v, pasta) else v)
                    is Float -> editor.putFloat(k, v)
                    is Set<*> -> editor.putStringSet(k, v.filterIsInstance<String>().toSet())
                    is Int -> editor.putInt(k, v)
                    is Long -> editor.putLong(k, v)
                    is Boolean -> editor.putBoolean(k, v)
                }
            }
            check(editor.commit())
            check(antigo.edit().clear().commit())
        }
        for (f in antigas) check(f.delete() || !f.exists())
        check(estado.edit().putBoolean("concluida", true).commit())
    }

    private fun migrarFotos(context: Context, lista: String, pasta: File): String {
        val array = runCatching { JSONArray(lista) }.getOrNull() ?: return lista
        for (i in 0 until array.length()) {
            val med = array.optJSONObject(i) ?: continue
            val uri = Uri.parse(med.optString("foto"))
            if (uri.authority != "${context.packageName}.fotos") {
                if (uri.scheme == "content" && context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }) {
                    val fotos = Fotos(CONVIDADO)
                    val copiada = fotos.importar(context, uri)?.let { fotos.confirmar(context, it) }
                    if (copiada != null) med.put("foto", copiada)
                }
                continue
            }
            val nome = uri.lastPathSegment ?: continue
            if (File(nome).name != nome) continue
            val f = File(pasta, nome)
            if (f.isFile) med.put("foto", FileProvider.getUriForFile(context, uri.authority!!, f).toString())
        }
        return array.toString()
    }
}
