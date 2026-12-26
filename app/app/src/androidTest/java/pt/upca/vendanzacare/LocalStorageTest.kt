package pt.upca.vendanzacare

import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.database.VendanzaDatabase
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.MedicationExtractor
import pt.upca.vendanzacare.models.Contact
import pt.upca.vendanzacare.models.GUEST_UID
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.repositories.RoomContactRepository
import pt.upca.vendanzacare.repositories.RoomDoseRepository
import pt.upca.vendanzacare.repositories.RoomMedicationRepository
import pt.upca.vendanzacare.repositories.SharedPreferencesRepository
import pt.upca.vendanzacare.services.local.AssetsContentParser
import pt.upca.vendanzacare.services.local.LocalStoragePaths
import pt.upca.vendanzacare.services.local.PhotoStorage
import pt.upca.vendanzacare.services.ocr.MlKitBoxOcrReader

@RunWith(AndroidJUnit4::class)
class LocalStorageTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun readsSyntheticBoxAndGuideImages() {
        val reader = MedicationExtractor(AssetsContentParser.brandDictionary(context).entries)
        val cases = listOf(
            listOf("Ben-u-ron 500 mg comprimidos") to listOf("paracetamol", "500 mg"),
            listOf("Guia de tratamento", "Omeprazol 20 mg", "Tomar uma cápsula de manhã") to listOf("omeprazol", "20 mg"),
        )
        for ((lines, expected) in cases) {
            val image = Bitmap.createBitmap(1400, 480, Bitmap.Config.ARGB_8888)
            val page = Canvas(image)
            page.drawColor(Color.WHITE)
            val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 58f }
            lines.forEachIndexed { i, line -> page.drawText(line, 50f, 90f + 115f * i, ink) }
            val file = File.createTempFile("ocr-teste-", ".png", context.cacheDir)
            try {
                file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                val recognizedLines = MlKitBoxOcrReader.read(context, Uri.fromFile(file))
                assertTrue(recognizedLines.any { it.bounds != null })
                val r = reader.extract(recognizedLines)
                assertEquals(expected, listOf(r.ingredient.text, r.strength.text))
            } finally {
                image.recycle()
                file.delete()
            }
        }
    }

    @Test fun migratesLegacyPhotoOnlyToGuest() = runBlocking {
        val root = File(context.filesDir, "fotos/teste-${UUID.randomUUID()}")
        val prefix = root.name + "_"
        val testPreferences = mutableSetOf<String>()
        val isolatedContext = object : ContextWrapper(context) {
            override fun getFilesDir() = root
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                testPreferences += prefix + name
                return baseContext.getSharedPreferences(prefix + name, mode)
            }
        }
        val database = Room.inMemoryDatabaseBuilder(context, VendanzaDatabase::class.java).build()
        val medications = RoomMedicationRepository(database.medications(), DatabaseBootstrap(isolatedContext, database))
        try {
            val previous = File(root, "fotos/legado.jpg").apply { parentFile!!.mkdirs(); writeText("imagem de teste") }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fotos", previous)
            val list = JSONArray().put(JSONObject().put("id", "legado").put("nome", "Exemplo").put("foto", uri.toString()))
            val source = isolatedContext.getSharedPreferences("vendanzacare_medicacao", 0)
            source.edit().putString("lista", list.toString()).commit()
            assertTrue(medications.list("outra_pessoa").isEmpty())
            val med = medications.list(GUEST_UID).single()
            assertEquals("legado", med.id)
            assertFalse(previous.exists())
            assertTrue(source.all.isEmpty())
            val newItem = File(root, "fotos/local_guest/legado.jpg")
            assertEquals("imagem de teste", newItem.readText())
            assertEquals(FileProvider.getUriForFile(context, "${context.packageName}.fotos", newItem).toString(), med.photo)
            LocalStoragePaths.migrate(isolatedContext)
            assertEquals(listOf(med), medications.list(GUEST_UID))
        } finally {
            database.close()
            testPreferences.forEach(context::deleteSharedPreferences)
            root.deleteRecursively()
        }
    }

    @Test fun isolatesMedicationDosesContactsQuestionsAndPhotos() = runBlocking {
        val a = UUID.randomUUID().toString()
        val b = UUID.randomUUID().toString()
        val med = Medication("teste", "Exemplo")
        val database = Room.inMemoryDatabaseBuilder(context, VendanzaDatabase::class.java).build()
        val bootstrap = DatabaseBootstrap(context, database)
        val medications = RoomMedicationRepository(database.medications(), bootstrap)
        val contacts = RoomContactRepository(database.contacts(), bootstrap)
        val doses = RoomDoseRepository(database.doses(), bootstrap)
        val preferences = SharedPreferencesRepository(context)
        medications.save(a, med)
        contacts.save(a, Contact("c", "Teste", "000"))
        preferences.saveSelectedQuestions(a, setOf("p"))
        doses.mark(a, CalendarUtils.day(), listOf("test@480"), true)
        val photo = PhotoStorage(a).newCapture(context)
        try {
            assertEquals(listOf(med), medications.list(a))
            assertTrue(medications.list(b).isEmpty())
            assertTrue(contacts.list(b).isEmpty())
            assertTrue(preferences.selectedQuestions(b).isEmpty())
            assertTrue(doses.takenDoses(b, CalendarUtils.day()).isEmpty())
            // Model the camera writing an actual image to the granted destination.
            val image = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            try {
                context.contentResolver.openOutputStream(photo)!!.use {
                    assertTrue(image.compress(Bitmap.CompressFormat.JPEG, 85, it))
                }
            } finally {
                image.recycle()
            }
            assertNull(PhotoStorage(b).thumbnail(context, photo.toString()))
            assertNull(PhotoStorage(b).confirm(context, photo.toString()))
            val savedPhoto = PhotoStorage(a).confirm(context, photo.toString())!!
            assertTrue(savedPhoto.contains("/fotos/$a/"))
            assertNull(PhotoStorage(b).confirm(context, savedPhoto))
            PhotoStorage(a).deleteOwned(context, savedPhoto)
        } finally {
            PhotoStorage(a).deleteOwned(context, photo.toString())
            database.close()
            for (uid in listOf(a, b)) {
                for (name in listOf("medicacao", "prefs", "contactos", "tomas", "bd"))
                    context.deleteSharedPreferences("vendanzacare_${name}_$uid")
            }
        }
    }

    @Test fun migratesDatabaseFromVersion1ToVersion2PreservingMedications() = runBlocking {
        val dbName = "migration-test-${UUID.randomUUID()}.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `medicamentos` (
                                `userId` TEXT NOT NULL,
                                `id` TEXT NOT NULL,
                                `nome` TEXT NOT NULL,
                                `dose` TEXT NOT NULL,
                                `horas` TEXT NOT NULL,
                                `nota` TEXT NOT NULL,
                                `foto` TEXT,
                                `principioAtivo` TEXT NOT NULL,
                                `dosagem` TEXT NOT NULL,
                                `forma` TEXT NOT NULL,
                                PRIMARY KEY(`userId`, `id`)
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `tomas` (
                                `userId` TEXT NOT NULL,
                                `dia` TEXT NOT NULL,
                                `chave` TEXT NOT NULL,
                                `idMedicamento` TEXT NOT NULL,
                                `hora` INTEGER NOT NULL,
                                `tomada` INTEGER NOT NULL,
                                PRIMARY KEY(`userId`, `dia`, `chave`)
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `contactos` (
                                `userId` TEXT NOT NULL,
                                `id` TEXT NOT NULL,
                                `nome` TEXT NOT NULL,
                                `numero` TEXT NOT NULL,
                                `ordem` INTEGER NOT NULL,
                                PRIMARY KEY(`userId`, `id`)
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO `medicamentos`
                            (`userId`, `id`, `nome`, `dose`, `horas`, `nota`, `foto`, `principioAtivo`, `dosagem`, `forma`)
                            VALUES ('local_guest', 'v1-med', 'Paracetamol', '1 comp', '480,1200', 'com água', NULL, 'paracetamol', '500 mg', 'comprimidos')
                            """.trimIndent(),
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.close()
        helper.close()

        val migrated = Room.databaseBuilder(context, VendanzaDatabase::class.java, dbName)
            .addMigrations(VendanzaDatabase.MIGRATION_1_2)
            .build()
        try {
            val existing = migrated.medications().findById(GUEST_UID, "v1-med")
            assertNotNull(existing)
            assertEquals("Paracetamol", existing!!.name)
            assertEquals("480,1200", existing.times)
            assertEquals("", existing.endDate)

            val repo = RoomMedicationRepository(migrated.medications(), {})
            val temporary = Medication("v2-abx", "Amoxicilina", times = listOf(480, 1200), endDate = "2026-12-31")
            repo.save(GUEST_UID, temporary)
            assertEquals("2026-12-31", repo.findById(GUEST_UID, "v2-abx")?.endDate)
        } finally {
            migrated.close()
            context.deleteDatabase(dbName)
        }
    }
}
