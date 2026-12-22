package com.jesuslcorominas.teamflowmanager.ui.splash

import com.jesuslcorominas.teamflowmanager.ui.components.ORBIT_PERIOD_MILLIS
import com.jesuslcorominas.teamflowmanager.ui.components.orbitAngle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TOLERANCE = 0.01f
private const val SPIN_START = 100
private const val SPIN_END = 1650
private const val INTRO_END = SPLASH_INTRO_MILLIS.toFloat()

class SplashAnimationTest {
    @Test
    fun `the splash starts empty`() {
        val frame = splashFrame(0f)

        assertEquals(0f, frame.circleAlpha, TOLERANCE)
        assertEquals(0.35f, frame.circleScale, TOLERANCE)
        assertEquals(0f, frame.ballAlpha, TOLERANCE)
        assertEquals(0.45f, frame.ballScale, TOLERANCE)
        assertEquals(0f, frame.greenArrowTrace, TOLERANCE)
        assertEquals(0f, frame.redArrowTrace, TOLERANCE)
        assertEquals(0f, frame.wordmarkAlpha, TOLERANCE)
        assertEquals(1f, frame.wordmarkOffset, TOLERANCE)
    }

    @Test
    fun `the circle pops past its final size before settling`() {
        val scales = (0..340 step 10).map { splashFrame(it.toFloat()).circleScale }

        assertTrue(scales.max() > 1f)
        // Still coming back from the overshoot shortly before its end: the pop has not been cut short.
        assertTrue(splashFrame(250f).circleScale > 1.01f)
        assertEquals(1f, splashFrame(340f).circleScale, TOLERANCE)
        assertEquals(1f, splashFrame(340f).circleAlpha, TOLERANCE)
    }

    @Test
    fun `alphas never leave their valid range`() {
        (0..SPLASH_INTRO_MILLIS step 10).map { splashFrame(it.toFloat()) }.forEach { frame ->
            assertTrue(frame.circleAlpha in 0f..1f)
            assertTrue(frame.ballAlpha in 0f..1f)
            assertTrue(frame.wordmarkAlpha in 0f..1f)
        }
    }

    @Test
    fun `each layer waits for its turn and is done at its end`() {
        assertStage(startMillis = 100, endMillis = 520, initial = 0.45f, final = 1f) { it.ballScale }
        assertStage(startMillis = SPIN_START, endMillis = SPIN_END, initial = 0f, final = 1800f) { it.ballAngle }
        assertStage(startMillis = 920, endMillis = 1360, initial = 0f, final = 1f) { it.greenArrowTrace }
        assertStage(startMillis = 1080, endMillis = 1520, initial = 0f, final = 1f) { it.redArrowTrace }
        assertStage(startMillis = 1350, endMillis = 1850, initial = 0f, final = 0.85f) { it.wordmarkAlpha }
    }

    @Test
    fun `the ball always turns forward and every step turns less than the one before`() {
        val steps =
            (SPIN_START..SPIN_END step 50)
                .map { splashFrame(it.toFloat()).ballAngle }
                .zipWithNext { from, to -> to - from }

        assertTrue(steps.all { it > 0f })
        steps.zipWithNext().forEach { (previous, next) -> assertTrue(next < previous) }
    }

    @Test
    fun `friction slows the ball down exponentially`() {
        val steps =
            (SPIN_START..SPIN_END step 155)
                .map { splashFrame(it.toFloat()).ballAngle }
                .zipWithNext { from, to -> to - from }
        val ratios = steps.zipWithNext { previous, next -> next / previous }

        // The signature of an exponential decay, which no Bézier easing has: a constant ratio.
        ratios.forEach { assertEquals(ratios.first(), it, 0.005f) }
    }

    @Test
    fun `halfway through the spin the ball has turned as much as in the prototype`() {
        assertEquals(1570.47f, splashFrame((SPIN_START + SPIN_END) / 2f).ballAngle, 0.1f)
    }

    @Test
    fun `the intro ends on the static logo`() {
        val frame = splashFrame(INTRO_END)

        assertEquals(1f, frame.circleScale, TOLERANCE)
        assertEquals(1f, frame.circleAlpha, TOLERANCE)
        assertEquals(1f, frame.ballScale, TOLERANCE)
        assertEquals(1f, frame.ballAlpha, TOLERANCE)
        assertEquals(BALL_TURNS * 360f, frame.ballAngle, TOLERANCE)
        assertEquals(1f, frame.greenArrowTrace, TOLERANCE)
        assertEquals(1f, frame.redArrowTrace, TOLERANCE)
        assertEquals(0f, frame.arrowsAngle, TOLERANCE)
        assertEquals(0f, frame.wordmarkOffset, TOLERANCE)
    }

    @Test
    fun `the arrows go from the intro into the orbit without a jump`() {
        val frameMillis = 16f

        assertEquals(0f, splashFrame(INTRO_END - frameMillis).arrowsAngle, TOLERANCE)
        assertEquals(orbitAngle(0f), splashFrame(INTRO_END).arrowsAngle, TOLERANCE)
        assertEquals(360f * frameMillis / ORBIT_PERIOD_MILLIS, splashFrame(INTRO_END + frameMillis).arrowsAngle, TOLERANCE)
    }

    @Test
    fun `during the orbit only the arrows move`() {
        val restFrame = splashFrame(INTRO_END)
        val orbitFrame = splashFrame(INTRO_END + ORBIT_PERIOD_MILLIS / 4f)

        assertEquals(90f, orbitFrame.arrowsAngle, TOLERANCE)
        assertEquals(restFrame, orbitFrame.copy(arrowsAngle = restFrame.arrowsAngle))
    }

    private fun assertStage(
        startMillis: Int,
        endMillis: Int,
        initial: Float,
        final: Float,
        value: (SplashFrame) -> Float,
    ) {
        assertEquals(initial, value(splashFrame(startMillis.toFloat())), TOLERANCE)
        assertTrue(value(splashFrame(startMillis + 10f)) > initial)
        assertTrue(value(splashFrame(endMillis - 100f)) < final)
        assertEquals(final, value(splashFrame(endMillis.toFloat())), TOLERANCE)
    }
}
