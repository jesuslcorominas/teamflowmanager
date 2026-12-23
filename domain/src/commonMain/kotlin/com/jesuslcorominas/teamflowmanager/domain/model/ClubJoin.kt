package com.jesuslcorominas.teamflowmanager.domain.model

/**
 * What the server reports after joining a club with its invitation code.
 *
 * @property clubId The club the user now belongs to
 * @property roles The user's roles in that club after joining
 * @property linkedTeamId The user's team that was linked to the club, if any
 */
data class ClubJoin(
    val clubId: String,
    val roles: List<String>,
    val linkedTeamId: String?,
)
