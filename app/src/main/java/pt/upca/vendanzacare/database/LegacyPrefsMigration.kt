package pt.upca.vendanzacare.database

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.services.local.LocalStoragePaths

object LegacyPrefsMigration {

    private const val MEDICATION = "vendanzacare_medicacao"
    private const val CONTACTS = "vendanzacare_contactos"
    private const val DOSES = "vendanzacare_tomas"
    private const val MARKER = "vendanzacare_bd"

    suspend fun migrate(context: Context, userId: String, database: VendanzaDatabase) = withContext(Dispatchers.IO) {
        val state = context.getSharedPreferences("${MARKER}_$userId", Context.MODE_PRIVATE)
        if (state.getBoolean(COMPLETE_KEY, false)) return@withContext

        migrateMedications(context, userId, database)
        migrateContacts(context, userId, database)
        migrateDoses(context, userId, database)
        check(state.edit().putBoolean(COMPLETE_KEY, true).commit())
    }

    private suspend fun migrateMedications(
        context: Context,
        userId: String,
        database: VendanzaDatabase,
    ) {
        val legacy = prefs(context, MEDICATION, userId)
        val raw = legacy.getString(LIST_KEY, null) ?: return
        val entities = run {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                val times = o.optJSONArray("horas")
                MedicationEntity(
                    userId = userId,
                    id = id,
                    name = o.optString("nome"),
                    dose = o.optString("dose"),
                    times = if (times == null) {
                        ""
                    } else {
                        schedule((0 until times.length()).map { times.opt(it) })
                    },
                    note = o.optString("nota"),
                    photo = o.optString("foto").ifBlank { null },
                    activeIngredient = o.optString("principioAtivo"),
                    strength = o.optString("dosagem"),
                    form = o.optString("forma"),
                )
            }
        }

        // Clear the source only after all upserts succeed so an interrupted import can be retried.
        for (e in entities) database.medications().save(e)
        check(legacy.edit().remove(LIST_KEY).commit())
    }

    internal fun schedule(values: List<*>): String {
        val numbers = values.mapNotNull { value -> value as? Number ?: (value as? String)?.toIntOrNull() }
        return MedicationRules.validMinutes(numbers).joinToString(",")
    }

    private suspend fun migrateContacts(context: Context, userId: String, database: VendanzaDatabase) {
        val legacy = prefs(context, CONTACTS, userId)
        val raw = legacy.getString(LIST_KEY, null) ?: return
        val entities = run {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                ContactEntity(
                    userId = userId,
                    id = id,
                    name = o.optString("nome"),
                    number = o.optString("numero"),
                    position = i.toLong(),
                )
            }
        }
        for (e in entities) database.contacts().save(e)
        check(legacy.edit().remove(LIST_KEY).commit())
    }

    private suspend fun migrateDoses(context: Context, userId: String, database: VendanzaDatabase) {
        val legacy = prefs(context, DOSES, userId)
        // Import only day keys. The completion marker lives in separate preferences.
        for (day in legacy.all.keys) {
            if (!day.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) continue
            val keys = legacy.getStringSet(day, emptySet()).orEmpty()
            for (key in keys) {
                val separator = key.lastIndexOf('@')
                if (separator <= 0) continue
                val time = key.substring(separator + 1).toIntOrNull() ?: continue
                if (time !in 0 until MedicationRules.MINUTES_PER_DAY) continue
                database.doses().mark(
                    DoseEntity(
                        userId = userId,
                        day = day,
                        key = key,
                        medicationId = key.substring(0, separator),
                        time = time,
                    ),
                )
            }
            check(legacy.edit().remove(day).commit())
        }
    }

    /** [LocalStoragePaths] assigns unscoped legacy data to the guest before opening the user's preferences. */
    private fun prefs(context: Context, file: String, userId: String) =
        LocalStoragePaths.preferences(context, file, userId)

    private const val COMPLETE_KEY = "concluida"
    private const val LIST_KEY = "lista"

}
