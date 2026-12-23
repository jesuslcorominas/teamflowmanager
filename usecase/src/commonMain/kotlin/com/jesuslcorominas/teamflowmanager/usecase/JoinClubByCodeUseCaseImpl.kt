package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.model.ClubMember
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCurrentUserUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.JoinClubByCodeUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.JoinClubResult
import com.jesuslcorominas.teamflowmanager.domain.usecase.NotifyPresidentOnMemberWaitingUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.ClubRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository
import kotlinx.coroutines.flow.first

/**
 * Joins a club through the server, which checks the code, picks the role and links
 * the user's team without club in one step. The client only reads back what it
 * needs to show, now that the user is a member.
 */
internal class JoinClubByCodeUseCaseImpl(
    private val clubRepository: ClubRepository,
    private val teamRepository: TeamRepository,
    private val getCurrentUser: GetCurrentUserUseCase,
    private val notifyPresidentOnMemberWaiting: NotifyPresidentOnMemberWaitingUseCase,
) : JoinClubByCodeUseCase {
    override suspend fun invoke(invitationCode: String): JoinClubResult {
        require(invitationCode.isNotBlank()) {
            "Invitation code cannot be blank"
        }

        val currentUser =
            getCurrentUser().first()
                ?: throw IllegalStateException("User must be authenticated to join a club")

        val displayName = currentUser.displayName
        val email = currentUser.email
        require(!displayName.isNullOrBlank()) {
            "User display name is required to join a club"
        }
        require(!email.isNullOrBlank()) {
            "User email is required to join a club"
        }

        val join = clubRepository.joinClubByInvitationCode(invitationCode)

        val club =
            clubRepository.getClubById(join.clubId)
                ?: throw IllegalStateException("Joined club could not be read")

        val linkedTeam = join.linkedTeamId?.let { teamRepository.getTeamById(it) }

        if (join.linkedTeamId == null) {
            try {
                notifyPresidentOnMemberWaiting(
                    clubId = club.id,
                    presidentUserId = club.ownerId,
                    userName = displayName,
                    userEmail = email,
                )
            } catch (e: Exception) {
                // Notification failure must not prevent the user from joining the club
            }
        }

        return JoinClubResult(
            club = club,
            orphanTeam = linkedTeam,
            clubMember =
                ClubMember(
                    id = "${currentUser.id}_${club.id}",
                    userId = currentUser.id,
                    name = displayName,
                    email = email,
                    clubId = club.id,
                    roles = join.roles,
                ),
        )
    }
}
