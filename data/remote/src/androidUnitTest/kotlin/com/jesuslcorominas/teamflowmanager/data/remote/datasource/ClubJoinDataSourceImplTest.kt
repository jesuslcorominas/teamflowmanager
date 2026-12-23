package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.AuthDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.ClubAlreadyMemberException
import com.jesuslcorominas.teamflowmanager.domain.model.ClubJoin
import com.jesuslcorominas.teamflowmanager.domain.model.ClubNotFoundException
import com.jesuslcorominas.teamflowmanager.domain.model.TooManyJoinAttemptsException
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

class ClubJoinDataSourceImplTest {
    private lateinit var authDataSource: AuthDataSource

    @Before
    fun setUp() {
        authDataSource = mockk(relaxed = true)
        coEvery { authDataSource.getIdToken() } returns "id-token-123"
    }

    private fun dataSourceWith(
        baseUrl: String = "https://us-central1-tfm.cloudfunctions.net/",
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): Pair<ClubJoinDataSourceImpl, MockEngine> {
        val engine = MockEngine { request -> handler(request) }
        val httpClient = HttpClient(engine) { install(HttpTimeout) }
        return ClubJoinDataSourceImpl(httpClient, baseUrl, authDataSource) to engine
    }

    private suspend fun failureOf(
        dataSource: ClubJoinDataSourceImpl,
        code: String = "ABCD2345",
    ): Throwable {
        try {
            dataSource.joinClub(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            return e
        }
        fail("Expected joinClub to fail")
        error("unreachable")
    }

    @Test
    fun `givenSuccessfulResponse_whenJoinClub_thenPostsCodeWithTokenAndReturnsJoin`() =
        runTest {
            val (dataSource, engine) =
                dataSourceWith {
                    respond("""{"clubId":"club-1","roles":["Coach"],"linkedTeamId":"team-1"}""")
                }

            val result = dataSource.joinClub("ABCD2345")

            assertEquals(ClubJoin("club-1", listOf("Coach"), "team-1"), result)
            val request = engine.requestHistory.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://us-central1-tfm.cloudfunctions.net/joinClub", request.url.toString())
            assertEquals("Bearer id-token-123", request.headers[HttpHeaders.Authorization])
            assertEquals("""{"invitationCode":"ABCD2345"}""", (request.body as TextContent).text)
        }

    @Test
    fun `givenNoLinkedTeam_whenJoinClub_thenReturnsNullTeam`() =
        runTest {
            val (dataSource, _) =
                dataSourceWith { respond("""{"clubId":"club-1","roles":["Staff"],"linkedTeamId":null}""") }

            assertEquals(ClubJoin("club-1", listOf("Staff"), null), dataSource.joinClub("ABCD2345"))
        }

    @Test
    fun `givenNoSignedInUser_whenJoinClub_thenFailsWithoutCalling`() =
        runTest {
            coEvery { authDataSource.getIdToken() } returns null
            val (dataSource, engine) = dataSourceWith { respond("") }

            assertTrue(failureOf(dataSource) is IllegalStateException)
            assertTrue(engine.requestHistory.isEmpty())
        }

    @Test
    fun `givenNotFound_whenJoinClub_thenThrowsClubNotFound`() =
        runTest {
            val (dataSource, _) = dataSourceWith { respondError(HttpStatusCode.NotFound, """{"error":"invalid-code"}""") }

            assertTrue(failureOf(dataSource) is ClubNotFoundException)
        }

    @Test
    fun `givenConflict_whenJoinClub_thenThrowsAlreadyMember`() =
        runTest {
            val (dataSource, _) = dataSourceWith { respondError(HttpStatusCode.Conflict, """{"error":"already-member"}""") }

            assertTrue(failureOf(dataSource) is ClubAlreadyMemberException)
        }

    @Test
    fun `givenTooManyRequests_whenJoinClub_thenThrowsTooManyAttempts`() =
        runTest {
            val (dataSource, _) =
                dataSourceWith { respondError(HttpStatusCode.TooManyRequests, """{"error":"too-many-attempts"}""") }

            assertTrue(failureOf(dataSource) is TooManyJoinAttemptsException)
        }

    @Test
    fun `givenPlatformErrorWithoutFunctionBody_whenJoinClub_thenThrowsIllegalState`() =
        runTest {
            for (status in listOf(HttpStatusCode.NotFound, HttpStatusCode.Conflict, HttpStatusCode.TooManyRequests)) {
                val (dataSource, _) = dataSourceWith { respondError(status, "Rate exceeded.") }

                val error = failureOf(dataSource)

                assertTrue(error is IllegalStateException)
                assertEquals("joinClub returned ${status.value}", error.message)
            }
        }

    @Test
    fun `givenOtherErrorStatus_whenJoinClub_thenThrowsIllegalState`() =
        runTest {
            for (status in listOf(HttpStatusCode.BadRequest, HttpStatusCode.Unauthorized, HttpStatusCode.InternalServerError)) {
                val (dataSource, _) = dataSourceWith { respondError(status) }

                val error = failureOf(dataSource)

                assertTrue(error is IllegalStateException)
                assertEquals("joinClub returned ${status.value}", error.message)
            }
        }

    @Test
    fun `givenUnreadableBody_whenJoinClub_thenThrowsIllegalState`() =
        runTest {
            val (dataSource, _) = dataSourceWith { respond("not json") }

            assertTrue(failureOf(dataSource) is IllegalStateException)
        }

    @Test
    fun `givenNetworkError_whenJoinClub_thenThrowsIllegalState`() =
        runTest {
            val (dataSource, _) = dataSourceWith { throw RuntimeException("connection reset") }

            assertTrue(failureOf(dataSource) is IllegalStateException)
        }

    @Test
    fun `givenCancellation_whenJoinClub_thenPropagatesIt`() =
        runTest {
            val (dataSource, _) = dataSourceWith { throw CancellationException("cancelled") }

            try {
                dataSource.joinClub("ABCD2345")
                fail("Expected CancellationException")
            } catch (e: CancellationException) {
                // expected
            }
        }
}
