package pt.upca.vendanzacare.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import pt.upca.vendanzacare.dados.auth.AuthRepository
import pt.upca.vendanzacare.dados.auth.FirebaseAuthRepository
import pt.upca.vendanzacare.dados.auth.OfflineGuestAuthRepository
import pt.upca.vendanzacare.dados.repositorios.RoomContactoRepositorio
import pt.upca.vendanzacare.dados.repositorios.RoomMedicamentoRepositorio
import pt.upca.vendanzacare.dados.repositorios.RoomTomaRepositorio
import pt.upca.vendanzacare.dados.repositorios.SharedPreferencesRepositorio
import pt.upca.vendanzacare.dados.bd.ContactoDao
import pt.upca.vendanzacare.dados.bd.MedicamentoDao
import pt.upca.vendanzacare.dados.bd.TomaDao
import pt.upca.vendanzacare.dominio.repositorios.ContactoRepositorio
import pt.upca.vendanzacare.dominio.repositorios.MedicamentoRepositorio
import pt.upca.vendanzacare.dominio.repositorios.PreferenciasRepositorio
import pt.upca.vendanzacare.dominio.repositorios.TomaRepositorio
import javax.inject.Singleton

/**
 * Binds the interfaces in `dominio/repositorios` to the Room and SharedPreferences implementations in `dados/`.
 *
 * This is the only place that knows both sides. A ViewModel asks for [MedicamentoRepositorio] and never learns
 * that Room exists; a test passes an in-memory implementation and never learns that Hilt exists.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoriosModulo {

    @dagger.Binds
    @Singleton
    abstract fun medicamentos(impl: RoomMedicamentoRepositorio): MedicamentoRepositorio

    @dagger.Binds
    @Singleton
    abstract fun tomas(impl: RoomTomaRepositorio): TomaRepositorio

    @dagger.Binds
    @Singleton
    abstract fun contactos(impl: RoomContactoRepositorio): ContactoRepositorio

    @dagger.Binds
    @Singleton
    abstract fun preferencias(impl: SharedPreferencesRepositorio): PreferenciasRepositorio

    companion object {
        @Provides
        fun medicamentosRoom(dao: MedicamentoDao): RoomMedicamentoRepositorio = RoomMedicamentoRepositorio(dao)

        @Provides
        fun tomasRoom(dao: TomaDao): RoomTomaRepositorio = RoomTomaRepositorio(dao)

        @Provides
        fun contactosRoom(dao: ContactoDao): RoomContactoRepositorio = RoomContactoRepositorio(dao)

        @Provides
        fun preferenciasSp(@ApplicationContext context: Context): SharedPreferencesRepositorio =
            SharedPreferencesRepositorio(context)
    }
}

/**
 * The account layer.
 *
 * `google-services.json` is optional in this project: a fresh clone without it must still build. Firebase
 * registers its default app only when the plugin ran, so this module checks for it and falls back to the
 * offline guest. Either way the rest of the app sees the same [AuthRepository].
 *
 * The UID callback re-arms the dose alarms: signing in or out changes whose medicines are on screen, and the
 * next alarm must belong to the person now using the phone.
 */
@Module
@InstallIn(SingletonComponent::class)
object AuthModulo {

    @Provides
    @Singleton
    fun autenticacao(@ApplicationContext context: Context): AuthRepository =
        AuthRepository.obter(context)
}
