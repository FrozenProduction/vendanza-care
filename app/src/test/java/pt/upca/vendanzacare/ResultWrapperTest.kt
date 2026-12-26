package pt.upca.vendanzacare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.UiError
import pt.upca.vendanzacare.repositories.ResultWrapper

class ResultWrapperTest {
    @Test fun successCarriesItsPayload() {
        assertEquals(listOf("a", "b"), ResultWrapper.Success(listOf("a", "b")).data)
    }

    @Test fun failureCarriesATypedReason() {
        assertEquals(UiError.OFFLINE, ResultWrapper.Error(UiError.OFFLINE).reason)
    }

    @Test fun loadingCanRepresentAnyPayload() {
        val state: ResultWrapper<String> = ResultWrapper.Loading
        assertEquals(ResultWrapper.Loading, state)
    }

    @Test fun isoDayKeysSortChronologically() {
        val days = listOf(CalendarUtils.day(-2), CalendarUtils.day(-1), CalendarUtils.day())
        assertEquals(days.sorted(), days)
        assertTrue(CalendarUtils.isValidDay("2026-12-04"))
        assertTrue(!CalendarUtils.isValidDay("04/12/2026"))
    }

    @Test fun guestUidIsStable() {
        assertEquals("local_guest", Account().uid)
    }
}
