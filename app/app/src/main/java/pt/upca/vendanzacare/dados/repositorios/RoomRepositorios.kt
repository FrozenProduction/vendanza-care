package pt.upca.vendanzacare.dados.repositorios

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import pt.upca.vendanzacare.dados.bd.ArranqueDados
import pt.upca.vendanzacare.dados.bd.ContactoDao
import pt.upca.vendanzacare.dados.bd.ContactoEntity
import pt.upca.vendanzacare.dados.bd.MedicamentoDao
import pt.upca.vendanzacare.dados.bd.MedicamentoEntity
import pt.upca.vendanzacare.dados.bd.TomaDao
import pt.upca.vendanzacare.dados.bd.TomaEntity
import pt.upca.vendanzacare.dominio.Calendario
import pt.upca.vendanzacare.dominio.Contacto
import pt.upca.vendanzacare.dominio.Medicamento
import pt.upca.vendanzacare.dominio.repositorios.ContactoRepositorio
import pt.upca.vendanzacare.dominio.repositorios.MedicamentoRepositorio
import pt.upca.vendanzacare.dominio.repositorios.TomaRepositorio

/**
 * Room-backed [MedicamentoRepositorio].
 *
 * The entity/domain conversion lives here and nowhere else: nothing above `dados/` knows a table or a column
 * name, and nothing below it knows a screen exists. Hilt builds this with the DAO; the DAO's own `userId`
 * filter is what enforces per-person isolation.
 */
class RoomMedicamentoRepositorio(
    private val dao: MedicamentoDao,
    private val arranque: ArranqueDados? = null,
) : MedicamentoRepositorio {

    override fun observar(userId: String): Flow<List<Medicamento>> = flow {
        runCatching { arranque?.garantirMigracao(userId) }
        emitAll(dao.observar(userId).map { lista -> lista.map(::paraDominio) })
    }

    override suspend fun listar(userId: String): List<Medicamento> = dao.listar(userId).map(::paraDominio)

    override suspend fun porId(userId: String, id: String): Medicamento? =
        dao.porId(userId, id)?.let(::paraDominio)

    override suspend fun guardar(userId: String, medicamento: Medicamento) =
        dao.guardar(paraEntidade(userId, medicamento))

    override suspend fun apagar(userId: String, id: String) = dao.apagar(userId, id)

    private fun paraDominio(e: MedicamentoEntity) = Medicamento(
        id = e.id,
        nome = e.nome,
        dose = e.dose,
        horas = e.horas.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct().sorted(),
        nota = e.nota,
        foto = e.foto,
        principioAtivo = e.principioAtivo,
        dosagem = e.dosagem,
        forma = e.forma,
    )

    private fun paraEntidade(userId: String, m: Medicamento) = MedicamentoEntity(
        userId = userId,
        id = m.id,
        nome = m.nome,
        dose = m.dose,
        horas = m.horas.distinct().sorted().joinToString(","),
        nota = m.nota,
        foto = m.foto,
        principioAtivo = m.principioAtivo,
        dosagem = m.dosagem,
        forma = m.forma,
    )
}

/** Room-backed [TomaRepositorio]. The 14-day window is enforced here, once, on every write. */
class RoomTomaRepositorio(
    private val dao: TomaDao,
    private val arranque: ArranqueDados? = null,
) : TomaRepositorio {

    override fun observar(userId: String, dia: String): Flow<Set<String>> = flow {
        runCatching { arranque?.garantirMigracao(userId) }
        emitAll(dao.observar(userId, dia).map { it.toSet() })
    }

    override suspend fun tomadas(userId: String, dia: String): Set<String> = dao.tomadas(userId, dia).toSet()

    override suspend fun marcar(userId: String, dia: String, chaves: Collection<String>, tomada: Boolean) {
        require(dia.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) { "dia fora do formato ISO" }
        for (chave in chaves) {
            val separador = chave.lastIndexOf('@')
            if (separador <= 0) continue
            val hora = chave.substring(separador + 1).toIntOrNull() ?: continue
            if (tomada) {
                dao.marcar(
                    TomaEntity(
                        userId = userId,
                        dia = dia,
                        chave = chave,
                        idMedicamento = chave.substring(0, separador),
                        hora = hora,
                    ),
                )
            } else {
                dao.desmarcar(userId, dia, listOf(chave))
            }
        }
        limparAntigos(userId, Calendario.dia(-DIAS_GUARDADOS))
    }

    override suspend fun limparAntigos(userId: String, corte: String) = dao.limparAntes(userId, corte)

    private companion object {
        const val DIAS_GUARDADOS = 14
    }
}

/** Room-backed [ContactoRepositorio]. New contacts get the next [ContactoEntity.ordem]. */
class RoomContactoRepositorio(
    private val dao: ContactoDao,
    private val arranque: ArranqueDados? = null,
) : ContactoRepositorio {

    override fun observar(userId: String): Flow<List<Contacto>> = flow {
        runCatching { arranque?.garantirMigracao(userId) }
        emitAll(dao.observar(userId).map { lista -> lista.map(::paraDominio) })
    }

    override suspend fun listar(userId: String): List<Contacto> = dao.listar(userId).map(::paraDominio)

    override suspend fun guardar(userId: String, contacto: Contacto) {
        val existente = dao.listar(userId).firstOrNull { it.id == contacto.id }
        dao.guardar(
            ContactoEntity(
                userId = userId,
                id = contacto.id,
                nome = contacto.nome,
                numero = contacto.numero,
                // an edit keeps its place; a new contact goes to the end
                ordem = existente?.ordem ?: (dao.ultimaOrdem(userId) + 1),
            ),
        )
    }

    override suspend fun apagar(userId: String, id: String) = dao.apagar(userId, id)

    private fun paraDominio(e: ContactoEntity) = Contacto(id = e.id, nome = e.nome, numero = e.numero)
}
