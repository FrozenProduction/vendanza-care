package pt.upca.vendanzacare.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.util.Calendar
import kotlinx.coroutines.delay

@Composable
fun currentMinute(): Int {
    var minute by remember { mutableStateOf(minuteOfDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            minute = minuteOfDay()
        }
    }
    return minute
}

fun minuteOfDay(): Int {
    val now = Calendar.getInstance()
    return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
}
