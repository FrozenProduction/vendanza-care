package pt.upca.vendanzacare.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import pt.upca.vendanzacare.database.DatabaseBootstrap
import pt.upca.vendanzacare.database.MedicationDao
import pt.upca.vendanzacare.database.MedicationEntity
import pt.upca.vendanzacare.models.Medication

class RoomMedicationRepository(
    private val dao: MedicationDao,
    private val bootstrap: DatabaseBootstrap,
) : MedicationRepository {

    override fun observe(userId: String): Flow<List<Medication>> = flow {
        bootstrap.ensureMigrated(userId)
        emitAll(dao.observe(userId).map { list -> list.map(::toModel) })
    }

    override suspend fun list(userId: String): List<Medication> {
        bootstrap.ensureMigrated(userId)
        return dao.list(userId).map(::toModel)
    }

    override suspend fun findById(userId: String, id: String): Medication? {
        bootstrap.ensureMigrated(userId)
        return dao.findById(userId, id)?.let(::toModel)
    }

    override suspend fun save(userId: String, medication: Medication) {
        bootstrap.ensureMigrated(userId)
        dao.save(toEntity(userId, medication))
    }

    override suspend fun delete(userId: String, id: String) {
        bootstrap.ensureMigrated(userId)
        dao.delete(userId, id)
    }

    private fun toModel(e: MedicationEntity) = Medication(
        id = e.id,
        name = e.name,
        dose = e.dose,
        times = e.times.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct().sorted(),
        note = e.note,
        photo = e.photo,
        activeIngredient = e.activeIngredient,
        strength = e.strength,
        form = e.form,
    )

    private fun toEntity(userId: String, m: Medication) = MedicationEntity(
        userId = userId,
        id = m.id,
        name = m.name,
        dose = m.dose,
        times = m.times.distinct().sorted().joinToString(","),
        note = m.note,
        photo = m.photo,
        activeIngredient = m.activeIngredient,
        strength = m.strength,
        form = m.form,
    )
}
