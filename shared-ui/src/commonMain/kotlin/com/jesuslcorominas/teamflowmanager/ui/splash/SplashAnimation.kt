package com.jesuslcorominas.teamflowmanager.ui.splash

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import com.jesuslcorominas.teamflowmanager.ui.components.orbitAngle
import kotlin.math.exp

/** Length of the intro. From then on only the arrows move, orbiting the ball. */
internal const val SPLASH_INTRO_MILLIS = 1850

/** Whole turns, so that the ball stops exactly as it is drawn in the static logo. */
internal const val BALL_TURNS = 5

/** How soon friction stops the ball, as a fraction of the spin. The lower, the sharper the braking. */
private const val BALL_FRICTION_TAU = 0.26f

private const val FULL_TURN = 360f
private const val CIRCLE_INITIAL_SCALE = 0.35f
private const val BALL_INITIAL_SCALE = 0.45f
private const val WORDMARK_ALPHA = 0.85f

private val circlePop = Stage(startMillis = 0, durationMillis = 340, easing = CubicBezierEasing(0.34f, 1.4f, 0.5f, 1f))
private val ballEntrance = Stage(startMillis = 100, durationMillis = 420, easing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f))
private val ballSpin = Stage(startMillis = 100, durationMillis = 1550, easing = ::frictionProgress)
private val arrowTrace = CubicBezierEasing(0.32f, 0.9f, 0.35f, 1f)
private val greenArrowTrace = Stage(startMillis = 920, durationMillis = 440, easing = arrowTrace)
private val redArrowTrace = Stage(startMillis = 1080, durationMillis = 440, easing = arrowTrace)
private val wordmarkEntrance = Stage(startMillis = 1350, durationMillis = 500, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))

private class Stage(
    private val startMillis: Int,
    private val durationMillis: Int,
    private val easing: Easing,
) {
    fun progressAt(elapsedMillis: Float): Float = easing.transform(((elapsedMillis - startMillis) / durationMillis).coerceIn(0f, 1f))
}

/**
 * What the splash logo looks like at one instant.
 *
 * @property greenArrowTrace how much of the green arrow is drawn, from 0 to 1.
 * @property redArrowTrace how much of the red arrow is drawn, from 0 to 1.
 * @property wordmarkOffset how far the wordmark still is from its place: 1 at the start, 0 once settled.
 */
internal data class SplashFrame(
    val circleScale: Float,
    val circleAlpha: Float,
    val ballScale: Float,
    val ballAlpha: Float,
    val ballAngle: Float,
    val greenArrowTrace: Float,
    val redArrowTrace: Float,
    val arrowsAngle: Float,
    val wordmarkAlpha: Float,
    val wordmarkOffset: Float,
)

/** The logo [elapsedMillis] after the splash appeared, be it during the intro or in the orbit that follows. */
internal fun splashFrame(elapsedMillis: Float): SplashFrame {
    val circle = circlePop.progressAt(elapsedMillis)
    val ball = ballEntrance.progressAt(elapsedMillis)
    val wordmark = wordmarkEntrance.progressAt(elapsedMillis)

    return SplashFrame(
        circleScale = interpolate(CIRCLE_INITIAL_SCALE, circle),
        // The pop overshoots its final size, but there is nothing past opaque.
        circleAlpha = circle.coerceIn(0f, 1f),
        ballScale = interpolate(BALL_INITIAL_SCALE, ball),
        ballAlpha = ball.coerceIn(0f, 1f),
        ballAngle = ballSpin.progressAt(elapsedMillis) * BALL_TURNS * FULL_TURN,
        greenArrowTrace = greenArrowTrace.progressAt(elapsedMillis),
        redArrowTrace = redArrowTrace.progressAt(elapsedMillis),
        arrowsAngle = orbitAngle((elapsedMillis - SPLASH_INTRO_MILLIS).coerceAtLeast(0f)),
        wordmarkAlpha = (wordmark * WORDMARK_ALPHA).coerceIn(0f, 1f),
        wordmarkOffset = 1f - wordmark,
    )
}

private fun interpolate(
    initial: Float,
    progress: Float,
): Float = initial + (1f - initial) * progress

/**
 * Fraction of the spin covered after [fraction] of its time, for a ball that only friction slows
 * down: its speed decays exponentially, `ω(t) = ω₀·e^(−t/τ)`. An ease-out Bézier brakes too evenly to
 * read as a kicked ball. Dividing by the value at the end makes the turns come out whole.
 */
private fun frictionProgress(fraction: Float): Float = (1f - exp(-fraction / BALL_FRICTION_TAU)) / (1f - exp(-1f / BALL_FRICTION_TAU))
