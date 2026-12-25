package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.AuthDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationAcceptance
import com.jesuslcorominas.teamflowmanager.domain.model.CoachInvitationNotFoundException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class CoachInvitationDataSourceImplTest {
    private lateinit var authDataSource: AuthDataSource

    @Before
    fun setUp() {
        authDataSource = mockk(relaxed = true)
        coEvery { authDataSource.getIdToken() } returns "id-token-123"
    }

    private fun dataSourceWith(
        baseUrl: String = "https://us-central1-tfm.cloudfunctions.net/",
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): Pair<CoachInvitationDataSourceImpl, MockEngine> {
        val engine = MockEngine { request -> handler(request) }
        val httpClient = HttpClient(engine) { install(HttpTimeout) }
        return CoachInvitationDataSourceImpl(httpClient, baseUrl, authDataSource) to engine
    }

    private suspend fun failureOf(
        dataSource: CoachInvitationDataSourceImpl,
        teamId: String? = "team-1",
    ): Throwable {
        try {
            dataSource.acceptInvitations(teamId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            return e
        }
        fail("Expected acceptInvitations to fail")
        error("unreachable")
    }

    @Test
    fun `givenTeamId_whenAcceptInvitations_thenPostsTeamIdWithTokenAndReturnsAcceptance`() =
        runTest {
            val (dataSource, engine) =
                dataSourceWith {
                    respond("""{"acceptedTeamIds":["team-1"],"skippedTeamIds":[]}""")
                }

            val result = dataSource.acceptInvitations("team-1")

            assertEquals(CoachInvitationAcceptance(listOf("team-1"), emptyList()), result)
            val request = engine.requestHistory.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://us-central1-tfm.cloudfunctions.net/acceptCoachInvitation", request.url.toString())
            assertEquals("Bearer id-token-123", request.headers[HttpHeaders.Authorization])
            assertEquals("""{"teamId":"team-1"}""", (request.body as TextContent).text)
        }

    @Test
    fun `givenNoTeamId_whenAcceptInvitations_thenPostsEmptyBodyAndReturnsBothLists`() =
        runTest {
            val (dataSource, engine) =
                dataSourceWith(baseUrl = "https://us-central1-tfm.cloudfunctions.net") {
                    respond("""{"acceptedTeamIds":["a"],"skippedTeamIds":["b"],"extra":1}""")
                }

            val result = dataSource.acceptInvitations(null)

            assertEquals(CoachInvitationAcceptance(listOf("a"), listOf("b")), result)
            val request = engine.requestHistory.single()
            assertEquals("https://us-central1-tfm.cloudfunctions.net/acceptCoachInvitation", request.url.toString())
            assertEquals("{}", (request.body as TextContent).text)
        }

    @Test
    fun `givenNoInvitationAnswer_whenAcceptInvitationsForTeam_thenThrowsCoachInvitationNotFound`() =
        runTest {
            val (dataSource, _) =
                dataSourceWith { respond("""{"error":"no-invitation"}""", HttpStatusCode.NotFound) }

            assertTrue(failureOf(dataSource) is CoachInvitationNotFoundException)
        }

    @Test
    fun `givenNotFoundWithoutCode_whenAcceptInvitations_thenThrowsIllegalState`() =
        runTest {
            val (dataSource, _) = dataSourceWith { respondError(HttpStatusCode.NotFound) }

            assertTrue(failureOf(dataSource) is IllegalStateException)
        }

    @Test
    fun `givenUnverifiedEmailAnswer_whenAcceptInvitations_thenThrowsIllegalState`() =
        runTest {
            val (dataSource, _) =
                dataSourceWith { respond("""{"error":"unverified-email"}""", HttpStatusCode.Forbidden) }

            assertTrue(failureOf(dataSource) is IllegalStateException)
        }

    @Test
    fun `givenServerError_whenAcceptInvitations_thenThrowsIllegalState`() =
        runTest {
            val (dataSource, _) =
                dataSourceWith { respond("""{"error":"internal"}""", HttpStatusCode.InternalServerError) }

            assertTrue(failureOf(dataSource, teamId = null) is IllegalStateException)
        }

    @Test
    fun `givenUnreadableSuccess_whenAcceptInvitations_thenThrowsIllegalState`() =
        runTest {
            val (dataSource, _) = dataSourceWith { respond("not json") }

            assertTrue(failureOf(dataSource) is IllegalStateException)
        }

    @Test
    fun `givenNetworkFailure_whenAcceptInvitations_thenThrowsIllegalState`() =
        runTest {
            val (dataSource, _) = dataSourceWith { throw java.io.IOException("offline") }

            assertTrue(failureOf(dataSource) is IllegalStateException)
        }

    @Test
    fun `givenNoSignedInUser_whenAcceptInvitations_thenThrowsWithoutRequest`() =
        runTest {
            coEvery { authDataSource.getIdToken() } returns null
            val (dataSource, engine) = dataSourceWith { respond("{}") }

            assertTrue(failureOf(dataSource) is IllegalStateException)
            assertTrue(engine.requestHistory.isEmpty())
        }
}
