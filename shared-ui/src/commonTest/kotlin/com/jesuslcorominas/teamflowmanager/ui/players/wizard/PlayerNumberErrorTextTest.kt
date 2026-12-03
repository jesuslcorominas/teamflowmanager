package com.jesuslcorominas.teamflowmanager.ui.players.wizard

import com.jesuslcorominas.teamflowmanager.domain.model.PlayerNumberError
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.number_already_taken
import teamflowmanager.shared_ui.generated.resources.number_check_failed
import teamflowmanager.shared_ui.generated.resources.number_out_of_range
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerNumberErrorTextTest {
    @Test
    fun `empty input is accepted so the field can be cleared`() {
        assertTrue(isAcceptedPlayerNumberInput(""))
    }

    @Test
    fun `one and two digit inputs are accepted`() {
        assertTrue(isAcceptedPlayerNumberInput("7"))
        assertTrue(isAcceptedPlayerNumberInput("99"))
    }

    @Test
    fun `three digit input is rejected`() {
        assertFalse(isAcceptedPlayerNumberInput("100"))
    }

    @Test
    fun `non digit input is rejected`() {
        assertFalse(isAcceptedPlayerNumberInput("1a"))
        assertFalse(isAcceptedPlayerNumberInput("-1"))
    }

    @Test
    fun `each number error has its own message`() {
        assertEquals(Res.string.number_out_of_range, PlayerNumberError.OUT_OF_RANGE.message)
        assertEquals(Res.string.number_already_taken, PlayerNumberError.ALREADY_TAKEN.message)
        assertEquals(Res.string.number_check_failed, PlayerNumberError.CHECK_FAILED.message)
    }
}
