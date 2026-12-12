package pt.upca.vendanzacare

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import pt.upca.vendanzacare.database.ContactDao
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.database.DoseDao
import pt.upca.vendanzacare.database.MedicationDao
import pt.upca.vendanzacare.database.VendanzaDatabase
import pt.upca.vendanzacare.domain.BrandDictionary
import pt.upca.vendanzacare.repositories.AssetsContentRepository
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.ContactPickerReader
import pt.upca.vendanzacare.repositories.ContactRepository
import pt.upca.vendanzacare.repositories.ContentRepository
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.FirebaseAuthRepository
import pt.upca.vendanzacare.repositories.LocalPhotoRepository
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.OcrReader
import pt.upca.vendanzacare.repositories.OfflineGuestAuthRepository
import pt.upca.vendanzacare.repositories.PhotoRepository
import pt.upca.vendanzacare.repositories.PreferencesRepository
import pt.upca.vendanzacare.repositories.ReminderScheduler
import pt.upca.vendanzacare.repositories.RoomContactRepository
import pt.upca.vendanzacare.repositories.RoomDoseRepository
import pt.upca.vendanzacare.repositories.RoomMedicationRepository
import pt.upca.vendanzacare.repositories.SharedPreferencesRepository
import pt.upca.vendanzacare.services.local.AssetsContentParser
import pt.upca.vendanzacare.services.local.PhoneContactsReader
import pt.upca.vendanzacare.services.ocr.MlKitBoxOcrReader
import pt.upca.vendanzacare.services.reminders.AlarmReminderScheduler

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    fun providePhotos(@ApplicationContext context: Context): PhotoRepository.Factory =
        PhotoRepository.Factory { userId -> LocalPhotoRepository(context, userId) }

    @Provides
    fun provideContactPicker(@ApplicationContext context: Context): ContactPickerReader =
        ContactPickerReader { uri -> PhoneContactsReader.read(context, uri) }

    @Provides
    fun provideReminderScheduler(scheduler: AlarmReminderScheduler): ReminderScheduler = scheduler

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VendanzaDatabase =
        VendanzaDatabase.getInstance(context)

    @Provides
    fun provideMedicationDao(database: VendanzaDatabase): MedicationDao = database.medications()

    @Provides
    fun provideDoseDao(database: VendanzaDatabase): DoseDao = database.doses()

    @Provides
    fun provideContactDao(database: VendanzaDatabase): ContactDao = database.contacts()

    // Room repositories share the same database and migration coordinator.

    @Provides
    @Singleton
    fun provideMedicationRepository(
        dao: MedicationDao,
        bootstrap: DatabaseBootstrap,
    ): MedicationRepository = RoomMedicationRepository(dao, bootstrap)

    @Provides
    @Singleton
    fun provideDoseRepository(
        dao: DoseDao,
        bootstrap: DatabaseBootstrap,
    ): DoseRepository = RoomDoseRepository(dao, bootstrap)

    @Provides
    @Singleton
    fun provideContactRepository(
        dao: ContactDao,
        bootstrap: DatabaseBootstrap,
    ): ContactRepository = RoomContactRepository(dao, bootstrap)

    @Provides
    @Singleton
    fun providePreferencesRepository(
        @ApplicationContext context: Context,
    ): PreferencesRepository = SharedPreferencesRepository(context)

    @Provides
    @Singleton
    fun provideContentRepository(
        @ApplicationContext context: Context,
    ): ContentRepository = AssetsContentRepository(context)

    @Provides
    @Singleton
    fun provideFirebaseAuth(@ApplicationContext context: Context): FirebaseAuth? =
        defaultFirebaseApp(context)?.let { FirebaseAuth.getInstance(it) }

    @Provides
    @Singleton
    fun provideFirestore(@ApplicationContext context: Context): FirebaseFirestore? =
        defaultFirebaseApp(context)?.let { app ->
            FirebaseFirestore.getInstance(app).apply {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build()).build()
            }
        }

    private fun defaultFirebaseApp(context: Context) =
        FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }

    @Provides
    @Singleton
    fun provideAuthRepository(auth: FirebaseAuth?, firestore: FirebaseFirestore?): AuthRepository =
        if (auth != null && firestore != null) FirebaseAuthRepository(auth, firestore) else OfflineGuestAuthRepository()

    // On-device OCR and the bundled brand dictionary.

    @Provides
    fun provideOcrReader(@ApplicationContext context: Context): OcrReader = OcrReader { photo ->
        MlKitBoxOcrReader.read(context, photo)
    }

    @Provides
    @Singleton
    fun provideBrandDictionary(@ApplicationContext context: Context): BrandDictionary =
        AssetsContentParser.brandDictionary(context)
}
