package pt.upca.vendanzacare.services.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import pt.upca.vendanzacare.domain.AlarmPolicy
import pt.upca.vendanzacare.repositories.MedicationRepository

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduler: AlarmReminderScheduler
    @Inject lateinit var medications: MedicationRepository

    override fun onReceive(context: Context, intent: Intent) = runOnIo { handle(intent) }

    private suspend fun handle(intent: Intent) {
        if (AlarmPolicy.handles(intent.action)) {
            val uid = scheduler.activeUid
            scheduler.reschedule(uid, medications.list(uid))
        }
    }
}
