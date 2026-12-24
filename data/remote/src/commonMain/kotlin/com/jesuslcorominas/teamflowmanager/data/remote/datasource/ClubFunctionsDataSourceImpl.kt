package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.AuthDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubFunctionsDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.Club
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

/**
 * Calls the `createClub` and `regenerateInvitationCode` Cloud Functions: the server picks
 * the club id and an invitation code no other club has.
 *
 * Written against the raw Ktor client, like [ClubJoinDataSourceImpl]: Ktorfit is generated
 * for the Android target only. The body is built and parsed here so the call works with the
 * plain clients of both platforms.
 */
internal class ClubFunctionsDataSourceImpl(
    private val httpClient: HttpClient,
    private val functionsBaseUrl: String,
    private val authDataSource: AuthDataSource,
) : ClubFunctionsDataSource {
    companion object {
        // Longer than the shared client's default: a cold start of the function takes a few seconds.
        private const val REQUEST_TIMEOUT_MS = 30_000L
        private const val CREATE_CLUB = "createClub"
        private const val REGENERATE_CODE = "regenerateInvitationCode"
        private val json = Json { ignoreUnknownKeys = true }
    }

    @Serializable
    private data class CreateClubRequest(val name: String)

    @Serializable
    private data class CreateClubResponse(
        val id: String,
        val ownerId: String,
        val name: String,
        val invitationCode: String,
    )

    @Serializable
    private data class RegenerateCodeRequest(val clubId: String)

    @Serializable
    private data class RegenerateCodeResponse(val invitationCode: String)

    override suspend fun createClub(name: String): Club {
        val body =
            call(
                function = CREATE_CLUB,
                payload = json.encodeToString(CreateClubRequest.serializer(), CreateClubRequest(name)),
                responseSerializer = CreateClubResponse.serializer(),
            )
        return Club(
            id = body.id,
            ownerId = body.ownerId,
            name = body.name,
            invitationCode = body.invitationCode,
        )
    }

    override suspend fun regenerateInvitationCode(clubId: String): String =
        call(
            function = REGENERATE_CODE,
            payload = json.encodeToString(RegenerateCodeRequest.serializer(), RegenerateCodeRequest(clubId)),
            responseSerializer = RegenerateCodeResponse.serializer(),
        ).invitationCode

    private suspend fun <T> call(
        function: String,
        payload: String,
        responseSerializer: KSerializer<T>,
    ): T {
        val idToken =
            authDataSource.getIdToken()
                ?: throw IllegalStateException("No signed-in user to call $function")

        val response: HttpResponse =
            try {
                httpClient.post("${functionsBaseUrl.trimEnd('/')}/$function") {
                    header(HttpHeaders.Authorization, "Bearer $idToken")
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                    timeout {
                        requestTimeoutMillis = REQUEST_TIMEOUT_MS
                        socketTimeoutMillis = REQUEST_TIMEOUT_MS
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw IllegalStateException("$function request failed", e)
            }

        if (!response.status.isSuccess()) {
            throw IllegalStateException("$function returned ${response.status.value}")
        }

        return try {
            json.decodeFromString(responseSerializer, response.bodyAsText())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException("$function returned an unreadable response", e)
        }
    }
}
