package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class TeamFirestoreModel(
    @Transient val id: String = "",
    val name: String = "",
    val coachName: String = "",
    val delegateName: String = "",
    val captainId: String? = null,
    val teamType: Int = TeamType.FOOTBALL_5.players,
    val assignedCoachId: String? = null,
    val pendingCoachEmail: String? = null,
    val clubId: String? = null,
    val archived: Boolean = false,
    val archivedCoachId: String? = null,
)

fun TeamFirestoreModel.toDomain(): Team =
    Team(
        id = id,
        name = name,
        coachName = coachName,
        delegateName = delegateName,
        captainId = captainId,
        teamType = TeamType.fromPlayers(teamType),
        coachId = assignedCoachId,
        pendingCoachEmail = pendingCoachEmail?.takeIf { it.isNotEmpty() },
        clubId = clubId?.takeIf { it.isNotEmpty() },
        archived = archived,
        archivedCoachId = archivedCoachId,
    )

fun Team.toFirestoreModel(): TeamFirestoreModel =
    TeamFirestoreModel(
        id = id,
        name = name,
        coachName = coachName,
        delegateName = delegateName,
        captainId = captainId,
        teamType = teamType.players,
        assignedCoachId = coachId,
        clubId = clubId,
        archived = archived,
        archivedCoachId = archivedCoachId,
    )
