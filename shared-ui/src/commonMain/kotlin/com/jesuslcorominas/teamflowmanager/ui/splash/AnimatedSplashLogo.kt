package com.jesuslcorominas.teamflowmanager.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.jesuslcorominas.teamflowmanager.ui.components.rememberOrbitMillis
import com.jesuslcorominas.teamflowmanager.ui.theme.TFMSpacing
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.app_name
import teamflowmanager.shared_ui.generated.resources.ic_logo_arrow_green
import teamflowmanager.shared_ui.generated.resources.ic_logo_arrow_red
import teamflowmanager.shared_ui.generated.resources.ic_logo_ball
import teamflowmanager.shared_ui.generated.resources.ic_logo_circle

// The circle takes up 144 dp of it; the rest is the margin of the ic_logo_* drawables.
private val LogoSize = 150.dp
private val WordmarkRise = 8.dp

// Where each arrow's tail starts, clockwise from three o'clock, and the wedge that uncovers it whole.
private const val GREEN_ARROW_START_ANGLE = -135f
private const val RED_ARROW_START_ANGLE = 45f
private const val ARROW_SWEEP = 140f

/**
 * The app icon coming to life: the circle pops in, the ball spins as if just kicked until friction
 * stops it, and the arrows are traced around it. After that intro the arrows orbit the ball until
 * the splash is left.
 *
 * @param onIntroFinished called once, at the end of the intro. With the system animations turned off
 * that is right away.
 */
@Composable
internal fun AnimatedSplashLogo(
    modifier: Modifier = Modifier,
    onIntroFinished: () -> Unit = {},
) {
    val frame by rememberSplashFrame(onIntroFinished)
    // Apart from the frame, which keeps changing in the orbit: once traced, the arrows are not redrawn.
    val greenArrowTrace by remember { derivedStateOf { frame.greenArrowTrace } }
    val redArrowTrace by remember { derivedStateOf { frame.redArrowTrace } }

    Column(
        modifier = modifier.progressSemantics(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TFMSpacing.spacing13),
    ) {
        Box(modifier = Modifier.size(LogoSize)) {
            LogoLayer(
                drawable = Res.drawable.ic_logo_circle,
                modifier =
                    Modifier.graphicsLayer {
                        scaleX = frame.circleScale
                        scaleY = frame.circleScale
                        alpha = frame.circleAlpha
                    },
            )
            LogoLayer(
                drawable = Res.drawable.ic_logo_arrow_green,
                modifier =
                    Modifier
                        .graphicsLayer { rotationZ = frame.arrowsAngle }
                        .traced(GREEN_ARROW_START_ANGLE) { greenArrowTrace },
            )
            LogoLayer(
                drawable = Res.drawable.ic_logo_arrow_red,
                modifier =
                    Modifier
                        .graphicsLayer { rotationZ = frame.arrowsAngle }
                        .traced(RED_ARROW_START_ANGLE) { redArrowTrace },
            )
            LogoLayer(
                drawable = Res.drawable.ic_logo_ball,
                modifier =
                    Modifier.graphicsLayer {
                        rotationZ = frame.ballAngle
                        scaleX = frame.ballScale
                        scaleY = frame.ballScale
                        alpha = frame.ballAlpha
                    },
            )
        }
        Text(
            modifier =
                Modifier
                    .padding(horizontal = TFMSpacing.spacing04)
                    .graphicsLayer {
                        alpha = frame.wordmarkAlpha
                        translationY = frame.wordmarkOffset * WordmarkRise.toPx()
                    },
            text = stringResource(Res.string.app_name).uppercase(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.16.em,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LogoLayer(
    drawable: DrawableResource,
    modifier: Modifier = Modifier,
) {
    Image(
        modifier = modifier.fillMaxSize(),
        painter = painterResource(drawable),
        contentDescription = null,
    )
}

/**
 * The current frame, as a state to be read while drawing: in composition it would recompose on every frame.
 *
 * @param orbitMillis the clock that takes over when the intro ends.
 */
@Composable
internal fun rememberSplashFrame(
    onIntroFinished: () -> Unit = {},
    orbitMillis: @Composable () -> State<Float> = { rememberOrbitMillis() },
): State<SplashFrame> {
    val currentOnIntroFinished by rememberUpdatedState(onIntroFinished)
    val introMillis = remember { Animatable(0f) }
    var introFinished by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        introMillis.animateTo(
            targetValue = SPLASH_INTRO_MILLIS.toFloat(),
            animationSpec = tween(durationMillis = SPLASH_INTRO_MILLIS, easing = LinearEasing),
        )
        introFinished = true
        currentOnIntroFinished()
    }

    val orbitClock by rememberUpdatedState(if (introFinished) orbitMillis() else null)

    return remember { derivedStateOf { splashFrame(introMillis.value + (orbitClock?.value ?: 0f)) } }
}

/**
 * Uncovers the content clockwise from [startAngle], like a clock hand would: the Compose counterpart
 * of the trim path that draws the arrows in the prototype.
 */
private fun Modifier.traced(
    startAngle: Float,
    trace: () -> Float,
): Modifier =
    drawWithContent {
        // The diagonal reaches every corner of the content, so the wedge never cuts it short.
        val wedge =
            Path().apply {
                moveTo(center.x, center.y)
                arcTo(
                    rect = Rect(center = center, radius = size.maxDimension),
                    startAngleDegrees = startAngle,
                    sweepAngleDegrees = ARROW_SWEEP * trace(),
                    forceMoveTo = false,
                )
                close()
            }
        clipPath(wedge) { this@drawWithContent.drawContent() }
    }
