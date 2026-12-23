package com.jesuslcorominas.teamflowmanager.domain.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.Club
import com.jesuslcorominas.teamflowmanager.domain.model.ClubMember
import com.jesuslcorominas.teamflowmanager.domain.model.Team

/**
 * Data class to hold the result of joining a club by invitation code.
 */
data class JoinClubResult(
    val club: Club,
    val orphanTeam: Team?,
    val clubMember: ClubMember,
)

interface JoinClubByCodeUseCase {
    /**
     * Join a club using an invitation code. The server checks the code and decides the role:
     * "Coach" if the user has a team without club, which it links to the club in the same
     * step, or "Staff" otherwise. An existing membership gains "Coach" and keeps its roles.
     *
     * @param invitationCode The invitation code for the club
     * @return JoinClubResult containing the club, the linked team (if any) and the membership
     * @throws IllegalArgumentException if the code is blank or the user has no name or email
     * @throws com.jesuslcorominas.teamflowmanager.domain.model.ClubNotFoundException if no club has that code
     * @throws com.jesuslcorominas.teamflowmanager.domain.model.ClubAlreadyMemberException if nothing would change
     * @throws com.jesuslcorominas.teamflowmanager.domain.model.TooManyJoinAttemptsException if blocked for a while
     * @throws IllegalStateException if the user is not authenticated or the request fails
     */
    suspend operator fun invoke(invitationCode: String): JoinClubResult
}
