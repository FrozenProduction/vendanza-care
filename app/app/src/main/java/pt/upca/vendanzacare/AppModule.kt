package pt.upca.vendanzacare

import android.content.Context
import android.net.Uri
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import org.json.JSONObject
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.dados.bd.ArranqueDados
import pt.upca.vendanzacare.dados.bd.ContactoDao
import pt.upca.vendanzacare.dados.bd.MedicamentoDao
import pt.upca.vendanzacare.dados.bd.TomaDao
import pt.upca.vendanzacare.dados.bd.VendanzaDatabase
import pt.upca.vendanzacare.dados.repositorios.AssetsConteudoRepositorio
import pt.upca.vendanzacare.dados.repositorios.RoomContactoRepositorio
import pt.upca.vendanzacare.dados.repositorios.RoomMedicamentoRepositorio
import pt.upca.vendanzacare.dados.repositorios.RoomTomaRepositorio
import pt.upca.vendanzacare.dados.repositorios.SharedPreferencesRepositorio
import pt.upca.vendanzacare.dominio.DicionarioMarcas
import pt.upca.vendanzacare.dominio.LinhaOcr
import pt.upca.vendanzacare.dominio.repositorios.ContactoRepositorio
import pt.upca.vendanzacare.dominio.repositorios.ConteudoRepositorio
import pt.upca.vendanzacare.dominio.repositorios.MedicamentoRepositorio
import pt.upca.vendanzacare.dominio.repositorios.PreferenciasRepositorio
import pt.upca.vendanzacare.dominio.repositorios.TomaRepositorio
import pt.upca.vendanzacare.ia.LeitorCaixaOcr
import javax.inject.Singleton

/**
 * Single Hilt Dependency Injection module for VendanzaCare (Clean Architecture composition root).
 *
 * Provides the Room database & DAOs, Repositories (Room, SharedPreferences, Assets, Auth),
 * and the on-device ML Kit OCR reader + INFARMED brand dictionary.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    /** Seam for testing OCR without ML Kit. */
    fun interface LeitorOcr {
        fun ler(foto: Uri): List<LinhaOcr>
    }

    // --- Room Database & DAOs ---

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VendanzaDatabase =
        VendanzaDatabase.obter(context)

    @Provides
    fun provideMedicamentoDao(bd: VendanzaDatabase): MedicamentoDao = bd.medicamentos()

    @Provides
    fun provideTomaDao(bd: VendanzaDatabase): TomaDao = bd.tomas()

    @Provides
    fun provideContactoDao(bd: VendanzaDatabase): ContactoDao = bd.contactos()

    // --- Repositories (Single Source of Truth) ---

    @Provides
    @Singleton
    fun provideMedicamentoRepositorio(
        dao: MedicamentoDao,
        arranque: ArranqueDados,
    ): MedicamentoRepositorio = RoomMedicamentoRepositorio(dao, arranque)

    @Provides
    @Singleton
    fun provideTomaRepositorio(
        dao: TomaDao,
        arranque: ArranqueDados,
    ): TomaRepositorio = RoomTomaRepositorio(dao, arranque)

    @Provides
    @Singleton
    fun provideContactoRepositorio(
        dao: ContactoDao,
        arranque: ArranqueDados,
    ): ContactoRepositorio = RoomContactoRepositorio(dao, arranque)

    @Provides
    @Singleton
    fun providePreferenciasRepositorio(
        @ApplicationContext context: Context,
    ): PreferenciasRepositorio = SharedPreferencesRepositorio(context)

    @Provides
    @Singleton
    fun provideConteudoRepositorio(
        @ApplicationContext context: Context,
    ): ConteudoRepositorio = AssetsConteudoRepositorio(context)

    @Provides
    @Singleton
    fun provideAuthRepository(
        @ApplicationContext context: Context,
    ): AuthRepository = AuthRepository.obter(context)

    // --- On-Device OCR & Brand Dictionary ---

    @Provides
    fun provideLeitorOcr(@ApplicationContext context: Context): LeitorOcr = LeitorOcr { foto ->
        LeitorCaixaOcr.ler(context, foto)
    }

    @Provides
    @Singleton
    fun provideDicionarioMarcas(@ApplicationContext context: Context): DicionarioMarcas = DicionarioMarcas(
        runCatching {
            val json = JSONObject(
                context.assets.open("medicamentos_pt.json").bufferedReader().use { it.readText() },
            )
            json.keys().asSequence().associateWith { marca ->
                val lista = json.getJSONArray(marca)
                (0 until lista.length()).map(lista::getString)
            }
        }.getOrDefault(emptyMap()),
    )
}
