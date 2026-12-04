package pt.upca.vendanzacare.di

import android.content.Context
import android.net.Uri
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import org.json.JSONObject
import pt.upca.vendanzacare.dominio.DicionarioMarcas
import pt.upca.vendanzacare.dominio.LinhaOcr
import pt.upca.vendanzacare.ia.LeitorCaixaOcr
import javax.inject.Singleton

/**
 * The on-device OCR reader and the brand→ingredient dictionary it is matched against.
 *
 * [LeitorCaixaOcr] is an object because the ML Kit recogniser is created and closed inside each read; this
 * module exposes it behind [LeitorOcr] so a test can substitute a fake and the ViewModel never reaches for the
 * singleton directly.
 */
@Module
@InstallIn(SingletonComponent::class)
object IaModulo {

    /** The seam a test uses to replace the ML Kit call. */
    fun interface LeitorOcr {
        /** Blocking; callers run it on `Dispatchers.IO`. */
        fun ler(foto: Uri): List<LinhaOcr>
    }

    @Provides
    fun leitor(@ApplicationContext context: Context): LeitorOcr = LeitorOcr { foto ->
        LeitorCaixaOcr.ler(context, foto)
    }

    /**
     * `assets/medicamentos_pt.json`, as brand → active ingredients. Read once: the file ships with the APK and
     * never changes at runtime. A malformed file yields an empty dictionary rather than a crash — the OCR then
     * declines to name anything, which is the safe outcome.
     */
    @Provides
    @Singleton
    fun dicionario(@ApplicationContext context: Context): DicionarioMarcas = DicionarioMarcas(runCatching {
        val json = JSONObject(
            context.assets.open("medicamentos_pt.json").bufferedReader().use { it.readText() },
        )
        json.keys().asSequence().associateWith { marca ->
            val lista = json.getJSONArray(marca)
            (0 until lista.length()).map(lista::getString)
        }
    }.getOrDefault(emptyMap()))
}
