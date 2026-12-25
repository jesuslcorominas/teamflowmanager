package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.usecase.RemoveClubMemberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.ClubMemberRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.TeamRepository
import kotlinx.coroutines.flow.first

internal class RemoveClubMemberUseCaseImpl(
    private val clubMemberRepository: ClubMemberRepository,
    private val teamRepository: TeamRepository,
) : RemoveClubMemberUseCase {
    override suspend fun invoke(
        userId: String,
        clubId: String,
    ) {
        val teams = teamRepository.getTeamsByClub(clubId).first()
        teams
            .filter { it.coachId == userId }
            .forEach { teamRepository.clearTeamCoach(it.id) }
        clubMemberRepository.removeClubMember(userId, clubId)
    }
}
