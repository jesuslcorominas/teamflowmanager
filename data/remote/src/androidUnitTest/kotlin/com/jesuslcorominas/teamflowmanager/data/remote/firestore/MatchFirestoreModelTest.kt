package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import com.google.firebase.firestore.PropertyName
import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.MatchPeriod
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchFirestoreModelTest {
    private val madrid = TimeZone.of("Europe/Madrid")

    private fun millis(iso: String): Long = Instant.parse(iso).toEpochMilliseconds()

    @Test
    fun `toDomain converts a legacy dateTime without marker to the local instant`() {
        // Document written before #510: 18:00 wall-clock stored as 18:00Z, no marker
        val model = MatchFirestoreModel(dateTime = millis("2026-01-10T18:00:00Z"))

        val match = model.toDomain(madrid)

        assertEquals(millis("2026-01-10T17:00:00Z"), match.dateTime)
    }

    @Test
    fun `toDomain converts a legacy dateTime in summer time`() {
        val model = MatchFirestoreModel(dateTime = millis("2026-07-10T18:00:00Z"))

        val match = model.toDomain(madrid)

        assertEquals(millis("2026-07-10T16:00:00Z"), match.dateTime)
    }

    @Test
    fun `toDomain keeps a dateTime marked as instant`() {
        val model = MatchFirestoreModel(dateTime = millis("2026-01-10T17:00:00Z"), dateTimeIsInstant = true)

        val match = model.toDomain(madrid)

        assertEquals(millis("2026-01-10T17:00:00Z"), match.dateTime)
    }

    @Test
    fun `toFirestoreModel always writes the instant marker and round-trips`() {
        val match =
            Match(
                id = "1",
                teamName = "Team",
                opponent = "Rival",
                location = "Pitch",
                dateTime = millis("2026-01-10T17:00:00Z"),
                periodType = PeriodType.HALF_TIME,
            )

        val model = match.toFirestoreModel()

        assertTrue(model.dateTimeIsInstant)
        assertEquals(match.dateTime, model.toDomain(madrid).dateTime)
    }

    /**
     * Sentinel test for [MatchPeriod.toPeriodUpdateMap].
     *
     * This test exists because [toPeriodUpdateMap] writes the period data to Firestore using
     * string literals as field names. A typo in a literal (e.g. "startTimeMilis") or a rename
     * of a field in [MatchPeriodFirestoreModel] without a matching change in the map produces a
     * silent divergence: the partial update would write to an unknown Firestore field, and the
     * full model's field would keep its old value. The suite would remain green because no
     * production test asserted on these key names.
     *
     * The expected key set is derived by naming the properties of [MatchPeriodFirestoreModel]
     * explicitly here. If any property is renamed in that model (or a new one is added), the
     * set must be updated — which is exactly the kind of oversight this test catches.
     */
    @Test
    fun `toPeriodUpdateMap keys match MatchPeriodFirestoreModel field names`() {
        val period = MatchPeriod(
            periodNumber = 1,
            periodDuration = 1500000L,
            startTimeMillis = 1000L,
            endTimeMillis = 2000L,
        )

        val map = period.toPeriodUpdateMap()

        // The expected key set must equal the property names of MatchPeriodFirestoreModel:
        // periodNumber, periodDuration, startTimeMillis, endTimeMillis.
        // A rename or typo in toPeriodUpdateMap will cause exactly one of these assertions to fail.
        val expectedKeys = setOf(
            "periodNumber",
            "periodDuration",
            "startTimeMillis",
            "endTimeMillis",
        )
        assertEquals("map keys must match MatchPeriodFirestoreModel field names", expectedKeys, map.keys)
    }

    // isHome mapping tests (AC-6 of spec #561)

    @Test
    fun `toDomain maps isHome to true when no-arg constructor is used`() {
        val model = MatchFirestoreModel()

        val match = model.toDomain(madrid)

        assertTrue(match.isHome)
    }

    @Test
    fun `toDomain maps isHome to true when model is built without explicit isHome`() {
        // Simulates a legacy Firestore document that lacks the isHome field:
        // the field defaults to true in MatchFirestoreModel.
        val model = MatchFirestoreModel(teamName = "Team", opponent = "Rival", location = "Pitch")

        val match = model.toDomain(madrid)

        assertTrue(match.isHome)
    }

    @Test
    fun `toDomain maps isHome to false when model has isHome false`() {
        val model = MatchFirestoreModel(isHome = false)

        val match = model.toDomain(madrid)

        assertEquals(false, match.isHome)
    }

    @Test
    fun `toFirestoreModel preserves isHome false from Match`() {
        val match = Match(
            id = "1",
            teamName = "Team",
            opponent = "Rival",
            location = "Pitch",
            dateTime = millis("2026-01-10T17:00:00Z"),
            periodType = PeriodType.HALF_TIME,
            isHome = false,
        )

        val model = match.toFirestoreModel()

        assertEquals(false, model.isHome)
    }

    /**
     * Verifies that the getter of [MatchFirestoreModel.isHome] carries
     * `@PropertyName("isHome")` so the Firebase SDK writes the Firestore field
     * as "isHome" rather than "home" (Java bean convention strips the "is" prefix
     * from boolean getters). If this annotation is ever removed or renamed, the
     * field name will silently change in Firestore.
     */
    @Test
    fun `isHome getter is annotated with PropertyName isHome`() {
        val getter = MatchFirestoreModel::class.java.getDeclaredMethod("isHome")

        val annotation = getter.getAnnotation(PropertyName::class.java)

        assertNotNull("@PropertyName annotation must be present on the isHome getter", annotation)
        assertEquals("isHome", annotation!!.value)
    }

    @Test
    fun `isHome setter is annotated with PropertyName isHome`() {
        val setter = MatchFirestoreModel::class.java.getDeclaredMethod("setHome", Boolean::class.javaPrimitiveType)

        val annotation = setter.getAnnotation(PropertyName::class.java)

        assertNotNull("@PropertyName annotation must be present on the isHome setter", annotation)
        assertEquals("isHome", annotation!!.value)
    }

    @Test
    fun `toPeriodUpdateMap values match the period properties`() {
        val period = MatchPeriod(
            periodNumber = 2,
            periodDuration = 900000L,
            startTimeMillis = 5000L,
            endTimeMillis = 905000L,
        )

        val map = period.toPeriodUpdateMap()

        assertEquals(2, map["periodNumber"])
        assertEquals(900000L, map["periodDuration"])
        assertEquals(5000L, map["startTimeMillis"])
        assertEquals(905000L, map["endTimeMillis"])
    }
}
