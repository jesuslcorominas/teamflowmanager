package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MatchDateTimeMigrationTest {
    private val madrid = TimeZone.of("Europe/Madrid")

    private fun millis(iso: String): Long = Instant.parse(iso).toEpochMilliseconds()

    @Test
    fun `legacy value is reinterpreted as wall-clock time in winter`() {
        // 18:00 wall-clock stored as 18:00Z; Madrid is UTC+1 in winter
        val result = resolveMatchDateTime(millis("2026-01-10T18:00:00Z"), false, madrid)

        assertEquals(millis("2026-01-10T17:00:00Z"), result)
    }

    @Test
    fun `legacy value is reinterpreted as wall-clock time in summer`() {
        // 18:00 wall-clock stored as 18:00Z; Madrid is UTC+2 in summer
        val result = resolveMatchDateTime(millis("2026-07-10T18:00:00Z"), false, madrid)

        assertEquals(millis("2026-07-10T16:00:00Z"), result)
    }

    @Test
    fun `legacy value late in the evening keeps its day`() {
        // 23:30 wall-clock must not move to the next day
        val result = resolveMatchDateTime(millis("2026-01-10T23:30:00Z"), false, madrid)

        assertEquals(millis("2026-01-10T22:30:00Z"), result)
    }

    @Test
    fun `value marked as instant is returned unchanged`() {
        val instant = millis("2026-01-10T17:00:00Z")

        assertEquals(instant, resolveMatchDateTime(instant, true, madrid))
    }

    @Test
    fun `null dateTime stays null`() {
        assertNull(resolveMatchDateTime(null, false, madrid))
    }
}
