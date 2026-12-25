package com.jesuslcorominas.teamflowmanager.data.remote.di

import com.google.firebase.Firebase
import com.google.firebase.app
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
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
import com.jesuslcorominas.teamflowmanager.data.remote.api.ShortLinkApi
import com.jesuslcorominas.teamflowmanager.data.remote.api.createShortLinkApi
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.AccountDeletionDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.AndroidFcmDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.ClubFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.ClubFunctionsDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.ClubJoinDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.ClubMemberFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.CoachInvitationDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.FcmNotificationTopicDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.FcmTokenProviderDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.FirebaseAuthDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.FirebaseDynamicLinkDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.FirestoreTimeProvider
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.GoalFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.MatchFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.MatchOperationFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.NotificationFunctionsDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.NotificationPermissionDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.NotificationPreferencesFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PendingCoachAssignmentFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PlayerFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PlayerSubstitutionFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PlayerTimeFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PlayerTimeHistoryFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.PresidentNotificationFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.datasource.TeamFirestoreDataSourceImpl
import com.jesuslcorominas.teamflowmanager.data.remote.transaction.FirestoreTransactionRunner
import com.jesuslcorominas.teamflowmanager.domain.utils.TimeProvider
import com.jesuslcorominas.teamflowmanager.domain.utils.TransactionRunner
import de.jensklingenberg.ktorfit.Ktorfit
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.koin.android.ext.koin.androidApplication
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal val firebaseModule =
    module {
        single { FirebaseAuth.getInstance() }
        single { FirebaseFirestore.getInstance() }
        singleOf(::FirebaseAuthDataSourceImpl) bind AuthDataSource::class
        single<FcmDataSource> { AndroidFcmDataSourceImpl(get()) }
        singleOf(::FcmTokenProviderDataSourceImpl) bind FcmTokenProviderDataSource::class
        singleOf(::FcmNotificationTopicDataSourceImpl) bind NotificationTopicDataSource::class
        single<NotificationPermissionDataSource> { NotificationPermissionDataSourceImpl(androidApplication()) }
        single<DynamicLinkDataSource> {
            FirebaseDynamicLinkDataSourceImpl(shortLinkApi = get())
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
        single<NotificationFunctionsDataSource> {
            NotificationFunctionsDataSourceImpl(
                httpClient = get(),
                functionsBaseUrl = functionsBaseUrl(),
                authDataSource = get(),
            )
        }
        singleOf(::FirestoreTimeProvider) bind TimeProvider::class
        singleOf(::FirestoreTransactionRunner) bind TransactionRunner::class
    }

internal val firestoreDataSourceModule =
    module {
        singleOf(::PlayerFirestoreDataSourceImpl) bind PlayerDataSource::class
        singleOf(::TeamFirestoreDataSourceImpl) bind TeamDataSource::class
        singleOf(::ClubFirestoreDataSourceImpl) bind ClubDataSource::class
        singleOf(::ClubMemberFirestoreDataSourceImpl) bind ClubMemberDataSource::class
        singleOf(::MatchFirestoreDataSourceImpl) bind MatchDataSource::class
        singleOf(::MatchOperationFirestoreDataSourceImpl) bind MatchOperationDataSource::class
        singleOf(::GoalFirestoreDataSourceImpl) bind GoalDataSource::class
        singleOf(::PlayerSubstitutionFirestoreDataSourceImpl) bind PlayerSubstitutionDataSource::class
        singleOf(::PlayerTimeFirestoreDataSourceImpl) bind PlayerTimeDataSource::class
        singleOf(::PlayerTimeHistoryFirestoreDataSourceImpl) bind PlayerTimeHistoryDataSource::class
        singleOf(::PendingCoachAssignmentFirestoreDataSourceImpl) bind PendingCoachAssignmentDataSource::class
        singleOf(::PresidentNotificationFirestoreDataSourceImpl) bind PresidentNotificationDataSource::class
        singleOf(::NotificationPreferencesFirestoreDataSourceImpl) bind NotificationPreferencesDataSource::class
    }

internal val ktorfitModule =
    module {
        single {
            Json {
                ignoreUnknownKeys = true
                isLenient = true
                prettyPrint = true
            }
        }
        single {
            HttpClient(OkHttp) {
                install(HttpTimeout) {
                    requestTimeoutMillis = 5_000
                    connectTimeoutMillis = 3_000
                    socketTimeoutMillis = 5_000
                }
                install(ContentNegotiation) {
                    json(get())
                }
                install(Logging) {
                    logger =
                        object : Logger {
                            override fun log(message: String) {
                                println("Ktor HTTP Client: $message")
                            }
                        }
                    level = LogLevel.INFO
                }
            }
        }
        single {
            Ktorfit
                .Builder()
                .httpClient(get<HttpClient>())
                .baseUrl(functionsBaseUrl())
                .build()
        }
        single<ShortLinkApi> {
            get<Ktorfit>().createShortLinkApi()
        }
    }

/**
 * Base URL of this project's Cloud Functions, derived from the Firebase app so
 * dev and prod flavors each hit their own project without a build-config knob.
 */
private fun functionsBaseUrl(): String = "https://us-central1-${Firebase.app.options.projectId}.cloudfunctions.net/"

actual val dataRemoteModule: Module =
    module {
        includes(firebaseModule, firestoreDataSourceModule, ktorfitModule)
    }
