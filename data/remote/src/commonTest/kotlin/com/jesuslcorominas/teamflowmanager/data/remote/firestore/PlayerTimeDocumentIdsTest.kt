package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTime
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerTimeDocumentIdsTest {
    private fun playerTime(
        playerId: String,
        elapsed: Long,
    ) = PlayerTime(matchId = "m1", playerId = playerId, elapsedTimeMillis = elapsed)

    @Test
    fun `document id joins team and player`() {
        assertEquals("team1_p1", playerTimeDocumentId("team1", "p1"))
    }

    @Test
    fun `legacy document id prefixes the player`() {
        assertEquals("player_p1", legacyPlayerTimeDocumentId("p1"))
    }

    @Test
    fun `keeps the current document when the legacy one also exists`() {
        val result =
            keepOnePlayerTimePerPlayer(
                "team1",
                listOf(
                    "player_p1" to playerTime("p1", 1_000L),
                    "team1_p1" to playerTime("p1", 5_000L),
                ),
            )

        assertEquals(listOf(playerTime("p1", 5_000L)), result)
    }

    @Test
    fun `keeps a legacy document when it is the only one for the player`() {
        val result =
            keepOnePlayerTimePerPlayer(
                "team1",
                listOf(
                    "player_p1" to playerTime("p1", 1_000L),
                    "team1_p2" to playerTime("p2", 2_000L),
                ),
            )

        assertEquals(listOf(playerTime("p1", 1_000L), playerTime("p2", 2_000L)), result)
    }

    @Test
    fun `returns an empty list for no documents`() {
        assertEquals(emptyList(), keepOnePlayerTimePerPlayer("team1", emptyList()))
    }
}
