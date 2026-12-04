package pt.upca.vendanzacare.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import pt.upca.vendanzacare.dados.bd.ContactoDao
import pt.upca.vendanzacare.dados.bd.MedicamentoDao
import pt.upca.vendanzacare.dados.bd.TomaDao
import pt.upca.vendanzacare.dados.bd.VendanzaDatabase
import javax.inject.Singleton

/**
 * The database and its DAOs, one instance each for the process.
 *
 * A DAO is stateless (Room generates it from the database), so `@Singleton` here is about not rebuilding the
 * database handle, not about sharing mutable state.
 */
@Module
@InstallIn(SingletonComponent::class)
object BaseDadosModulo {

    @Provides
    @Singleton
    fun baseDados(@ApplicationContext context: Context): VendanzaDatabase = VendanzaDatabase.obter(context)

    @Provides
    fun medicamentoDao(bd: VendanzaDatabase): MedicamentoDao = bd.medicamentos()

    @Provides
    fun tomaDao(bd: VendanzaDatabase): TomaDao = bd.tomas()

    @Provides
    fun contactoDao(bd: VendanzaDatabase): ContactoDao = bd.contactos()
}
