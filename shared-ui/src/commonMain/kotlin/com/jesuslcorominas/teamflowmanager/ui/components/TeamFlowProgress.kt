package com.jesuslcorominas.teamflowmanager.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.ic_substitution_arrows

internal const val ORBIT_PERIOD_MILLIS = 2600

/** The app icon's two arrows, orbiting for as long as the content takes to load. */
@Composable
fun TeamFlowProgress(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
) {
    val orbitMillis = rememberOrbitMillis()

    Image(
        modifier =
            modifier
                .progressSemantics()
                .size(size)
                .graphicsLayer { rotationZ = orbitAngle(orbitMillis.value) },
        painter = painterResource(Res.drawable.ic_substitution_arrows),
        contentDescription = null,
    )
}

/**
 * Time elapsed within the current orbit. It is a [State] so that callers read it while drawing:
 * reading it in composition would recompose them on every frame.
 *
 * With the system animations turned off the transition rests at the end of the period, which
 * [orbitAngle] maps to the arrows' upright position.
 */
@Composable
internal fun rememberOrbitMillis(): State<Float> =
    rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = ORBIT_PERIOD_MILLIS.toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = ORBIT_PERIOD_MILLIS, easing = LinearEasing)),
    )

/** Rotation of the arrows, in degrees, once they have been orbiting for [elapsedMillis]. */
internal fun orbitAngle(elapsedMillis: Float): Float = elapsedMillis % ORBIT_PERIOD_MILLIS / ORBIT_PERIOD_MILLIS * 360f
