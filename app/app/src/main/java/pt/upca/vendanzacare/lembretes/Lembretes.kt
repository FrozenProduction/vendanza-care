package pt.upca.vendanzacare.lembretes

import android.app.PendingIntent
import pt.upca.vendanzacare.dominio.PoliticaAlarmes
import pt.upca.vendanzacare.dados.auth.AuthRepository
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import pt.upca.vendanzacare.R
import pt.upca.vendanzacare.dominio.Medicamento
import java.util.Calendar

/**
 * Dose reminders, one alarm per (medicine, time).
 *
 * Each alarm fires once, so the chain is kept alive in three places (architecture.md §10):
 *  - when the app opens and after every edit;
 *  - in [AlarmeReceiver], for the next occurrence of the dose just delivered;
 *  - in [ArranqueReceiver], after reboot, update, or a clock / time-zone change.
 *
 */
object Lembretes {

    const val CANAL = "tomas"
    private const val PREFS = "vendanzacare_alarmes"
    private const val CHAVE = "pedidos"

    fun criarCanal(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val gestor = context.getSystemService(NotificationManager::class.java) ?: return
        if (gestor.getNotificationChannel(CANAL) != null) return

        val som = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val atributos = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val canal = NotificationChannel(
            CANAL,
            context.getString(R.string.canal_tomas),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.canal_tomas_descricao)
            enableVibration(true)
            setSound(som, atributos)
        }
        gestor.createNotificationChannel(canal)
    }

    fun ativo(context: Context) = AuthRepository.obter(context).conta.value.uid

    /** Replace daily alarms on edits. Snoozes survive edits only while the same dose still exists. */
    fun reagendar(context: Context, userId: String, medicamentos: List<Medicamento>) {
        if (ativo(context) != userId) return
        criarCanal(context)
        val gestor = context.getSystemService(AlarmManager::class.java) ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val mudou = prefs.getString("uid", null) != userId
        val novos = mutableSetOf<String>()
        val adiaveis = mutableSetOf<String>()
        for (m in medicamentos) for (hora in m.horas) {
            novos += pedidoId(userId, m.id, hora).toString()
            adiaveis += pedidoAdiado(userId, m.id, hora).toString()
        }
        val adiados = prefs.getStringSet("adiados", emptySet()).orEmpty()
        val manter = if (mudou) emptySet() else adiados.intersect(adiaveis)
        val antigos = prefs.getStringSet(CHAVE, emptySet()).orEmpty()
        for (codigo in antigos + (adiados - manter)) {
            val pedido = codigo.toIntOrNull() ?: continue
            val pendente = pendente(context, pedido, Intent(context, AlarmeReceiver::class.java))
            gestor.cancel(pendente)
            pendente.cancel()
        }
        if (mudou) NotificationManagerCompat.from(context).cancelAll()
        prefs.edit().putString("uid", userId).putStringSet(CHAVE, novos).putStringSet("adiados", manter).apply()
        for (m in medicamentos) for (hora in m.horas) armar(context, userId, m.id, hora)
    }

    private fun pedidoId(uid: String, id: String, hora: Int) = "diario-$uid-$id-$hora".hashCode()
    private fun pedidoAdiado(uid: String, id: String, hora: Int) = "adiar-$uid-$id-$hora".hashCode()

    fun armar(context: Context, uid: String, id: String, hora: Int) {
        val intent = Intent(context, AlarmeReceiver::class.java).apply {
            putExtra(EXTRA_UID, uid)
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_HORA, hora)
        }
        programar(context, PoliticaAlarmes.proximo(Calendar.getInstance(), hora),
            pendente(context, pedidoId(uid, id, hora), intent))
    }

    @android.annotation.SuppressLint("ScheduleExactAlarm")
    private fun programar(context: Context, quando: Long, pendente: PendingIntent) {
        val gestor = context.getSystemService(AlarmManager::class.java) ?: return
        PoliticaAlarmes.programar(Build.VERSION.SDK_INT,
            { Build.VERSION.SDK_INT < 31 || gestor.canScheduleExactAlarms() },
            { gestor.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pendente) },
            { gestor.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pendente) })
    }

    /** One notification per (medicine, time), so "Já tomei" closes exactly the one it was pressed on. */
    fun idNotificacao(idMedicamento: String, hora: Int): Int = "aviso-$idMedicamento-$hora".hashCode()

    /** Removes the dose notification if it is still on screen — marked taken in the app, nothing left to ask. */
    fun fecharNotificacao(context: Context, idMedicamento: String, hora: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(idNotificacao(idMedicamento, hora)) }
    }

    /**
     * "Daqui a 10 min": rings the same dose again later, for the same [dia]. Its own request code, so the
     * daily alarm for that dose is untouched, and re-snoozing just moves this one.
     */
    fun adiar(context: Context, original: Intent, dia: String, minutos: Int = ADIAR_MINUTOS) {
        val uid = original.getStringExtra(EXTRA_UID) ?: return
        val id = original.getStringExtra(EXTRA_ID) ?: return
        val hora = original.getIntExtra(EXTRA_HORA, -1)
        val intent = Intent(context, AlarmeReceiver::class.java).apply {
            putExtras(original)
            action = null
            putExtra(EXTRA_DIA, dia)
        }
        val codigo = pedidoAdiado(uid, id, hora)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val adiados = prefs.getStringSet("adiados", emptySet()).orEmpty() + codigo.toString()
        prefs.edit().putStringSet("adiados", adiados).apply()
        programar(context, System.currentTimeMillis() + minutos * 60_000L, pendente(context, codigo, intent))
    }

    private fun pendente(context: Context, codigo: Int, intent: Intent) =
        android.app.PendingIntent.getBroadcast(
            context,
            codigo,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )

    const val EXTRA_ID = "id"
    const val EXTRA_UID = "uid"
    const val EXTRA_HORA = "hora"
    /** Set only on a snoozed alarm: the day the dose belongs to, which may no longer be today. */
    const val EXTRA_DIA = "dia"
    const val ADIAR_MINUTOS = 10
}
