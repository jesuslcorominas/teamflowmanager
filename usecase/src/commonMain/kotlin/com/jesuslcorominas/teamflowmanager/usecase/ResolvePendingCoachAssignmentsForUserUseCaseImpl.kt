package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.domain.usecase.ResolvePendingCoachAssignmentsForUserUseCase
import com.jesuslcorominas.teamflowmanager.usecase.repository.PendingCoachAssignmentRepository
import kotlin.coroutines.cancellation.CancellationException

/**
 * Accepts, on the server, every pending coach invitation of the signed-in user. The server takes
 * the user and the email from the ID token, so [userId] and [userEmail] are not sent.
 */
internal class ResolvePendingCoachAssignmentsForUserUseCaseImpl(
    private val pendingCoachAssignmentRepository: PendingCoachAssignmentRepository,
) : ResolvePendingCoachAssignmentsForUserUseCase {
    override suspend fun invoke(
        userId: String,
        userEmail: String,
    ) {
        try {
            pendingCoachAssignmentRepository.acceptInvitations(teamId = null)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Signing in must not fail because of invitations: they are tried again next time.
        }
    }
}
