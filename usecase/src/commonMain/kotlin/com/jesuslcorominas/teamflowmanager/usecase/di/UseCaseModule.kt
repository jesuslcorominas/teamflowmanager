package com.jesuslcorominas.teamflowmanager.usecase.di

import com.jesuslcorominas.teamflowmanager.domain.usecase.AcceptTeamInvitationUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.AddPendingSubstitutionUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.AddPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ArchiveMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ArchiveTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.AssignCoachToTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ClearPendingSubstitutionsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ClearTeamCoachUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.CreateClubUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.CreateMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.CreatePendingCoachAssignmentUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.CreateTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.DeleteAccountUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.DeleteFcmTokenUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.DeleteMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.DeletePendingCoachAssignmentUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.DeletePlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.DeletePresidentNotificationUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.EndTimeoutUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ExportMatchReportToPdfUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ExportToPdfUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.FinishMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GenerateTeamInvitationUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetActiveViewRoleUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetAllMatchesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetAllPlayerTimesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetArchivedMatchesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCaptainPlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetClubByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetClubMembersUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetCurrentUserUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetDefaultCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetExportDataUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchReportDataUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchResultsSummaryUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchSubstitutionsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchSummaryUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchTimelineUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetMatchesByTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetNotificationPreferencesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPendingSubstitutionConflictsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerGoalStatsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayerTimeStatsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayersByTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPlayersUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPresidentNotificationsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetPreviousCaptainsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetScheduledMatchesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamByIdUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetTeamsByClubUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetUnreadPresidentNotificationsCountUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.GetUserClubMembershipUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.HasNotificationPermissionBeenRequestedUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.HasScheduledMatchesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.IsNotificationPermissionGrantedUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.JoinClubByCodeUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.MarkPresidentNotificationAsReadUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.MarkPresidentNotificationAsUnreadUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.NotifyCoachAssignedOnTeamAssignmentUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.NotifyPresidentMatchEventUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.NotifyPresidentOnMemberWaitingUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ObserveActiveViewRoleUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ObservePendingSubstitutionsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ObserveSubstitutionModeUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.PauseMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.PausePlayerTimerForMatchPauseUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RecoverAbandonedMatchesUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RegenerateInvitationCodeUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RegisterGoalUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RegisterPlayerSubstitutionUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RemoveClubMemberUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RemovePendingSubstitutionUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.RemovePlayerAsCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ResolvePendingCoachAssignmentsForUserUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ResumeMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SaveDefaultCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SelfAssignAsCoachUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SetActiveViewRoleUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SetNotificationPermissionRequestedUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SetPlayerAsCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SetShouldShowInvalidSubstitutionAlertUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SetSubstitutionModeUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ShouldShowInvalidSubstitutionAlertUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SignInWithAppleUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SignInWithGoogleUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SignOutUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.StartMatchTimerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.StartPlayerTimersBatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.StartTimeoutUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SubscribeToClubNotificationsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SyncFcmTokenUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.SynchronizeTimeUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UnarchiveMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UnarchiveTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UnsubscribeFromClubNotificationsUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateClubUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateGlobalNotificationPreferenceUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateMatchUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdatePlayerUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateScheduledMatchesCaptainUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateTeamNotificationPreferenceUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.UpdateTeamUseCase
import com.jesuslcorominas.teamflowmanager.domain.usecase.ValidatePlayerNumberUseCase
import com.jesuslcorominas.teamflowmanager.usecase.AcceptTeamInvitationUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.AddPendingSubstitutionUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.AddPlayerUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ArchiveMatchUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ArchiveTeamUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.AssignCoachToTeamUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ClearPendingSubstitutionsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ClearTeamCoachUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.CreateClubUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.CreateMatchUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.CreatePendingCoachAssignmentUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.CreateTeamUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.DeleteAccountUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.DeleteFcmTokenUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.DeleteMatchUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.DeletePendingCoachAssignmentUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.DeletePlayerUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.DeletePresidentNotificationUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.EndTimeoutUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ExportMatchReportToPdfUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ExportToPdfUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.FinishMatchUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GenerateTeamInvitationUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetActiveViewRoleUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetAllMatchesUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetAllPlayerTimesUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetArchivedMatchesUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetCaptainPlayerUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetClubByIdUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetClubMembersUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetCurrentUserUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetDefaultCaptainUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetExportDataUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetMatchByIdUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetMatchReportDataUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetMatchResultsSummaryUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetMatchSubstitutionsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetMatchSummaryUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetMatchTimelineUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetMatchesByTeamUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetNotificationPreferencesUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetPendingSubstitutionConflictsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetPlayerByIdUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetPlayerGoalStatsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetPlayerTimeStatsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetPlayersByTeamUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetPlayersUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetPresidentNotificationsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetPreviousCaptainsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetScheduledMatchesUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetTeamByIdUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetTeamUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetTeamsByClubUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetUnreadPresidentNotificationsCountUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.GetUserClubMembershipUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.HasNotificationPermissionBeenRequestedUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.HasScheduledMatchesUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.IsNotificationPermissionGrantedUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.JoinClubByCodeUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.MarkPresidentNotificationAsReadUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.MarkPresidentNotificationAsUnreadUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.NotifyCoachAssignedOnTeamAssignmentUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.NotifyPresidentMatchEventUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.NotifyPresidentOnMemberWaitingUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ObserveActiveViewRoleUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ObservePendingSubstitutionsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ObserveSubstitutionModeUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.PauseMatchUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.PausePlayerTimerForMatchPauseUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.RecoverAbandonedMatchesUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.RegenerateInvitationCodeUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.RegisterGoalUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.RegisterPlayerSubstitutionUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.RemoveClubMemberUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.RemovePendingSubstitutionUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.RemovePlayerAsCaptainUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ResolvePendingCoachAssignmentsForUserUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ResumeMatchUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SaveDefaultCaptainUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SelfAssignAsCoachUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SetActiveViewRoleUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SetNotificationPermissionRequestedUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SetPlayerAsCaptainUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SetShouldShowInvalidSubstitutionAlertUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SetSubstitutionModeUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ShouldShowInvalidSubstitutionAlertUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SignInWithAppleUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SignInWithGoogleUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SignOutUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.StartMatchTimerUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.StartPlayerTimersBatchUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.StartTimeoutUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SubscribeToClubNotificationsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SyncFcmTokenUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.SynchronizeTimeUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UnarchiveMatchUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UnarchiveTeamUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UnsubscribeFromClubNotificationsUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UpdateClubUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UpdateGlobalNotificationPreferenceUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UpdateMatchUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UpdatePlayerUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UpdateScheduledMatchesCaptainUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UpdateTeamNotificationPreferenceUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.UpdateTeamUseCaseImpl
import com.jesuslcorominas.teamflowmanager.usecase.ValidatePlayerNumberUseCaseImpl
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal val useCaseInternalModule =
    module {
        singleOf(::GetPlayersUseCaseImpl) bind GetPlayersUseCase::class
        singleOf(::GetPlayersByTeamUseCaseImpl) bind GetPlayersByTeamUseCase::class
        singleOf(::GetPlayerByIdUseCaseImpl) bind GetPlayerByIdUseCase::class
        singleOf(::AddPlayerUseCaseImpl) bind AddPlayerUseCase::class
        singleOf(::DeletePlayerUseCaseImpl) bind DeletePlayerUseCase::class
        singleOf(::UpdatePlayerUseCaseImpl) bind UpdatePlayerUseCase::class
        singleOf(::ValidatePlayerNumberUseCaseImpl) bind ValidatePlayerNumberUseCase::class

        singleOf(::GetTeamUseCaseImpl) bind GetTeamUseCase::class
        singleOf(::GetTeamsByClubUseCaseImpl) bind GetTeamsByClubUseCase::class
        singleOf(::GetTeamByIdUseCaseImpl) bind GetTeamByIdUseCase::class
        singleOf(::CreateTeamUseCaseImpl) bind CreateTeamUseCase::class
        singleOf(::UpdateTeamUseCaseImpl) bind UpdateTeamUseCase::class
        singleOf(::NotifyCoachAssignedOnTeamAssignmentUseCaseImpl) bind NotifyCoachAssignedOnTeamAssignmentUseCase::class
        singleOf(::NotifyPresidentOnMemberWaitingUseCaseImpl) bind NotifyPresidentOnMemberWaitingUseCase::class
        singleOf(::AssignCoachToTeamUseCaseImpl) bind AssignCoachToTeamUseCase::class
        singleOf(::ClearTeamCoachUseCaseImpl) bind ClearTeamCoachUseCase::class
        singleOf(::ArchiveTeamUseCaseImpl) bind ArchiveTeamUseCase::class
        singleOf(::UnarchiveTeamUseCaseImpl) bind UnarchiveTeamUseCase::class
        singleOf(::SelfAssignAsCoachUseCaseImpl) bind SelfAssignAsCoachUseCase::class
        singleOf(::CreatePendingCoachAssignmentUseCaseImpl) bind CreatePendingCoachAssignmentUseCase::class
        singleOf(::DeletePendingCoachAssignmentUseCaseImpl) bind DeletePendingCoachAssignmentUseCase::class
        singleOf(::ResolvePendingCoachAssignmentsForUserUseCaseImpl) bind ResolvePendingCoachAssignmentsForUserUseCase::class
        singleOf(::GenerateTeamInvitationUseCaseImpl) bind GenerateTeamInvitationUseCase::class
        singleOf(::AcceptTeamInvitationUseCaseImpl) bind AcceptTeamInvitationUseCase::class
        singleOf(::GetUserClubMembershipUseCaseImpl) bind GetUserClubMembershipUseCase::class
        singleOf(::GetClubMembersUseCaseImpl) bind GetClubMembersUseCase::class
        singleOf(::CreateClubUseCaseImpl) bind CreateClubUseCase::class
        singleOf(::JoinClubByCodeUseCaseImpl) bind JoinClubByCodeUseCase::class
        singleOf(::GetClubByIdUseCaseImpl) bind GetClubByIdUseCase::class
        singleOf(::UpdateClubUseCaseImpl) bind UpdateClubUseCase::class
        singleOf(::RegenerateInvitationCodeUseCaseImpl) bind RegenerateInvitationCodeUseCase::class
        singleOf(::RemoveClubMemberUseCaseImpl) bind RemoveClubMemberUseCase::class

        singleOf(::GetMatchByIdUseCaseImpl) bind GetMatchByIdUseCase::class
        singleOf(::GetAllMatchesUseCaseImpl) bind GetAllMatchesUseCase::class
        singleOf(::GetMatchesByTeamUseCaseImpl) bind GetMatchesByTeamUseCase::class
        singleOf(::GetArchivedMatchesUseCaseImpl) bind GetArchivedMatchesUseCase::class
        singleOf(::HasScheduledMatchesUseCaseImpl) bind HasScheduledMatchesUseCase::class
        singleOf(::GetScheduledMatchesUseCaseImpl) bind GetScheduledMatchesUseCase::class
        singleOf(::CreateMatchUseCaseImpl) bind CreateMatchUseCase::class
        singleOf(::UpdateMatchUseCaseImpl) bind UpdateMatchUseCase::class
        singleOf(::DeleteMatchUseCaseImpl) bind DeleteMatchUseCase::class
        singleOf(::ArchiveMatchUseCaseImpl) bind ArchiveMatchUseCase::class
        singleOf(::UnarchiveMatchUseCaseImpl) bind UnarchiveMatchUseCase::class
        singleOf(::StartMatchTimerUseCaseImpl) bind StartMatchTimerUseCase::class
        singleOf(::PauseMatchUseCaseImpl) bind PauseMatchUseCase::class
        singleOf(::ResumeMatchUseCaseImpl) bind ResumeMatchUseCase::class
        singleOf(::StartTimeoutUseCaseImpl) bind StartTimeoutUseCase::class
        singleOf(::EndTimeoutUseCaseImpl) bind EndTimeoutUseCase::class
        singleOf(::FinishMatchUseCaseImpl) bind FinishMatchUseCase::class
        singleOf(::RecoverAbandonedMatchesUseCaseImpl) bind RecoverAbandonedMatchesUseCase::class
        singleOf(::GetMatchSummaryUseCaseImpl) bind GetMatchSummaryUseCase::class
        singleOf(::GetMatchTimelineUseCaseImpl) bind GetMatchTimelineUseCase::class

        singleOf(::GetAllPlayerTimesUseCaseImpl) bind GetAllPlayerTimesUseCase::class
        singleOf(::GetPlayerTimeStatsUseCaseImpl) bind GetPlayerTimeStatsUseCase::class
        singleOf(::GetPlayerGoalStatsUseCaseImpl) bind GetPlayerGoalStatsUseCase::class
        singleOf(::GetMatchResultsSummaryUseCaseImpl) bind GetMatchResultsSummaryUseCase::class
        singleOf(::GetExportDataUseCaseImpl) bind GetExportDataUseCase::class
        singleOf(::PausePlayerTimerForMatchPauseUseCaseImpl) bind PausePlayerTimerForMatchPauseUseCase::class
        singleOf(::StartPlayerTimersBatchUseCaseImpl) bind StartPlayerTimersBatchUseCase::class

        singleOf(::RegisterPlayerSubstitutionUseCaseImpl) bind RegisterPlayerSubstitutionUseCase::class
        singleOf(::GetMatchSubstitutionsUseCaseImpl) bind GetMatchSubstitutionsUseCase::class

        singleOf(::GetPreviousCaptainsUseCaseImpl) bind GetPreviousCaptainsUseCase::class
        singleOf(::GetDefaultCaptainUseCaseImpl) bind GetDefaultCaptainUseCase::class
        singleOf(::SaveDefaultCaptainUseCaseImpl) bind SaveDefaultCaptainUseCase::class
        singleOf(::GetCaptainPlayerUseCaseImpl) bind GetCaptainPlayerUseCase::class
        singleOf(::UpdateScheduledMatchesCaptainUseCaseImpl) bind UpdateScheduledMatchesCaptainUseCase::class
        singleOf(::SetPlayerAsCaptainUseCaseImpl) bind SetPlayerAsCaptainUseCase::class
        singleOf(::RemovePlayerAsCaptainUseCaseImpl) bind RemovePlayerAsCaptainUseCase::class

        singleOf(::HasNotificationPermissionBeenRequestedUseCaseImpl) bind HasNotificationPermissionBeenRequestedUseCase::class
        singleOf(::SetNotificationPermissionRequestedUseCaseImpl) bind SetNotificationPermissionRequestedUseCase::class
        singleOf(::ShouldShowInvalidSubstitutionAlertUseCaseImpl) bind ShouldShowInvalidSubstitutionAlertUseCase::class
        singleOf(::SetShouldShowInvalidSubstitutionAlertUseCaseImpl) bind SetShouldShowInvalidSubstitutionAlertUseCase::class

        singleOf(::RegisterGoalUseCaseImpl) bind RegisterGoalUseCase::class

        singleOf(::ExportToPdfUseCaseImpl) bind ExportToPdfUseCase::class
        singleOf(::GetMatchReportDataUseCaseImpl) bind GetMatchReportDataUseCase::class
        singleOf(::ExportMatchReportToPdfUseCaseImpl) bind ExportMatchReportToPdfUseCase::class

        // Auth use cases
        singleOf(::GetCurrentUserUseCaseImpl) bind GetCurrentUserUseCase::class
        singleOf(::SignInWithGoogleUseCaseImpl) bind SignInWithGoogleUseCase::class
        singleOf(::SignInWithAppleUseCaseImpl) bind SignInWithAppleUseCase::class
        singleOf(::SignOutUseCaseImpl) bind SignOutUseCase::class
        singleOf(::DeleteAccountUseCaseImpl) bind DeleteAccountUseCase::class

        // Time synchronization
        singleOf(::SynchronizeTimeUseCaseImpl) bind SynchronizeTimeUseCase::class

        // FCM push notifications
        singleOf(::SyncFcmTokenUseCaseImpl) bind SyncFcmTokenUseCase::class
        singleOf(::DeleteFcmTokenUseCaseImpl) bind DeleteFcmTokenUseCase::class
        singleOf(::SubscribeToClubNotificationsUseCaseImpl) bind SubscribeToClubNotificationsUseCase::class
        singleOf(::UnsubscribeFromClubNotificationsUseCaseImpl) bind UnsubscribeFromClubNotificationsUseCase::class
        singleOf(::IsNotificationPermissionGrantedUseCaseImpl) bind IsNotificationPermissionGrantedUseCase::class

        // Role selector (president acting as coach)
        singleOf(::GetActiveViewRoleUseCaseImpl) bind GetActiveViewRoleUseCase::class
        singleOf(::SetActiveViewRoleUseCaseImpl) bind SetActiveViewRoleUseCase::class
        singleOf(::ObserveActiveViewRoleUseCaseImpl) bind ObserveActiveViewRoleUseCase::class

        // Notification preferences
        singleOf(::GetNotificationPreferencesUseCaseImpl) bind GetNotificationPreferencesUseCase::class
        singleOf(::UpdateGlobalNotificationPreferenceUseCaseImpl) bind UpdateGlobalNotificationPreferenceUseCase::class
        singleOf(::UpdateTeamNotificationPreferenceUseCaseImpl) bind UpdateTeamNotificationPreferenceUseCase::class
        singleOf(::NotifyPresidentMatchEventUseCaseImpl) bind NotifyPresidentMatchEventUseCase::class

        // Scheduled substitutions: the pending store, reached through domain so the match
        // ViewModel never depends on usecase.repository
        singleOf(::ObservePendingSubstitutionsUseCaseImpl) bind ObservePendingSubstitutionsUseCase::class
        singleOf(::GetPendingSubstitutionConflictsUseCaseImpl) bind GetPendingSubstitutionConflictsUseCase::class
        singleOf(::AddPendingSubstitutionUseCaseImpl) bind AddPendingSubstitutionUseCase::class
        singleOf(::RemovePendingSubstitutionUseCaseImpl) bind RemovePendingSubstitutionUseCase::class
        singleOf(::ClearPendingSubstitutionsUseCaseImpl) bind ClearPendingSubstitutionsUseCase::class

        // Substitution mode (live vs scheduled substitutions)
        singleOf(::ObserveSubstitutionModeUseCaseImpl) bind ObserveSubstitutionModeUseCase::class
        singleOf(::SetSubstitutionModeUseCaseImpl) bind SetSubstitutionModeUseCase::class

        // President notification center
        singleOf(::GetPresidentNotificationsUseCaseImpl) bind GetPresidentNotificationsUseCase::class
        singleOf(::GetUnreadPresidentNotificationsCountUseCaseImpl) bind GetUnreadPresidentNotificationsCountUseCase::class
        singleOf(::MarkPresidentNotificationAsReadUseCaseImpl) bind MarkPresidentNotificationAsReadUseCase::class
        singleOf(::MarkPresidentNotificationAsUnreadUseCaseImpl) bind MarkPresidentNotificationAsUnreadUseCase::class
        singleOf(::DeletePresidentNotificationUseCaseImpl) bind DeletePresidentNotificationUseCase::class
    }

val useCaseModule =
    module {
        includes(useCaseInternalModule)
    }
