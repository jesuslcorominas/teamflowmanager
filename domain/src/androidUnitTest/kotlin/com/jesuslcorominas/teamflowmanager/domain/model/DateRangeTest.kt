package com.jesuslcorominas.teamflowmanager.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DateRangeTest {
    @Test
    fun `both limits are inclusive`() {
        val range = DateRange(startMillis = 1000L, endMillis = 2000L)

        assertFalse(999L in range)
        assertTrue(1000L in range)
        assertTrue(2000L in range)
        assertFalse(2001L in range)
    }

    @Test
    fun `a range with a single limit is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { DateRange(startMillis = 1000L) }
        assertThrows(IllegalArgumentException::class.java) { DateRange(endMillis = 2000L) }
    }

    @Test
    fun `an unknown instant only belongs to the unbounded range`() {
        assertTrue(null in DateRange.ALL)
        assertFalse(null in DateRange(startMillis = 1000L, endMillis = 2000L))
    }
}
