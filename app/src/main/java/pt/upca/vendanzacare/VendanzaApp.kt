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
import pt.upca.vendanzacare.repositories.CloudSyncCoordinator
import pt.upca.vendanzacare.repositories.MedicationRepository
import pt.upca.vendanzacare.repositories.ReminderScheduler

/** Owns the application graph, cloud sync streams and dose reminder scheduling for the active user. */
@HiltAndroidApp
class VendanzaApp : Application() {
    @Inject lateinit var auth: AuthRepository
    @Inject lateinit var medications: MedicationRepository
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var sync: CloudSyncCoordinator

    override fun onCreate() {
        super.onCreate()
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        appScope.launch {
            auth.account.map { it.uid }.distinctUntilChanged().collectLatest { uid ->
                medications.observe(uid)
                    .catch { Log.e("VendanzaCare", "Could not read medications for reminders") }
                    .collect { list ->
                        runCatching { scheduler.reschedule(uid, list) }
                            .onFailure { Log.e("VendanzaCare", "Could not reschedule medication reminders") }
                    }
            }
        }
        appScope.launch {
            auth.account.map { it.uid }.distinctUntilChanged().collectLatest { uid ->
                sync.syncUser(uid)
            }
        }
    }
}
