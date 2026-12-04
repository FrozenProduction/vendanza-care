package pt.upca.vendanzacare.dados

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import pt.upca.vendanzacare.dados.bd.VendanzaDatabase
import pt.upca.vendanzacare.dados.repositorios.RoomContactoRepositorio
import pt.upca.vendanzacare.dados.repositorios.RoomMedicamentoRepositorio
import pt.upca.vendanzacare.dados.repositorios.RoomTomaRepositorio
import pt.upca.vendanzacare.dominio.Contacto
import pt.upca.vendanzacare.dominio.Medicamento

/**
 * Blocking facades over the Room repositories, for callers that cannot suspend.
 *
 * The receivers (`AlarmeReceiver`, `TomaReceiver`, `ArranqueReceiver`) run on the broadcast main thread and
 * must return in milliseconds; a notification cannot start a coroutine scope that outlives `onReceive` without
 * `goAsync()`. Rather than thread `goAsync` through three receivers, they use these functions, which block on
 * a database read that takes microseconds on a table holding a handful of rows.
 *
 * Everything on a screen goes through the `suspend`/`Flow` repositories instead — these exist only for the
 * broadcast path, and they say so.
 */
object AcessoDireto {

    /**
     * The medicine list, read synchronously. Only for receivers: on a screen this would be a jank source, and
     * on the main thread Room would throw rather than block.
     */
    fun medicamentos(context: Context, userId: String): List<Medicamento> = runBlocking(Dispatchers.IO) {
        val bd = VendanzaDatabase.obter(context)
        // first launch inside a broadcast: the old JSON has to be in Room before it can be read
        pt.upca.vendanzacare.dados.bd.MigracaoBd.migrar(context, userId, bd)
        RoomMedicamentoRepositorio(bd.medicamentos()).listar(userId)
    }

    fun contacto(context: Context, userId: String, id: String): Contacto? = runBlocking(Dispatchers.IO) {
        RoomContactoRepositorio(VendanzaDatabase.obter(context).contactos()).listar(userId)
            .firstOrNull { it.id == id }
    }

    fun contactos(context: Context, userId: String): List<Contacto> = runBlocking(Dispatchers.IO) {
        RoomContactoRepositorio(VendanzaDatabase.obter(context).contactos()).listar(userId)
    }

    /** Marks one dose taken from the notification action. Returns false when the write failed. */
    fun marcarToma(context: Context, userId: String, dia: String, chave: String): Boolean = runBlocking(Dispatchers.IO) {
        runCatching {
            RoomTomaRepositorio(VendanzaDatabase.obter(context).tomas()).marcar(userId, dia, listOf(chave), true)
        }.isSuccess
    }

    fun tomadas(context: Context, userId: String, dia: String): Set<String> = runBlocking(Dispatchers.IO) {
        RoomTomaRepositorio(VendanzaDatabase.obter(context).tomas()).tomadas(userId, dia)
    }
}
