package pt.upca.vendanzacare.services.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import pt.upca.vendanzacare.R
import pt.upca.vendanzacare.domain.AlarmPolicy
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.models.Medication
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.ReminderScheduler

@Singleton
class AlarmReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val auth: AuthRepository,
) : ReminderScheduler {

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL) != null) return

        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(
            CHANNEL,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.reminder_channel_description)
            enableVibration(true)
            setSound(sound, attributes)
        }
        manager.createNotificationChannel(channel)
    }

    val activeUid: String get() = auth.account.value.uid

    /** Replace daily alarms on edits. Snoozes survive edits only while the same dose still exists. */
    @Synchronized
    override fun reschedule(userId: String, medications: List<Medication>) {
        if (activeUid != userId) return
        createChannel(context)
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val changed = prefs.getString("uid", null) != userId
        val today = CalendarUtils.day()
        val activeMedications = medications.filter { MedicationRules.isActive(it, today) }
        val newRequests = mutableSetOf<String>()
        val snoozable = mutableSetOf<String>()
        for (m in activeMedications) for (time in m.times) {
            newRequests += requestId(userId, m.id, time).toString()
            snoozable += snoozeRequestId(userId, m.id, time).toString()
        }
        val snoozed = prefs.getStringSet("adiados", emptySet()).orEmpty()
        val retained = if (changed) emptySet() else snoozed.intersect(snoozable)
        val previousRequests = prefs.getStringSet(KEY, emptySet()).orEmpty()
        for (code in previousRequests + (snoozed - retained)) {
            val request = code.toIntOrNull() ?: continue
            val pending = pending(context, request, Intent(context, AlarmReceiver::class.java))
            manager.cancel(pending)
            pending.cancel()
        }
        if (changed) NotificationManagerCompat.from(context).cancelAll()
        prefs.edit().putString("uid", userId).putStringSet(KEY, newRequests).putStringSet("adiados", retained).apply()
        for (m in activeMedications) for (time in m.times) scheduleNext(context, userId, m.id, time)
    }

    private fun requestId(uid: String, id: String, time: Int) = "diario-$uid-$id-$time".hashCode()
    private fun snoozeRequestId(uid: String, id: String, time: Int) = "adiar-$uid-$id-$time".hashCode()

    fun scheduleNext(context: Context, uid: String, id: String, time: Int) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_UID, uid)
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_TIME, time)
        }
        schedule(context, AlarmPolicy.nextOccurrence(Calendar.getInstance(), time),
            pending(context, requestId(uid, id, time), intent))
    }

    @android.annotation.SuppressLint("ScheduleExactAlarm")
    private fun schedule(context: Context, triggerTime: Long, pending: PendingIntent) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        AlarmPolicy.schedule(Build.VERSION.SDK_INT,
            { Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms() },
            { manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pending) },
            { manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pending) })
    }

    fun notificationId(medicationId: String, time: Int): Int = "aviso-$medicationId-$time".hashCode()

    /** Dismiss the notification when the user marks a dose as taken in the app. */
    override fun dismissNotification(medicationId: String, time: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId(medicationId, time)) }
    }

    /** Cancels all scheduled daily and snoozed alarms and notifications for [userId]. */
    @Synchronized
    override fun cancelAll(userId: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString("uid", null) != userId) return
        val manager = context.getSystemService(AlarmManager::class.java)
        val previousRequests = prefs.getStringSet(KEY, emptySet()).orEmpty()
        val snoozed = prefs.getStringSet("adiados", emptySet()).orEmpty()
        for (code in previousRequests + snoozed) {
            val request = code.toIntOrNull() ?: continue
            val pending = pending(context, request, Intent(context, AlarmReceiver::class.java))
            manager?.cancel(pending)
            pending.cancel()
        }
        runCatching { NotificationManagerCompat.from(context).cancelAll() }
        prefs.edit().putStringSet(KEY, emptySet()).putStringSet("adiados", emptySet()).apply()
    }

    /** Keep the original [day] when snoozing. A separate request code lets repeated snoozes replace each other. */
    @Synchronized
    fun snooze(context: Context, original: Intent, day: String, minutes: Int = SNOOZE_MINUTES) {
        val uid = original.getStringExtra(EXTRA_UID) ?: return
        val id = original.getStringExtra(EXTRA_ID) ?: return
        val time = original.getIntExtra(EXTRA_TIME, -1)
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtras(original)
            action = null
            putExtra(EXTRA_DAY, day)
        }
        val code = snoozeRequestId(uid, id, time)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val snoozed = prefs.getStringSet("adiados", emptySet()).orEmpty() + code.toString()
        prefs.edit().putStringSet("adiados", snoozed).apply()
        schedule(context, System.currentTimeMillis() + minutes * 60_000L, pending(context, code, intent))
    }

    private fun pending(context: Context, code: Int, intent: Intent) =
        android.app.PendingIntent.getBroadcast(
            context,
            code,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        const val CHANNEL = "tomas"
        private const val PREFS = "vendanzacare_alarmes"
        private const val KEY = "pedidos"
        const val EXTRA_ID = "id"
        const val EXTRA_UID = "uid"
        const val EXTRA_TIME = "hora"
        const val EXTRA_DAY = "dia"
        private const val SNOOZE_MINUTES = 10
    }
}
