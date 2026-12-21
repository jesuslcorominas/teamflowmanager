package com.jesuslcorominas.teamflowmanager.viewmodel

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class AnalysisPeriodTest {
    private val madrid = TimeZone.of("Europe/Madrid")
    private val newYork = TimeZone.of("America/New_York")

    @Test
    fun `all is unbounded`() {
        assertEquals(DateRange.ALL, AnalysisPeriod.All.toDateRange(millis("2026-12-21T12:00:00Z"), madrid))
    }

    @Test
    fun `last month goes from the same day of the previous month to the end of today`() {
        val range = AnalysisPeriod.LastMonth.toDateRange(millis("2026-12-21T12:00:00Z"), madrid)

        assertEquals(DateRange(millis("2026-11-20T23:00:00Z"), millis("2026-12-21T22:59:59.999Z")), range)
    }

    @Test
    fun `today is the local day and not the UTC one`() {
        val range = AnalysisPeriod.LastMonth.toDateRange(millis("2026-12-21T23:30:00Z"), madrid)

        assertEquals(DateRange(millis("2026-11-21T23:00:00Z"), millis("2026-12-22T22:59:59.999Z")), range)
    }

    @Test
    fun `last month falls back to the last day of a shorter month`() {
        val range = AnalysisPeriod.LastMonth.toDateRange(millis("2027-03-31T10:00:00Z"), madrid)

        assertEquals(millis("2027-02-27T23:00:00Z"), range.startMillis)
    }

    @Test
    fun `last three months cross a daylight saving change`() {
        val range = AnalysisPeriod.LastThreeMonths.toDateRange(millis("2026-12-21T12:00:00Z"), madrid)

        assertEquals(DateRange(millis("2026-09-20T22:00:00Z"), millis("2026-12-21T22:59:59.999Z")), range)
    }

    @Test
    fun `a custom day lasts 25 hours when the clock goes back`() {
        val range = custom("2026-10-25", "2026-10-25").toDateRange(0L, madrid)

        assertEquals(DateRange(millis("2026-10-24T22:00:00Z"), millis("2026-10-25T22:59:59.999Z")), range)
    }

    @Test
    fun `picker dates keep their day west of UTC`() {
        val range = custom("2026-12-01", "2026-12-21").toDateRange(0L, newYork)

        assertEquals(DateRange(millis("2026-12-01T05:00:00Z"), millis("2026-12-22T04:59:59.999Z")), range)
    }

    @Test
    fun `picker dates keep their day in UTC`() {
        val range = custom("2026-12-01", "2026-12-21").toDateRange(0L, TimeZone.UTC)

        assertEquals(DateRange(millis("2026-12-01T00:00:00Z"), millis("2026-12-21T23:59:59.999Z")), range)
    }

    private fun custom(
        startDate: String,
        endDate: String,
    ) = AnalysisPeriod.Custom(millis("${startDate}T00:00:00Z"), millis("${endDate}T00:00:00Z"))

    private fun millis(instant: String) = Instant.parse(instant).toEpochMilliseconds()
}
