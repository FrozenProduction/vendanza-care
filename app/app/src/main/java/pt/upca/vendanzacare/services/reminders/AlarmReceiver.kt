package pt.upca.vendanzacare.services.reminders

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
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import pt.upca.vendanzacare.MainActivity
import pt.upca.vendanzacare.R
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.PreferencesRepository
import pt.upca.vendanzacare.services.local.PhotoStorage
import pt.upca.vendanzacare.ui.util.stringsFor

/** Turns a dose alarm into a notification. Registered in the manifest, not exported. */
@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduler: AlarmReminderScheduler
    @Inject lateinit var medications: MedicationRepository
    @Inject lateinit var doses: DoseRepository
    @Inject lateinit var preferences: PreferencesRepository

    override fun onReceive(context: Context, intent: Intent) = runOnIo { handle(context, intent) }

    private suspend fun handle(context: Context, intent: Intent) {
        val uid = intent.getStringExtra(AlarmReminderScheduler.EXTRA_UID) ?: return
        if (uid != scheduler.activeUid) return
        val id = intent.getStringExtra(AlarmReminderScheduler.EXTRA_ID) ?: return
        val time = intent.getIntExtra(AlarmReminderScheduler.EXTRA_TIME, -1)
        val med = medications.list(uid).firstOrNull { it.id == id && time in it.times } ?: return
        // Auto-stop reminders once a temporary treatment has passed its inclusive end date.
        if (MedicationRules.isExpired(med, CalendarUtils.day())) return
        val (name, dose, note) = Triple(med.name, med.dose, med.note)
        val t = stringsFor(preferences.language(uid))

        // Snoozes carry the original day. A late daily alarm may belong to yesterday.
        val day = intent.getStringExtra(AlarmReminderScheduler.EXTRA_DAY)
            ?: CalendarUtils.day(if (time >= 0) MedicationRules.alarmDayOffset(CalendarUtils.minuteOfDay(), time) else 0)
        val alreadyTaken =
            runCatching { MedicationRules.doseKey(id, time) in doses.takenDoses(uid, day) }.getOrDefault(false)

        val detail = listOf(dose, note)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { t.notificationText }

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        // Use the current medication photo if a thumbnail is available.
        val thumbnail = PhotoStorage(uid).thumbnail(context, med.photo)

        val builder = NotificationCompat.Builder(context, AlarmReminderScheduler.CHANNEL)
            .setLocalOnly(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setSmallIcon(R.drawable.ic_stat_marca)
            .setColor(BRAND_COLOR)
            .setLargeIcon(thumbnail)
            .setContentTitle(t.notificationTitleFor(name))
            .setContentText(if (time >= 0) "${MedicationRules.formatTime(time)} · $detail" else detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)

        // Both actions refer to the same scheduled occurrence, even after midnight.
        run {
            builder
                .addAction(R.drawable.ic_stat_marca, t.markedTaken, action(context, intent, DoseActionReceiver.ACTION_TAKEN, id, time, day))
                .addAction(R.drawable.ic_stat_marca, t.inTenMinutes, action(context, intent, DoseActionReceiver.ACTION_SNOOZE, id, time, day))
        }
        val notification = builder.build()
        val number = scheduler.notificationId(id, time)

        // Recheck the active user and skip doses already taken. Android 13 and later require notification permission.
        if (uid != scheduler.activeUid) return
        if (!alreadyTaken && (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED)
        ) {
            runCatching { NotificationManagerCompat.from(context).notify(number, notification) }
        }

        // Only daily alarms schedule the next occurrence. Snoozes have a separate request code.
        if (!intent.hasExtra(AlarmReminderScheduler.EXTRA_DAY)) scheduler.scheduleNext(context, uid, id, time)
    }

    /** Creates a distinct pending intent for each action, user, medication and time. */
    private fun action(context: Context, alarm: Intent, action: String, id: String, time: Int, day: String): PendingIntent {
        val intent = Intent(context, DoseActionReceiver::class.java).apply {
            this.action = action
            putExtras(alarm)
            putExtra(AlarmReminderScheduler.EXTRA_DAY, day)
        }
        return PendingIntent.getBroadcast(
            context,
            "$action-${alarm.getStringExtra(AlarmReminderScheduler.EXTRA_UID)}-$id-$time".hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        /** Teal accent for the notification icon and app name. */
        const val BRAND_COLOR = 0xFF00786B.toInt()
    }
}
