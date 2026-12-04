package pt.upca.vendanzacare.lembretes

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import pt.upca.vendanzacare.MainActivity
import pt.upca.vendanzacare.R
import pt.upca.vendanzacare.dados.AcessoDireto
import pt.upca.vendanzacare.dados.Fotos
import pt.upca.vendanzacare.dados.repositorios.SharedPreferencesRepositorio
import pt.upca.vendanzacare.dominio.Calendario
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.ui.minutoDoDia
import pt.upca.vendanzacare.ui.textosDe

/** Turns a dose alarm into a notification. Registered in the manifest, not exported. */
class AlarmeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val uid = intent.getStringExtra(Lembretes.EXTRA_UID) ?: return
        if (uid != Lembretes.ativo(context)) return
        val id = intent.getStringExtra(Lembretes.EXTRA_ID) ?: return
        val hora = intent.getIntExtra(Lembretes.EXTRA_HORA, -1)
        val med = AcessoDireto.medicamentos(context, uid).firstOrNull { it.id == id && hora in it.horas } ?: return
        val (nome, dose, nota) = Triple(med.nome, med.dose, med.nota)
        val t = textosDe(SharedPreferencesRepositorio(context).idioma(uid))

        // the day this dose belongs to: given on a snoozed alarm, otherwise today — or yesterday when a late
        // alarm crossed midnight
        val dia = intent.getStringExtra(Lembretes.EXTRA_DIA)
            ?: Calendario.dia(if (hora >= 0) Regras.diaDoAlarme(minutoDoDia(), hora) else 0)
        val jaTomada =
            runCatching { Regras.chaveToma(id, hora) in AcessoDireto.tomadas(context, uid, dia) }.getOrDefault(false)

        val detalhe = listOf(dose, nota)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { t.notificacaoTexto }

        val abrir = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        // The box photo, when there is one, as the notification's picture: recognising the box is faster than
        // reading its name, and for some people it is the only way. Looked up by id; old alarms (armed before
        // the id was added) have none and simply show no picture until they re-arm.
        val miniatura = Fotos(uid).miniatura(context, med.foto)

        val construtor = NotificationCompat.Builder(context, Lembretes.CANAL)
            // the brand's one-colour symbol (brand/mark/…-uma-cor-branco.png), the status-bar silhouette Android asks for
            .setLocalOnly(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setSmallIcon(R.drawable.ic_stat_marca)
            .setColor(COR_MARCA)
            .setLargeIcon(miniatura)
            .setContentTitle(t.tituloNotificacao(nome))
            .setContentText(if (hora >= 0) "${Regras.horaCurta(hora)} · $detalhe" else detalhe)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detalhe))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(abrir)

        // "Já tomei" first: it is the answer to the question the notification asks. Old alarms armed before
        // ids existed have no id and get no buttons — they still ring, and re-arm with ids right after.
        run {
            construtor
                .addAction(R.drawable.ic_stat_marca, t.jaTomei, acao(context, intent, TomaReceiver.ACAO_TOMEI, id, hora, dia))
                .addAction(R.drawable.ic_stat_marca, t.daquiA10, acao(context, intent, TomaReceiver.ACAO_ADIAR, id, hora, dia))
        }
        val notificacao = construtor.build()
        val numero = Lembretes.idNotificacao(id, hora)

        // Android 13+ needs POST_NOTIFICATIONS at runtime; before that it is granted at install. Checked here
        // rather than trusting the system to drop the notification: a receiver must never crash, and the check
        // is also what makes the intent explicit to a reader (and to lint).
        // marked taken already (in the app, ahead of time): nothing to ask, stay quiet
        if (!jaTomada && (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED)
        ) {
            runCatching { NotificationManagerCompat.from(context).notify(numero, notificacao) }
        }

        // Each alarm fires once. Re-arm from the stored list (not from this intent) so tomorrow's dose rings even
        // if the app is never opened, and a medicine deleted in the meantime is not brought back.
        if (!intent.hasExtra(Lembretes.EXTRA_DIA)) Lembretes.armar(context, uid, id, hora)
    }

    /** A button's broadcast to [TomaReceiver], carrying the dose and its day. One request code per dose and button. */
    private fun acao(context: Context, alarme: Intent, acao: String, id: String, hora: Int, dia: String): PendingIntent {
        val intent = Intent(context, TomaReceiver::class.java).apply {
            this.action = acao
            putExtras(alarme)
            putExtra(Lembretes.EXTRA_DIA, dia)
        }
        return PendingIntent.getBroadcast(
            context,
            "$acao-${alarme.getStringExtra(Lembretes.EXTRA_UID)}-$id-$hora".hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        /** Turquesa Cuidado, #00786B — tints the symbol and the app name in the notification shade. */
        const val COR_MARCA = 0xFF00786B.toInt()
    }
}
