package com.jesuslcorominas.teamflowmanager.viewmodel

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class MatchDateTimeConverterTest {
    private val madrid = TimeZone.of("Europe/Madrid")

    @Test
    fun `toInstantMillis interprets the time in the given zone in winter`() {
        // Given - 10/01/2026 as returned by the date picker (UTC midnight) and 18:00 local
        val dateMillis = Instant.parse("2026-01-10T00:00:00Z").toEpochMilliseconds()

        // When
        val result = MatchDateTimeConverter.toInstantMillis(dateMillis, hoursToMillis(18), madrid)

        // Then - Madrid is UTC+1 in winter
        assertEquals(Instant.parse("2026-01-10T17:00:00Z").toEpochMilliseconds(), result)
    }

    @Test
    fun `toInstantMillis interprets the time in the given zone in summer`() {
        // Given - 10/07/2026 18:00 local
        val dateMillis = Instant.parse("2026-07-10T00:00:00Z").toEpochMilliseconds()

        // When
        val result = MatchDateTimeConverter.toInstantMillis(dateMillis, hoursToMillis(18), madrid)

        // Then - Madrid is UTC+2 in summer
        assertEquals(Instant.parse("2026-07-10T16:00:00Z").toEpochMilliseconds(), result)
    }

    @Test
    fun `toInstantMillis keeps the local date for a time just after midnight`() {
        // Given - 10/01/2026 00:30 local, which is still 09/01 in UTC
        val dateMillis = Instant.parse("2026-01-10T00:00:00Z").toEpochMilliseconds()

        // When
        val result = MatchDateTimeConverter.toInstantMillis(dateMillis, 30 * 60 * 1000L, madrid)

        // Then
        assertEquals(Instant.parse("2026-01-09T23:30:00Z").toEpochMilliseconds(), result)
    }

    @Test
    fun `split returns the picker date and the local time of day`() {
        // Given - 2026-01-10T17:00Z, which is 18:00 in Madrid
        val instantMillis = Instant.parse("2026-01-10T17:00:00Z").toEpochMilliseconds()

        // When
        val (date, time) = MatchDateTimeConverter.split(instantMillis, madrid)

        // Then
        assertEquals(Instant.parse("2026-01-10T00:00:00Z").toEpochMilliseconds(), date)
        assertEquals(hoursToMillis(18), time)
    }

    @Test
    fun `split is the inverse of toInstantMillis`() {
        // Given - 09/01/2026 23:45 local
        val dateMillis = Instant.parse("2026-01-09T00:00:00Z").toEpochMilliseconds()
        val timeMillis = hoursToMillis(23) + 45 * 60 * 1000L

        // When
        val (date, time) =
            MatchDateTimeConverter.split(
                MatchDateTimeConverter.toInstantMillis(dateMillis, timeMillis, madrid),
                madrid,
            )

        // Then
        assertEquals(dateMillis, date)
        assertEquals(timeMillis, time)
    }

    private fun hoursToMillis(hours: Int): Long = hours * 60 * 60 * 1000L
}
