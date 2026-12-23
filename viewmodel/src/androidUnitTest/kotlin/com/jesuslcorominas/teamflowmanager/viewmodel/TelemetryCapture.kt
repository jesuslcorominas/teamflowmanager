package com.jesuslcorominas.teamflowmanager.viewmodel

import com.jesuslcorominas.teamflowmanager.domain.analytics.AnalyticsTracker
import com.jesuslcorominas.teamflowmanager.domain.analytics.CrashReporter
import io.mockk.verify
import org.junit.Assert.assertTrue

/**
 * Test helpers to check that user-typed text never reaches analytics events or crash logs.
 *
 * They read every call made on the mocks, so a sentinel that leaks through any event parameter or any
 * log message is caught, not only one under a specific key.
 */
internal object TelemetryCapture {
    fun eventParams(analyticsTracker: AnalyticsTracker): List<Map<String, Any>> {
        val params = mutableListOf<Map<String, Any>>()
        verify(atLeast = 0) { analyticsTracker.logEvent(any(), capture(params)) }
        return params
    }

    fun logMessages(crashReporter: CrashReporter): List<String> {
        val messages = mutableListOf<String>()
        verify(atLeast = 0) { crashReporter.log(capture(messages)) }
        return messages
    }

    /** Fails if any event parameter value or crash log message contains one of [sentinels]. */
    fun assertNoSentinelSent(
        analyticsTracker: AnalyticsTracker,
        crashReporter: CrashReporter?,
        vararg sentinels: String,
    ) {
        val sent =
            eventParams(analyticsTracker).flatMap { params -> params.values.map { it.toString() } } +
                (crashReporter?.let { logMessages(it) } ?: emptyList())
        sentinels.forEach { sentinel ->
            assertTrue(
                "\"$sentinel\" was sent to analytics or crash logs: $sent",
                sent.none { it.contains(sentinel) },
            )
        }
    }
}
