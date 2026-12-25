package com.jesuslcorominas.teamflowmanager.data.remote.di

import com.jesuslcorominas.teamflowmanager.data.core.datasource.AccountDeletionDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.AuthDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubFunctionsDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubJoinDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubMemberDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.CoachInvitationDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.DynamicLinkDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.FcmDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.FcmTokenProviderDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.GoalDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.MatchDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.MatchOperationDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.NotificationFunctionsDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.NotificationPermissionDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.NotificationPreferencesDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.NotificationTopicDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.PendingCoachAssignmentDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.PlayerDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.PlayerSubstitutionDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.PlayerTimeDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.PlayerTimeHistoryDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.PresidentNotificationDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.TeamDataSource
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.AccountDeletionDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.ClubFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.ClubFunctionsDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.ClubJoinDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.ClubMemberFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.CoachInvitationDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.FirebaseAuthDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.GoalFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.IosFcmDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.IosFcmTokenProviderDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.IosNotificationPermissionDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.IosNotificationTopicDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.MatchFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.MatchOperationFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.NoOpDynamicLinkDataSource
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.NotificationFunctionsDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.NotificationPreferencesFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PendingCoachAssignmentFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PlayerFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PlayerSubstitutionFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PlayerTimeFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PlayerTimeHistoryFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PresidentNotificationFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.TeamFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.transaction.FirestoreTransactionRunner
import com.jesuslcorominas.teamflowmanager.domain.utils.TransactionRunner
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.app
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.ios
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

actual val dataRemoteModule: Module =
    module {
        // Firebase instances
        single { Firebase.auth }
        single { Firebase.firestore }

        // Infrastructure
        singleOf(::FirestoreTransactionRunner) bind TransactionRunner::class

        // Auth
        // The Apple revoker is registered by the iOS app (it needs the native
        // AuthenticationServices flow); getOrNull keeps this module usable without it.
        single<AuthDataSource> { FirebaseAuthDataSourceImpl(get(), getOrNull()) }

        // Cloud Functions over HTTP. Ktorfit is generated for Android only, so
        // iOS talks to the same endpoints through a plain Ktor client.
        single {
            HttpClient(Darwin) {
                install(HttpTimeout) {
                    requestTimeoutMillis = 30_000
                    connectTimeoutMillis = 10_000
                }
            }
        }
        single<AccountDeletionDataSource> {
            AccountDeletionDataSourceImpl(
                httpClient = get(),
                functionsBaseUrl = functionsBaseUrl(),
                authDataSource = get(),
            )
        }
        single<ClubJoinDataSource> {
            ClubJoinDataSourceImpl(
                httpClient = get(),
                functionsBaseUrl = functionsBaseUrl(),
                authDataSource = get(),
            )
        }
        single<ClubFunctionsDataSource> {
            ClubFunctionsDataSourceImpl(
                httpClient = get(),
                functionsBaseUrl = functionsBaseUrl(),
                authDataSource = get(),
            )
        }
        single<CoachInvitationDataSource> {
            CoachInvitationDataSourceImpl(
                httpClient = get(),
                functionsBaseUrl = functionsBaseUrl(),
                authDataSource = get(),
            )
        }

        // Real Firestore implementations
        singleOf(::TeamFirestoreDataSourceImpl) bind TeamDataSource::class
        singleOf(::MatchFirestoreDataSourceImpl) bind MatchDataSource::class
        singleOf(::ClubMemberFirestoreDataSourceImpl) bind ClubMemberDataSource::class

        // Real player datasource
        single<PlayerDataSource> { PlayerFirestoreDataSourceImpl(get(), get()) }

        // Real Firestore implementations
        singleOf(::GoalFirestoreDataSourceImpl) bind GoalDataSource::class
        singleOf(::PlayerSubstitutionFirestoreDataSourceImpl) bind PlayerSubstitutionDataSource::class
        singleOf(::PlayerTimeHistoryFirestoreDataSourceImpl) bind PlayerTimeHistoryDataSource::class

        // Real Firestore implementations (replaces Phase 2 stubs)
        singleOf(::ClubFirestoreDataSourceImpl) bind ClubDataSource::class
        singleOf(::PlayerTimeFirestoreDataSourceImpl) bind PlayerTimeDataSource::class
        singleOf(::MatchOperationFirestoreDataSourceImpl) bind MatchOperationDataSource::class
        single<DynamicLinkDataSource> { NoOpDynamicLinkDataSource() }

        // Push notifications (FCM over APNs)
        single<FcmDataSource> { IosFcmDataSourceImpl(firestore = get()) }
        single<NotificationFunctionsDataSource> {
            NotificationFunctionsDataSourceImpl(
                httpClient = get(),
                functionsBaseUrl = functionsBaseUrl(),
                authDataSource = get(),
            )
        }
        singleOf(::IosFcmTokenProviderDataSourceImpl) bind FcmTokenProviderDataSource::class
        singleOf(::IosNotificationTopicDataSourceImpl) bind NotificationTopicDataSource::class
        singleOf(::IosNotificationPermissionDataSourceImpl) bind NotificationPermissionDataSource::class
        singleOf(::PresidentNotificationFirestoreDataSourceImpl) bind PresidentNotificationDataSource::class
        singleOf(::NotificationPreferencesFirestoreDataSourceImpl) bind NotificationPreferencesDataSource::class
        singleOf(::PendingCoachAssignmentFirestoreDataSourceImpl) bind PendingCoachAssignmentDataSource::class
    }

/**
 * Base URL of this project's Cloud Functions, derived from the Firebase app so
 * dev and prod builds each hit their own project.
 *
 * Reads the native FIROptions instead of gitlive's `Firebase.app.options`, whose iOS
 * getter force-unwraps `databaseURL` and throws because the plists have no DATABASE_URL.
 */
@OptIn(ExperimentalForeignApi::class)
private fun functionsBaseUrl(): String {
    val projectId =
        Firebase.app.ios.options.projectID
            ?: error("PROJECT_ID missing from GoogleService-Info.plist")
    return "https://us-central1-$projectId.cloudfunctions.net/"
}
