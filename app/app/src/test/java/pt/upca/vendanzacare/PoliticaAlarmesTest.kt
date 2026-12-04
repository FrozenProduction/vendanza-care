package pt.upca.vendanzacare

import org.junit.Assert.*
import org.junit.Test
import pt.upca.vendanzacare.dominio.PoliticaAlarmes
import java.util.Calendar

class PoliticaAlarmesTest {
    @Test fun permissaoEFallback() {
        fun executar(api: Int, permitido: Boolean, revogado: Boolean = false): String {
            var modo = ""
            PoliticaAlarmes.programar(api, { check(api >= 31); permitido },
                { if (revogado) throw SecurityException(); modo = "exato" }, { modo = "aproximado" })
            return modo
        }
        assertEquals("exato", executar(24, false))
        assertEquals("exato", executar(31, true))
        assertEquals("aproximado", executar(31, false))
        assertEquals("aproximado", executar(37, true, true))
    }

    @Test fun eventosDoSistemaRearmamApenasOsEsperados() {
        var contagem = 0
        for (evento in listOf("BOOT_COMPLETED", "MY_PACKAGE_REPLACED", "TIME_SET", "TIMEZONE_CHANGED")) {
            val antes = contagem
            PoliticaAlarmes.aoEventoDeSistema("android.intent.action.$evento") { contagem++ }
            assertEquals(antes + 1, contagem)
        }
        PoliticaAlarmes.aoEventoDeSistema("android.intent.action.SCREEN_ON") { fail("Evento inesperado") }
        PoliticaAlarmes.aoEventoDeSistema(null) { fail("Evento sem ação") }

    }

    @Test fun avancaParaAmanhaDepoisDaHora() {
        val agora = Calendar.getInstance().apply { set(2026, 11, 3, 8, 0, 0); set(Calendar.MILLISECOND, 0) }
        val amanha = (agora.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        assertEquals(amanha.timeInMillis, PoliticaAlarmes.proximo(agora, 480))
        assertEquals(agora.timeInMillis + 60_000, PoliticaAlarmes.proximo(agora, 481))
    }
}
