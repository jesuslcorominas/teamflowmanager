package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class TeamFirestoreModelTest {
    private val archivedTeam =
        Team(
            id = "team-id",
            name = "Team",
            coachName = "Coach",
            delegateName = "Delegate",
            teamType = TeamType.FOOTBALL_7,
            clubId = "club-id",
            archived = true,
            archivedCoachId = "coach-id",
        )

    @Test
    fun `a document without the archive fields is read as not archived`() {
        // The no-arg constructor is what Firestore starts from: absent fields keep its values
        val team = TeamFirestoreModel().toDomain()

        assertFalse(team.archived)
        assertNull(team.archivedCoachId)
    }

    @Test
    fun `mapping to Firestore and back keeps the archive fields`() {
        assertEquals(archivedTeam, archivedTeam.toFirestoreModel().toDomain())
    }
}
