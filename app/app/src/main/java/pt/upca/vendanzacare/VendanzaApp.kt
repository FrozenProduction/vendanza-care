package pt.upca.vendanzacare

import android.app.Application
import android.util.Log
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import pt.upca.vendanzacare.repositories.AuthRepository
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.ReminderScheduler

/** Owns the application graph and keeps reminders in sync with the active user's medication list. */
@HiltAndroidApp
class VendanzaApp : Application() {
    @Inject lateinit var auth: AuthRepository
    @Inject lateinit var medications: MedicationRepository
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            auth.account.map { it.uid }.distinctUntilChanged().collectLatest { uid ->
                medications.observe(uid)
                    .catch { Log.e("VendanzaCare", "Could not read medications for reminders") }
                    .collect { scheduler.reschedule(uid, it) }
            }
        }
    }
}
