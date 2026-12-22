package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import com.jesuslcorominas.teamflowmanager.domain.model.Player
import com.jesuslcorominas.teamflowmanager.domain.model.Position
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class PlayerFirestoreModel(
    @Transient val id: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val jerseyName: String = "",
    val number: Int = 0,
    val positions: String = "",
    val teamId: String = "",
    val captain: Boolean = false,
    // Legacy: the app no longer handles player photos. Only kept so that saving a player does not
    // drop the reference account deletion uses to remove the file from Storage (#544).
    val imageUri: String? = null,
    val deleted: Boolean = false,
)

fun PlayerFirestoreModel.toDomain(): Player =
    Player(
        id = id,
        firstName = firstName,
        lastName = lastName,
        jerseyName = jerseyName,
        number = number,
        positions =
            positions
                .split(",")
                .filter { it.isNotBlank() }
                .mapNotNull { Position.fromId(it.trim()) },
        teamId = teamId,
        isCaptain = captain,
        deleted = deleted,
    )

fun Player.toFirestoreModel(): PlayerFirestoreModel =
    PlayerFirestoreModel(
        id = id,
        firstName = firstName,
        lastName = lastName,
        jerseyName = jerseyName,
        number = number,
        positions = positions.joinToString(",") { it.id },
        teamId = teamId,
        captain = isCaptain,
        deleted = deleted,
    )
