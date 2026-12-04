package pt.upca.vendanzacare.dominio

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Calendar helpers for the dose log, as pure functions.
 *
 * Days are ISO `yyyy-MM-dd` in the phone's own time zone (the same zone the alarms use), so they sort as text
 * and the 14-day window is a string comparison. Nothing here touches Android: the JVM tests exercise it.
 */
object Calendario {

    /** Today, or [deslocamento] days from it, as `yyyy-MM-dd`. */
    fun dia(deslocamento: Int = 0, agora: Long = System.currentTimeMillis()): String {
        val calendario = Calendar.getInstance().apply {
            timeInMillis = agora
            add(Calendar.DAY_OF_YEAR, deslocamento)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(calendario.time)
    }

    /** Minutes since midnight, in the phone's zone. `0`–`1439`. */
    fun minutoDoDia(agora: Long = System.currentTimeMillis()): Int {
        val calendario = Calendar.getInstance().apply { timeInMillis = agora }
        return calendario.get(Calendar.HOUR_OF_DAY) * 60 + calendario.get(Calendar.MINUTE)
    }

    /** A day key is only usable if it is a real ISO date; used before writing a dose row. */
    fun diaValido(dia: String): Boolean = dia.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))
}
