package com.jesuslcorominas.teamflowmanager.data.core.repository

import com.jesuslcorominas.teamflowmanager.data.core.datasource.NotificationFunctionsDataSource
import com.jesuslcorominas.teamflowmanager.domain.model.NotificationRequest
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class FcmNotificationRepositoryImplTest {
    private lateinit var dataSource: NotificationFunctionsDataSource
    private lateinit var repository: FcmNotificationRepositoryImpl

    @Before
    fun setup() {
        dataSource = mockk(relaxed = true)
        repository = FcmNotificationRepositoryImpl(dataSource)
    }

    @Test
    fun `givenRequest_whenSend_thenItIsPassedToTheServerUnchanged`() = runTest {
        val request = NotificationRequest.Goal("match1", 2, 1, "22", isOpponentGoal = false)

        repository.send(request)

        coVerify(exactly = 1) { dataSource.notify(request) }
    }
}
