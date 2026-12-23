package com.jesuslcorominas.teamflowmanager.usecase

import com.jesuslcorominas.teamflowmanager.usecase.repository.FcmTokenProviderRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.FcmTokenRepository
import com.jesuslcorominas.teamflowmanager.usecase.repository.NotificationTopicRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class SyncFcmTokenUseCaseTest {

    private lateinit var fcmTokenProviderRepository: FcmTokenProviderRepository
    private lateinit var fcmTokenRepository: FcmTokenRepository
    private lateinit var notificationTopicRepository: NotificationTopicRepository
    private lateinit var useCase: SyncFcmTokenUseCaseImpl

    @Before
    fun setup() {
        fcmTokenProviderRepository = mockk(relaxed = true)
        fcmTokenRepository = mockk(relaxed = true)
        notificationTopicRepository = mockk(relaxed = true)
        useCase = SyncFcmTokenUseCaseImpl(
            fcmTokenProviderRepository,
            fcmTokenRepository,
            notificationTopicRepository,
        )
    }

    @Test
    fun `when token is empty, does nothing`() = runTest {
        coEvery { fcmTokenProviderRepository.getToken() } returns ""

        useCase("userA", "android", "club1")

        coVerify(exactly = 0) { fcmTokenRepository.claimDeviceToken(any()) }
        coVerify(exactly = 0) { fcmTokenRepository.saveToken(any(), any(), any(), any()) }
        coVerify(exactly = 0) { fcmTokenRepository.deleteToken(any(), any()) }
        coVerify(exactly = 0) { notificationTopicRepository.subscribeToClub(any()) }
        coVerify(exactly = 0) { notificationTopicRepository.unsubscribeFromRawTopic(any()) }
    }

    @Test
    fun `releases the device on the server, then saves token and subscribes to club`() = runTest {
        coEvery { fcmTokenProviderRepository.getToken() } returns "token123"

        useCase("userA", "android", "club1")

        coVerifyOrder {
            fcmTokenRepository.claimDeviceToken("token123")
            fcmTokenRepository.saveToken("userA", "token123", "android", "club_club1")
            notificationTopicRepository.subscribeToClub("club1")
        }
    }

    @Test
    fun `never reads or deletes tokens of other users`() = runTest {
        coEvery { fcmTokenProviderRepository.getToken() } returns "token123"

        useCase("userB", "android", "club2")

        coVerify(exactly = 0) { fcmTokenRepository.deleteToken(any(), any()) }
        coVerify(exactly = 0) { fcmTokenRepository.getTokenEntry(any(), any()) }
        coVerify(exactly = 0) { notificationTopicRepository.unsubscribeFromRawTopic(any()) }
    }

    @Test
    fun `when releasing the device fails, still saves token and subscribes to club`() = runTest {
        coEvery { fcmTokenProviderRepository.getToken() } returns "token123"
        coEvery { fcmTokenRepository.claimDeviceToken(any()) } throws RuntimeException("server unreachable")

        useCase("userA", "android", "club1")

        coVerify { fcmTokenRepository.saveToken("userA", "token123", "android", "club_club1") }
        coVerify { notificationTopicRepository.subscribeToClub("club1") }
    }

    @Test(expected = CancellationException::class)
    fun `when the sync is cancelled while releasing the device, the cancellation propagates`() = runTest {
        coEvery { fcmTokenProviderRepository.getToken() } returns "token123"
        coEvery { fcmTokenRepository.claimDeviceToken(any()) } throws CancellationException("cancelled")

        useCase("userA", "android", "club1")
    }

    @Test
    fun `when clubRemoteId is null, saves token without subscribing`() = runTest {
        coEvery { fcmTokenProviderRepository.getToken() } returns "token123"

        useCase("userA", "android", null)

        coVerify { fcmTokenRepository.saveToken("userA", "token123", "android", null) }
        coVerify(exactly = 0) { notificationTopicRepository.subscribeToClub(any()) }
    }
}
