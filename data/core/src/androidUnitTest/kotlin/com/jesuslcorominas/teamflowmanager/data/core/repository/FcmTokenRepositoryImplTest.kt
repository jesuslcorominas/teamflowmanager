package com.jesuslcorominas.teamflowmanager.data.core.repository

import com.jesuslcorominas.teamflowmanager.data.core.datasource.FcmDataSource
import com.jesuslcorominas.teamflowmanager.data.core.datasource.NotificationFunctionsDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.FcmTokenEntry
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class FcmTokenRepositoryImplTest {
    private lateinit var fcmDataSource: FcmDataSource
    private lateinit var functionsDataSource: NotificationFunctionsDataSource
    private lateinit var repository: FcmTokenRepositoryImpl

    @Before
    fun setup() {
        fcmDataSource = mockk(relaxed = true)
        functionsDataSource = mockk(relaxed = true)
        repository = FcmTokenRepositoryImpl(fcmDataSource, functionsDataSource)
    }

    @Test
    fun `claimDeviceToken goes to the server, not to the token documents`() = runTest {
        repository.claimDeviceToken("tok")

        coVerify(exactly = 1) { functionsDataSource.claimDeviceToken("tok") }
        coVerify(exactly = 0) { fcmDataSource.deleteToken(any(), any()) }
    }

    @Test
    fun `own token documents are written, read and deleted through the token data source`() = runTest {
        val entry = FcmTokenEntry("u1_tail", "u1", "club_c1")
        coEvery { fcmDataSource.getTokenEntry("u1", "tok") } returns entry

        repository.saveToken("u1", "tok", "android", "club_c1")
        val read = repository.getTokenEntry("u1", "tok")
        repository.deleteToken("u1", "tok")

        assertEquals(entry, read)
        coVerify { fcmDataSource.saveToken("u1", "tok", "android", "club_c1") }
        coVerify { fcmDataSource.deleteToken("u1", "tok") }
    }
}
