package pt.upca.vendanzacare.services.reminders

import android.content.BroadcastReceiver
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Run broadcast work on the IO dispatcher and always finish the pending result from goAsync(). */
internal fun BroadcastReceiver.runOnIo(work: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            work()
        } catch (failure: Exception) {
            Log.e("VendanzaCare", "Reminder broadcast could not be completed")
        } finally {
            pending.finish()
        }
    }
}
