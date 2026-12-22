package com.jesuslcorominas.teamflowmanager.ui.components

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import kotlin.test.Test
import kotlin.test.assertEquals

private const val TOLERANCE = 0.01f

class OrbitAngleTest {
    @Test
    fun `the orbit starts at rest position`() {
        assertEquals(0f, orbitAngle(0f), TOLERANCE)
    }

    @Test
    fun `half a period is half a turn`() {
        assertEquals(180f, orbitAngle(ORBIT_PERIOD_MILLIS / 2f), TOLERANCE)
    }

    @Test
    fun `a full period lands back on the starting angle`() {
        assertEquals(0f, orbitAngle(ORBIT_PERIOD_MILLIS.toFloat()), TOLERANCE)
    }

    @Test
    fun `equal steps turn equal angles`() {
        val angles = (0 until 26).map { orbitAngle(it * 100f) }

        angles.zipWithNext().forEach { (from, to) -> assertEquals(360f / 26, to - from, TOLERANCE) }
    }
}

@OptIn(ExperimentalTestApi::class)
class LoadingTest : ComposeUiTestBase() {
    @Test
    fun `loading shows the brand progress and announces it as indeterminate`() =
        runComposeUiTest {
            setContent { Loading() }
            waitForIdle()

            // The size tells it apart from the Material indicator, which has the same semantics.
            onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
                .assertIsDisplayed()
                .assertWidthIsEqualTo(72.dp)
                .assertHeightIsEqualTo(72.dp)
        }
}
