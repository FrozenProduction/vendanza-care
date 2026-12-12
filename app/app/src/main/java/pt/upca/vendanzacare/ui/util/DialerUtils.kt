package pt.upca.vendanzacare.ui.util

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Opens the system dialer with [number] filled in. The user confirms the call. */
fun openDialer(context: Context, number: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$number".toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
