package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerFirestoreModelTest {
    private val player =
        Player(
            id = "player-1",
            firstName = "Martin",
            lastName = "Guerra",
            number = 7,
            positions = listOf(Position.Forward),
            teamId = "team-1",
            isCaptain = true,
            jerseyName = "Tino",
        )

    @Test
    fun `the shirt name is written to the document`() {
        assertEquals("Tino", player.toFirestoreModel().jerseyName)
    }

    @Test
    fun `a player survives the round trip through the document`() {
        assertEquals(player, player.toFirestoreModel().toDomain())
    }

    @Test
    fun `a document without shirt name is read as blank and shown with the first name`() {
        // Firestore fills the no-arg instance with the fields the document has.
        val stored = PlayerFirestoreModel().copy(id = "player-1", firstName = "Martin", lastName = "Guerra", number = 7)

        val read = stored.toDomain()

        assertEquals("", read.jerseyName)
        assertEquals("Martin", read.displayName)
    }
}
