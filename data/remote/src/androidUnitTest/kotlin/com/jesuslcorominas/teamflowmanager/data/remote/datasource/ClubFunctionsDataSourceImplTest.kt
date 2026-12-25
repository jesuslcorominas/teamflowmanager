package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.AuthDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.Club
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

class ClubFunctionsDataSourceImplTest {
    private lateinit var authDataSource: AuthDataSource

    @Before
    fun setUp() {
        authDataSource = mockk(relaxed = true)
        coEvery { authDataSource.getIdToken() } returns "id-token-123"
    }

    private fun dataSourceWith(
        baseUrl: String = "https://us-central1-tfm.cloudfunctions.net/",
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): Pair<ClubFunctionsDataSourceImpl, MockEngine> {
        val engine = MockEngine { request -> handler(request) }
        val httpClient = HttpClient(engine) { install(HttpTimeout) }
        return ClubFunctionsDataSourceImpl(httpClient, baseUrl, authDataSource) to engine
    }

    private suspend fun failureOf(block: suspend () -> Unit): Throwable {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            return e
        }
        fail("Expected the call to fail")
        error("unreachable")
    }

    @Test
    fun `givenSuccessfulResponse_whenCreateClub_thenPostsNameWithTokenAndReturnsClub`() =
        runTest {
            val (dataSource, engine) =
                dataSourceWith {
                    respond("""{"id":"club-1","ownerId":"user-1","name":"My Club","invitationCode":"ABCD2345"}""")
                }

            val result = dataSource.createClub("My Club")

            assertEquals(Club("club-1", "user-1", "My Club", "ABCD2345"), result)
            val request = engine.requestHistory.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://us-central1-tfm.cloudfunctions.net/createClub", request.url.toString())
            assertEquals("Bearer id-token-123", request.headers[HttpHeaders.Authorization])
            assertEquals("""{"name":"My Club"}""", (request.body as TextContent).text)
        }

    @Test
    fun `givenSuccessfulResponse_whenRegenerateInvitationCode_thenPostsClubIdAndReturnsCode`() =
        runTest {
            val (dataSource, engine) = dataSourceWith { respond("""{"invitationCode":"NEWC2345"}""") }

            val result = dataSource.regenerateInvitationCode("club-1")

            assertEquals("NEWC2345", result)
            val request = engine.requestHistory.single()
            assertEquals(
                "https://us-central1-tfm.cloudfunctions.net/regenerateInvitationCode",
                request.url.toString(),
            )
            assertEquals("Bearer id-token-123", request.headers[HttpHeaders.Authorization])
            assertEquals("""{"clubId":"club-1"}""", (request.body as TextContent).text)
        }

    @Test
    fun `givenNoSignedInUser_whenCalled_thenThrowsWithoutRequest`() =
        runTest {
            coEvery { authDataSource.getIdToken() } returns null
            val (dataSource, engine) = dataSourceWith { respond("{}") }

            val createError = failureOf { dataSource.createClub("My Club") }
            val regenerateError = failureOf { dataSource.regenerateInvitationCode("club-1") }

            assertTrue(createError is IllegalStateException)
            assertTrue(regenerateError is IllegalStateException)
            assertTrue(engine.requestHistory.isEmpty())
        }

    @Test
    fun `givenErrorStatus_whenCalled_thenThrowsIllegalState`() =
        runTest {
            for (status in listOf(HttpStatusCode.BadRequest, HttpStatusCode.Forbidden, HttpStatusCode.InternalServerError)) {
                val (dataSource, _) = dataSourceWith { respondError(status, """{"error":"forbidden"}""") }

                val createError = failureOf { dataSource.createClub("My Club") }
                val regenerateError = failureOf { dataSource.regenerateInvitationCode("club-1") }

                assertTrue(createError is IllegalStateException)
                assertTrue(regenerateError is IllegalStateException)
            }
        }

    @Test
    fun `givenUnreadableResponse_whenCalled_thenThrowsIllegalState`() =
        runTest {
            val (dataSource, _) = dataSourceWith { respond("not json") }

            assertTrue(failureOf { dataSource.createClub("My Club") } is IllegalStateException)
            assertTrue(failureOf { dataSource.regenerateInvitationCode("club-1") } is IllegalStateException)
        }

    @Test
    fun `givenNetworkFailure_whenCalled_thenThrowsIllegalState`() =
        runTest {
            val (dataSource, _) = dataSourceWith { throw java.io.IOException("offline") }

            assertTrue(failureOf { dataSource.createClub("My Club") } is IllegalStateException)
        }
}
