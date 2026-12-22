package com.jesuslcorominas.teamflowmanager.ui.analysis

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnalysisStringsTest {
    @Test
    fun `analysis texts exist in English and Spanish`() {
        val english = analysisKeys("values")

        assertTrue("analysis_period_custom" in english)
        assertEquals(english, analysisKeys("values-es"))
    }

    private fun analysisKeys(folder: String): Set<String> =
        Regex("""name="(analysis_[a-z_]+)"""")
            .findAll(File("src/commonMain/composeResources/$folder/strings.xml").readText())
            .map { it.groupValues[1] }
            .toSet()
}
