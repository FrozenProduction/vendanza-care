package pt.upca.vendanzacare.services.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.MedicationRules
import pt.upca.vendanzacare.repositories.DoseRepository
import pt.upca.vendanzacare.repositories.MedicationRepository

@AndroidEntryPoint
class DoseActionReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduler: AlarmReminderScheduler
    @Inject lateinit var medications: MedicationRepository
    @Inject lateinit var doses: DoseRepository

    override fun onReceive(context: Context, intent: Intent) = runOnIo { handle(context, intent) }

    private suspend fun handle(context: Context, intent: Intent) {
        val uid = intent.getStringExtra(AlarmReminderScheduler.EXTRA_UID) ?: return
        if (uid != scheduler.activeUid) return
        val id = intent.getStringExtra(AlarmReminderScheduler.EXTRA_ID) ?: return
        val time = intent.getIntExtra(AlarmReminderScheduler.EXTRA_TIME, -1)
        if (medications.list(uid).none { it.id == id && time in it.times }) return
        val day = intent.getStringExtra(AlarmReminderScheduler.EXTRA_DAY) ?: CalendarUtils.day()

        if (uid != scheduler.activeUid) return
        when (intent.action) {
            ACTION_TAKEN -> runCatching {
                doses.mark(uid, day, listOf(MedicationRules.doseKey(id, time)), true)
            }
            ACTION_SNOOZE -> runCatching { scheduler.snooze(context, intent, day) }
            else -> return
        }
        scheduler.dismissNotification(id, time)
    }

    companion object {
        const val ACTION_TAKEN = "pt.upca.vendanzacare.TOMEI"
        const val ACTION_SNOOZE = "pt.upca.vendanzacare.ADIAR"
    }
}
