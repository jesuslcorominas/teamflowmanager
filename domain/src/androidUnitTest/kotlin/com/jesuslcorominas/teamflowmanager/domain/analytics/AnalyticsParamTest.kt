package com.jesuslcorominas.teamflowmanager.domain.analytics

import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class AnalyticsParamTest {
    @Test
    fun `analytics params do not declare keys for user-typed text`() {
        val declaredKeys =
            AnalyticsParam::class.java.declaredFields
                .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
                .map { it.get(null) as String }

        assertTrue("AnalyticsParam declares no keys: reflection found nothing", declaredKeys.isNotEmpty())
        val forbidden = declaredKeys.filter { it in FORBIDDEN_KEYS }
        assertTrue("Analytics must not carry user-typed text, found keys: $forbidden", forbidden.isEmpty())
    }

    private companion object {
        val FORBIDDEN_KEYS =
            setOf(
                "player_name",
                "club_name",
                "team_name",
                "invitation_code",
                "error_message",
                "first_name",
                "last_name",
                "jersey_name",
                "opponent",
                "location",
                "email",
            )
    }
}
