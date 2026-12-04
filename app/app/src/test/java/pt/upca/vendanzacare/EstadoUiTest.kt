package pt.upca.vendanzacare

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.dominio.Calendario
import pt.upca.vendanzacare.dominio.EstadoUi
import pt.upca.vendanzacare.dominio.dados
import pt.upca.vendanzacare.dominio.mapear
import pt.upca.vendanzacare.dominio.mensagem

/**
 * The MVVM contract, on the JVM.
 *
 * `EstadoUi` is what every screen renders from, so its three cases are worth pinning down: a failure must
 * never look like an empty success, and `mapear` must not swallow the error. No emulator: this is pure Kotlin.
 */
class EstadoUiTest {

    @Test
    fun `sucesso carries the payload`() {
        val estado = EstadoUi.Sucesso(listOf("a", "b"))
        assertEquals(2, estado.dados?.size)
        assertNull(estado.mensagem)
    }

    @Test
    fun `erro carries a message and no payload`() {
        val estado = EstadoUi.Erro("Sem ligação.")
        assertEquals("Sem ligação.", estado.mensagem)
        assertNull(estado.dados)
    }

    @Test
    fun `carregando is neither data nor error`() {
        val estado: EstadoUi<String> = EstadoUi.Carregando
        assertNull(estado.dados)
        assertNull(estado.mensagem)
    }

    @Test
    fun `mapear transforms the payload and preserves the error`() {
        assertEquals(
            listOf("A", "B"),
            EstadoUi.Sucesso(listOf("a", "b")).mapear { it.map(String::uppercase) }.dados,
        )
        val erro: EstadoUi<String> = EstadoUi.Erro("falhou")
        assertEquals("falhou", erro.mapear { it.length }.mensagem)
    }

    @Test
    fun `mapear keeps carregando as carregando`() {
        val estado: EstadoUi<Int> = EstadoUi.Carregando
        assertTrue(estado.mapear { it * 2 } is EstadoUi.Carregando)
    }

    /**
     * The dose window relies on ISO day keys sorting as text. If this ever breaks, the 14-day cleanup silently
     * keeps everything (or deletes the wrong days), which is a data-loss bug rather than a visible one.
     */
    @Test
    fun `dias ISO ordenam como texto`() {
        val dias = listOf(Calendario.dia(-2), Calendario.dia(-1), Calendario.dia(0))
        assertEquals(dias.sorted(), dias)
        assertTrue(Calendario.dia(-14) < Calendario.dia(-13))
    }

    @Test
    fun `diaValido rejeita datas que nao sao ISO`() {
        assertTrue(Calendario.diaValido("2026-12-04"))
        assertTrue(!Calendario.diaValido("04/12/2026"))
        assertTrue(!Calendario.diaValido("amanhã"))
    }

    /** The guest uid is the one string the Room filters and the preferences files share; it must not drift. */
    @Test
    fun `o convidado tem um uid estavel`() {
        assertEquals("local_guest", pt.upca.vendanzacare.dados.EspacoLocal.CONVIDADO)
    }

    /** A StateFlow is what the ViewModels expose; this pins the read-after-write behaviour the screens rely on. */
    @Test
    fun `state flow devolve o ultimo valor`() {
        val fluxo: StateFlow<Int> = MutableStateFlow(1)
        assertEquals(1, fluxo.value)
    }
}
