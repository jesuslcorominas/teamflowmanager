package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.AuthDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.NotificationRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NotificationFunctionsDataSourceImplTest {
    private lateinit var authDataSource: AuthDataSource

    @Before
    fun setUp() {
        authDataSource = mockk(relaxed = true)
        coEvery { authDataSource.getIdToken() } returns "id-token-123"
    }

    private fun dataSourceWith(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { respond("{}") },
    ): Pair<NotificationFunctionsDataSourceImpl, MockEngine> {
        val engine = MockEngine { request -> handler(request) }
        return NotificationFunctionsDataSourceImpl(
            HttpClient(engine),
            "https://us-central1-tfm.cloudfunctions.net/",
            authDataSource,
        ) to engine
    }

    private fun HttpRequestData.jsonBody(): JsonObject = Json.parseToJsonElement((body as TextContent).text).jsonObject

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    @Test
    fun `notify posts to notifyClubMember with the bearer token`() =
        runTest {
            val (dataSource, engine) = dataSourceWith()

            dataSource.notify(NotificationRequest.CoachAssigned(teamId = "team1"))

            val request = engine.requestHistory.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://us-central1-tfm.cloudfunctions.net/notifyClubMember", request.url.toString())
            assertEquals("Bearer id-token-123", request.headers[HttpHeaders.Authorization])
            assertEquals(json("""{"type":"ASSIGNED_AS_COACH","teamId":"team1"}"""), request.jsonBody())
        }

    @Test
    fun `notify sends only the context of each event`() =
        runTest {
            val (dataSource, engine) = dataSourceWith()

            dataSource.notify(NotificationRequest.MemberWaiting(clubId = "club1"))
            dataSource.notify(NotificationRequest.MatchStart(matchId = "m1"))
            dataSource.notify(NotificationRequest.MatchEnd(matchId = "m1", teamGoals = 2, opponentGoals = 3))
            dataSource.notify(NotificationRequest.Goal("m1", 1, 0, "12+1", isOpponentGoal = false))
            dataSource.notify(NotificationRequest.Goal("m1", 1, 1, null, isOpponentGoal = true))

            val bodies = engine.requestHistory.map { it.jsonBody() }
            assertEquals(
                listOf(
                    json("""{"type":"USER_WAITING_FOR_ASSIGNMENT","clubId":"club1"}"""),
                    json("""{"type":"MATCH_START","matchId":"m1"}"""),
                    json("""{"type":"MATCH_END","matchId":"m1","teamGoals":2,"opponentGoals":3}"""),
                    json(
                        """{"type":"GOAL","matchId":"m1","teamGoals":1,"opponentGoals":0,""" +
                            """"isOpponentGoal":false,"minuteOfPlay":"12+1"}""",
                    ),
                    json("""{"type":"GOAL","matchId":"m1","teamGoals":1,"opponentGoals":1,"isOpponentGoal":true}"""),
                ),
                bodies,
            )
        }

    @Test
    fun `notify without a signed-in user makes no request`() =
        runTest {
            coEvery { authDataSource.getIdToken() } returns null
            val (dataSource, engine) = dataSourceWith()

            dataSource.notify(NotificationRequest.MatchStart(matchId = "m1"))

            assertTrue(engine.requestHistory.isEmpty())
        }

    @Test
    fun `notify does not throw when the server rejects the request`() =
        runTest {
            val (dataSource, engine) = dataSourceWith { respondError(HttpStatusCode.Forbidden) }

            dataSource.notify(NotificationRequest.MatchStart(matchId = "m1"))

            assertEquals(1, engine.requestHistory.size)
        }

    @Test
    fun `claimDeviceToken posts the device token with the bearer token`() =
        runTest {
            val (dataSource, engine) = dataSourceWith()

            dataSource.claimDeviceToken("device-token")

            val request = engine.requestHistory.single()
            assertEquals("https://us-central1-tfm.cloudfunctions.net/claimDeviceToken", request.url.toString())
            assertEquals("Bearer id-token-123", request.headers[HttpHeaders.Authorization])
            assertEquals(json("""{"token":"device-token"}"""), request.jsonBody())
        }

    @Test(expected = IllegalStateException::class)
    fun `claimDeviceToken throws when the server rejects it`() =
        runTest {
            val (dataSource, _) = dataSourceWith { respondError(HttpStatusCode.InternalServerError) }

            dataSource.claimDeviceToken("device-token")
        }

    @Test
    fun `claimDeviceToken without a signed-in user throws and makes no request`() =
        runTest {
            coEvery { authDataSource.getIdToken() } returns null
            val (dataSource, engine) = dataSourceWith()

            val result = runCatching { dataSource.claimDeviceToken("device-token") }

            assertTrue(result.exceptionOrNull() is IllegalStateException)
            assertTrue(engine.requestHistory.isEmpty())
        }
}
