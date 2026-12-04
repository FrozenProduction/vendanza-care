package pt.upca.vendanzacare.lembretes

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import pt.upca.vendanzacare.dados.AcessoDireto
import pt.upca.vendanzacare.dominio.Calendario
import pt.upca.vendanzacare.dominio.Regras

/**
 * The two buttons on a dose notification. Not exported: only our own PendingIntents reach it.
 *
 * - **Já tomei** records the dose for its day and closes the notification. The home screen, if open, updates
 *   by itself: Room's `Flow` for today's doses emits as soon as the row is written.
 * - **Daqui a 10 min** closes it and rings the same dose again in 10 minutes.
 *
 * Neither opens the app: answering from the notification shade is the whole point.
 *
 * The database read is blocking on purpose. `onReceive` has a few milliseconds and a notification cannot own a
 * coroutine scope that outlives it, so this is the one path that uses [AcessoDireto] rather than the suspend
 * repositories.
 */
class TomaReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val uid = intent.getStringExtra(Lembretes.EXTRA_UID) ?: return
        if (uid != Lembretes.ativo(context)) return
        val id = intent.getStringExtra(Lembretes.EXTRA_ID) ?: return
        val hora = intent.getIntExtra(Lembretes.EXTRA_HORA, -1)
        if (AcessoDireto.medicamentos(context, uid).none { it.id == id && hora in it.horas }) return
        val dia = intent.getStringExtra(Lembretes.EXTRA_DIA) ?: Calendario.dia()

        when (intent.action) {
            ACAO_TOMEI -> runCatching {
                AcessoDireto.marcarToma(context, uid, dia, Regras.chaveToma(id, hora))
            }
            ACAO_ADIAR -> runCatching { Lembretes.adiar(context, intent, dia) }
            else -> return
        }
        Lembretes.fecharNotificacao(context, id, hora)
    }

    companion object {
        const val ACAO_TOMEI = "pt.upca.vendanzacare.TOMEI"
        const val ACAO_ADIAR = "pt.upca.vendanzacare.ADIAR"
    }
}
