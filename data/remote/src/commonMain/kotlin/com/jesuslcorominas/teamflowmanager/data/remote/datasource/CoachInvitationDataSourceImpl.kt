package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.AuthDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.CoachInvitationDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationAcceptance
import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationNotFoundException
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

/**
 * Calls the `acceptCoachInvitation` Cloud Function, which matches the signed-in user's verified
 * email with the pending coach assignments and writes the team and the membership on the server.
 *
 * Written against the raw Ktor client, like [ClubJoinDataSourceImpl]: Ktorfit is generated for
 * the Android target only.
 */
internal class CoachInvitationDataSourceImpl(
    private val httpClient: HttpClient,
    private val functionsBaseUrl: String,
    private val authDataSource: AuthDataSource,
) : CoachInvitationDataSource {
    companion object {
        // Longer than the shared client's default: a cold start of the function takes a few seconds.
        private const val REQUEST_TIMEOUT_MS = 30_000L
        private val json = Json { ignoreUnknownKeys = true }
    }

    @Serializable
    private data class AcceptRequest(val teamId: String? = null)

    @Serializable
    private data class AcceptError(val error: String? = null)

    @Serializable
    private data class AcceptResponse(
        val acceptedTeamIds: List<String> = emptyList(),
        val skippedTeamIds: List<String> = emptyList(),
    )

    override suspend fun acceptInvitations(teamId: String?): CoachInvitationAcceptance {
        val idToken =
            authDataSource.getIdToken()
                ?: throw IllegalStateException("No signed-in user to accept a coach invitation")

        val response: HttpResponse =
            try {
                httpClient.post("${functionsBaseUrl.trimEnd('/')}/acceptCoachInvitation") {
                    header(HttpHeaders.Authorization, "Bearer $idToken")
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(AcceptRequest.serializer(), AcceptRequest(teamId)))
                    timeout {
                        requestTimeoutMillis = REQUEST_TIMEOUT_MS
                        socketTimeoutMillis = REQUEST_TIMEOUT_MS
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw IllegalStateException("acceptCoachInvitation request failed", e)
            }

        if (response.status.isSuccess()) {
            val body =
                try {
                    json.decodeFromString(AcceptResponse.serializer(), response.bodyAsText())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    throw IllegalStateException("acceptCoachInvitation returned an unreadable response", e)
                }
            return CoachInvitationAcceptance(body.acceptedTeamIds, body.skippedTeamIds)
        }

        // Only the function's own answer is mapped: a 404 from the platform in front of it
        // (no such function) carries a different body.
        val errorCode = errorCodeOf(response)
        throw when {
            teamId != null && response.status == HttpStatusCode.NotFound && errorCode == "no-invitation" ->
                CoachInvitationNotFoundException(teamId)
            else -> IllegalStateException("acceptCoachInvitation returned ${response.status.value}")
        }
    }

    private suspend fun errorCodeOf(response: HttpResponse): String? {
        return try {
            json.decodeFromString(AcceptError.serializer(), response.bodyAsText()).error
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
}
