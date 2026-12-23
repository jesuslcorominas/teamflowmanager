package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.AuthDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.NotificationFunctionsDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.NotificationRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Calls the `notifyClubMember` and `claimDeviceToken` Cloud Functions with the
 * signed-in user's ID token, on Android and iOS alike.
 *
 * Written against the raw Ktor client, like the account deletion: Ktorfit is
 * generated for Android only. The body is encoded here so the call does not
 * depend on the client having content negotiation installed.
 */
internal class NotificationFunctionsDataSourceImpl(
    private val httpClient: HttpClient,
    private val functionsBaseUrl: String,
    private val authDataSource: AuthDataSource,
) : NotificationFunctionsDataSource {
    override suspend fun notify(request: NotificationRequest) {
        // Without a signed-in user there is nobody the server could authorize.
        val idToken = authDataSource.getIdToken() ?: return
        // A rejected notification is not an error for the flow that triggered it.
        post(NOTIFY_PATH, idToken, request.toJson())
    }

    override suspend fun claimDeviceToken(token: String) {
        val idToken =
            authDataSource.getIdToken()
                ?: throw IllegalStateException("No signed-in user to claim the device token")
        val response = post(CLAIM_PATH, idToken, buildJsonObject { put("token", token) })
        if (!response.status.isSuccess()) {
            throw IllegalStateException("$CLAIM_PATH returned ${response.status.value}")
        }
    }

    private suspend fun post(
        path: String,
        idToken: String,
        body: JsonObject,
    ): HttpResponse =
        httpClient.post("${functionsBaseUrl.trimEnd('/')}/$path") {
            header(HttpHeaders.Authorization, "Bearer $idToken")
            setBody(TextContent(body.toString(), ContentType.Application.Json))
        }

    private fun NotificationRequest.toJson(): JsonObject =
        buildJsonObject {
            put("type", type.key)
            when (val request = this@toJson) {
                is NotificationRequest.CoachAssigned -> put("teamId", request.teamId)
                is NotificationRequest.MemberWaiting -> put("clubId", request.clubId)
                is NotificationRequest.MatchStart -> put("matchId", request.matchId)
                is NotificationRequest.MatchEnd -> {
                    put("matchId", request.matchId)
                    put("teamGoals", request.teamGoals)
                    put("opponentGoals", request.opponentGoals)
                }
                is NotificationRequest.Goal -> {
                    put("matchId", request.matchId)
                    put("teamGoals", request.teamGoals)
                    put("opponentGoals", request.opponentGoals)
                    put("isOpponentGoal", request.isOpponentGoal)
                    request.minuteOfPlay?.let { put("minuteOfPlay", it) }
                }
            }
        }

    private companion object {
        const val NOTIFY_PATH = "notifyClubMember"
        const val CLAIM_PATH = "claimDeviceToken"
    }
}
