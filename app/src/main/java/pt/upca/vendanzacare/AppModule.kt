package pt.upca.vendanzacare

import android.content.Context
import android.net.Uri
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
import pt.upca.vendanzacare.repositories.AccountDataManager
import pt.upca.vendanzacare.repositories.AssetsContentRepository
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.CloudMedicationReader
import pt.upca.vendanzacare.repositories.CloudSyncCoordinator
import pt.upca.vendanzacare.repositories.CloudSyncGateway
import pt.upca.vendanzacare.repositories.CompatibilityChecker
import pt.upca.vendanzacare.repositories.ContactPickerReader
import pt.upca.vendanzacare.repositories.ContactRepository
import pt.upca.vendanzacare.repositories.ContentRepository
import pt.upca.vendanzacare.repositories.DefaultAccountDataManager
import pt.upca.vendanzacare.repositories.DefaultGuestDataImporter
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.EmergencyPdfExporter
import pt.upca.vendanzacare.repositories.FirebaseAuthRepository
import pt.upca.vendanzacare.repositories.GuestDataImporter
import pt.upca.vendanzacare.repositories.LocalPhotoRepository
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.NoOpCloudSyncGateway
import pt.upca.vendanzacare.repositories.OcrReader
import pt.upca.vendanzacare.repositories.OfflineGuestAuthRepository
import pt.upca.vendanzacare.repositories.PhotoRepository
import pt.upca.vendanzacare.repositories.PreferencesRepository
import pt.upca.vendanzacare.repositories.QrCodeEncoder
import pt.upca.vendanzacare.repositories.ReminderScheduler
import pt.upca.vendanzacare.repositories.RoomContactRepository
import pt.upca.vendanzacare.repositories.RoomDoseRepository
import pt.upca.vendanzacare.repositories.RoomMedicationRepository
import pt.upca.vendanzacare.repositories.SharedPreferencesRepository
import pt.upca.vendanzacare.services.cloud.FirestoreSyncGateway
import pt.upca.vendanzacare.services.local.AssetsContentParser
import pt.upca.vendanzacare.services.local.EmergencyCardPdfGenerator
import pt.upca.vendanzacare.services.local.PhoneContactsReader
import pt.upca.vendanzacare.services.local.QrCodeGenerator
import pt.upca.vendanzacare.services.ocr.FirebaseCompatibilityChecker
import pt.upca.vendanzacare.services.ocr.FirebaseGeminiBoxReader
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

    // Room repositories share the same database, migration coordinator and optional Firestore sync gateway.

    @Provides
    @Singleton
    fun provideCloudSyncGateway(firestore: FirebaseFirestore?): CloudSyncGateway =
        if (firestore != null) FirestoreSyncGateway(firestore) else NoOpCloudSyncGateway

    @Provides
    @Singleton
    fun provideMedicationRepository(
        dao: MedicationDao,
        bootstrap: DatabaseBootstrap,
        cloud: CloudSyncGateway,
        photos: PhotoRepository.Factory,
    ): MedicationRepository = RoomMedicationRepository(dao, bootstrap, cloud, photos)

    @Provides
    @Singleton
    fun provideDoseRepository(
        dao: DoseDao,
        bootstrap: DatabaseBootstrap,
        cloud: CloudSyncGateway,
    ): DoseRepository = RoomDoseRepository(dao, bootstrap, cloud)

    @Provides
    @Singleton
    fun provideContactRepository(
        dao: ContactDao,
        bootstrap: DatabaseBootstrap,
        cloud: CloudSyncGateway,
    ): ContactRepository = RoomContactRepository(dao, bootstrap, cloud)

    @Provides
    @Singleton
    fun providePreferencesRepository(
        @ApplicationContext context: Context,
    ): PreferencesRepository = SharedPreferencesRepository(context)

    @Provides
    @Singleton
    fun provideGuestDataImporter(
        medications: MedicationRepository,
        doses: DoseRepository,
        contacts: ContactRepository,
        preferences: PreferencesRepository,
        photos: PhotoRepository.Factory,
        sync: CloudSyncCoordinator,
    ): GuestDataImporter = DefaultGuestDataImporter(
        medications = medications,
        doses = doses,
        contacts = contacts,
        preferences = preferences,
        photos = photos,
        sync = sync,
    )

    @Provides
    @Singleton
    fun provideAccountDataManager(
        auth: AuthRepository,
        cloud: CloudSyncGateway,
        medications: MedicationRepository,
        doses: DoseRepository,
        contacts: ContactRepository,
        preferences: PreferencesRepository,
        photos: PhotoRepository.Factory,
        pdfExporter: EmergencyPdfExporter,
        reminders: ReminderScheduler,
        sync: CloudSyncCoordinator,
    ): AccountDataManager = DefaultAccountDataManager(
        auth = auth,
        cloud = cloud,
        medications = medications,
        doses = doses,
        contacts = contacts,
        preferences = preferences,
        photos = photos,
        pdfExporter = pdfExporter,
        reminders = reminders,
        sync = sync,
    )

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

    // On-device OCR, optional Firebase AI Logic cloud reader, and the bundled brand dictionary.

    @Provides
    fun provideOcrReader(@ApplicationContext context: Context): OcrReader = OcrReader { photoUri ->
        MlKitBoxOcrReader.read(context, Uri.parse(photoUri))
    }

    @Provides
    @Singleton
    fun provideCloudMedicationReader(@ApplicationContext context: Context): CloudMedicationReader =
        defaultFirebaseApp(context)?.let { app -> FirebaseGeminiBoxReader(context, app) }
            ?: CloudMedicationReader { null }

    @Provides
    @Singleton
    fun provideCompatibilityChecker(@ApplicationContext context: Context): CompatibilityChecker =
        defaultFirebaseApp(context)?.let { app -> FirebaseCompatibilityChecker(app) }
            ?: CompatibilityChecker { _, _ -> null }

    @Provides
    @Singleton
    fun provideQrCodeEncoder(): QrCodeEncoder = QrCodeGenerator()

    @Provides
    @Singleton
    fun providePdfExporter(@ApplicationContext context: Context, qrCodeEncoder: QrCodeEncoder): EmergencyPdfExporter =
        EmergencyCardPdfGenerator(context, qrCodeEncoder)

    @Provides
    @Singleton
    fun provideBrandDictionary(@ApplicationContext context: Context): BrandDictionary =
        AssetsContentParser.brandDictionary(context)
}
