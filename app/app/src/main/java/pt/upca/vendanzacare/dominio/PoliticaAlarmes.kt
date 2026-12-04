package pt.upca.vendanzacare.dominio

import java.util.Calendar

object PoliticaAlarmes {
    private val acoes = setOf("android.intent.action.BOOT_COMPLETED", "android.intent.action.MY_PACKAGE_REPLACED",
        "android.intent.action.TIME_SET", "android.intent.action.TIMEZONE_CHANGED",
        "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")

    fun aoEventoDeSistema(acao: String?, reagendar: () -> Unit) {
        if (acao in acoes) reagendar()
    }

    fun programar(api: Int, permitido: () -> Boolean, exato: () -> Unit, aproximado: () -> Unit) {
        try {
            if (api < 31 || permitido()) {
                exato()
                return
            }
        } catch (_: SecurityException) {
            // Access can be revoked between checking the permission and setting the alarm.
        }
        aproximado()
    }

    fun proximo(agora: Calendar, hora: Int): Long {
        require(hora in 0 until 1440)
        val proximo = (agora.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hora / 60)
            set(Calendar.MINUTE, hora % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!proximo.after(agora)) proximo.add(Calendar.DAY_OF_YEAR, 1)
        return proximo.timeInMillis
    }
}
