package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.AuthDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubJoinDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.ClubAlreadyMemberException
import com.jesuslcorominas.teamflowmanager.domain.model.ClubJoin
import com.jesuslcorominas.teamflowmanager.domain.model.ClubNotFoundException
import com.jesuslcorominas.teamflowmanager.domain.model.TooManyJoinAttemptsException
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
 * Calls the `joinClub` Cloud Function, which checks the invitation code and writes the
 * membership on the server.
 *
 * Written against the raw Ktor client, like [AccountDeletionDataSourceImpl]: Ktorfit is
 * generated for the Android target only. The body is built and parsed here so the call
 * works with the plain clients of both platforms.
 */
internal class ClubJoinDataSourceImpl(
    private val httpClient: HttpClient,
    private val functionsBaseUrl: String,
    private val authDataSource: AuthDataSource,
) : ClubJoinDataSource {
    companion object {
        // Longer than the shared client's default: a cold start of the function takes a few seconds.
        private const val REQUEST_TIMEOUT_MS = 30_000L
        private val json = Json { ignoreUnknownKeys = true }
    }

    @Serializable
    private data class JoinClubRequest(val invitationCode: String)

    @Serializable
    private data class JoinClubError(val error: String? = null)

    @Serializable
    private data class JoinClubResponse(
        val clubId: String,
        val roles: List<String>,
        val linkedTeamId: String? = null,
    )

    override suspend fun joinClub(invitationCode: String): ClubJoin {
        val idToken =
            authDataSource.getIdToken()
                ?: throw IllegalStateException("No signed-in user to join a club")

        val response: HttpResponse =
            try {
                httpClient.post("${functionsBaseUrl.trimEnd('/')}/joinClub") {
                    header(HttpHeaders.Authorization, "Bearer $idToken")
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(JoinClubRequest.serializer(), JoinClubRequest(invitationCode)))
                    timeout {
                        requestTimeoutMillis = REQUEST_TIMEOUT_MS
                        socketTimeoutMillis = REQUEST_TIMEOUT_MS
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw IllegalStateException("joinClub request failed", e)
            }

        if (response.status.isSuccess()) {
            val body =
                try {
                    json.decodeFromString(JoinClubResponse.serializer(), response.bodyAsText())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    throw IllegalStateException("joinClub returned an unreadable response", e)
                }
            return ClubJoin(clubId = body.clubId, roles = body.roles, linkedTeamId = body.linkedTeamId)
        }

        // Only the function's own answers are mapped: a 404 or 429 from the platform in front of
        // it (no such function, too many instances) carries a different body.
        val errorCode = errorCodeOf(response)
        throw when {
            response.status == HttpStatusCode.NotFound && errorCode == "invalid-code" ->
                ClubNotFoundException(invitationCode)
            response.status == HttpStatusCode.Conflict && errorCode == "already-member" ->
                ClubAlreadyMemberException()
            response.status == HttpStatusCode.TooManyRequests && errorCode == "too-many-attempts" ->
                TooManyJoinAttemptsException()
            else -> IllegalStateException("joinClub returned ${response.status.value}")
        }
    }

    private suspend fun errorCodeOf(response: HttpResponse): String? {
        return try {
            json.decodeFromString(JoinClubError.serializer(), response.bodyAsText()).error
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
}
