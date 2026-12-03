package com.jesuslcorominas.teamflowmanager.ui.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

class DateFormatterTest {
    private lateinit var originalTimeZone: TimeZone

    @Before
    fun setUp() {
        originalTimeZone = TimeZone.getDefault()
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun `formatTime should show the instant in the default time zone`() {
        // Given - 2026-01-10T17:00Z with the device in Madrid (UTC+1 in winter)
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Madrid"))
        val instantMillis = 1768064400000L

        // When
        val result = DateFormatter.formatTime(instantMillis)

        // Then
        assertEquals("18:00", result)
    }

    @Test
    fun `formatDateTime should show the instant in the default time zone`() {
        // Given - 2026-07-10T16:00Z with the device in Madrid (UTC+2 in summer)
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Madrid"))
        val instantMillis = 1783699200000L

        // When
        val result = DateFormatter.formatDateTime(instantMillis)

        // Then
        assertEquals("10/07/2026 18:00", result)
    }

    @Test
    fun `formatTimeOfDay should format 00-00 correctly`() {
        // Given - 00:00 (midnight)
        val timeMillis = 0L

        // When
        val result = DateFormatter.formatTimeOfDay(timeMillis)

        // Then
        assertEquals("00:00", result)
    }

    @Test
    fun `formatTimeOfDay should format 01-00 correctly`() {
        // Given - 01:00 (1 hour = 3600000 milliseconds)
        val timeMillis = 1 * 60 * 60 * 1000L

        // When
        val result = DateFormatter.formatTimeOfDay(timeMillis)

        // Then
        assertEquals("01:00", result)
    }

    @Test
    fun `formatTimeOfDay should format 14-30 correctly`() {
        // Given - 14:30 (14 hours + 30 minutes)
        val timeMillis = (14 * 60 * 60 * 1000) + (30 * 60 * 1000)

        // When
        val result = DateFormatter.formatTimeOfDay(timeMillis.toLong())

        // Then
        assertEquals("14:30", result)
    }

    @Test
    fun `formatTimeOfDay should format 23-59 correctly`() {
        // Given - 23:59 (23 hours + 59 minutes)
        val timeMillis = (23 * 60 * 60 * 1000) + (59 * 60 * 1000)

        // When
        val result = DateFormatter.formatTimeOfDay(timeMillis.toLong())

        // Then
        assertEquals("23:59", result)
    }

    @Test
    fun `formatTimeOfDay should format 12-00 correctly`() {
        // Given - 12:00 (noon)
        val timeMillis = 12 * 60 * 60 * 1000L

        // When
        val result = DateFormatter.formatTimeOfDay(timeMillis)

        // Then
        assertEquals("12:00", result)
    }

    @Test
    fun `formatTimeOfDay should format 09-05 with leading zeros`() {
        // Given - 09:05
        val timeMillis = (9 * 60 * 60 * 1000) + (5 * 60 * 1000)

        // When
        val result = DateFormatter.formatTimeOfDay(timeMillis.toLong())

        // Then
        assertEquals("09:05", result)
    }
}
