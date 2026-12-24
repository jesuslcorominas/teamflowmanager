package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ClubFirestoreDataSourceImplTest {
    private val mockFirestore = mockk<FirebaseFirestore>()
    private lateinit var dataSource: ClubFirestoreDataSourceImpl

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.d(any(), any()) } returns 0
        every { Log.e(any(), any(), any()) } returns 0

        dataSource = ClubFirestoreDataSourceImpl(mockFirestore)
    }

    @Test
    fun `givenBlankId_whenGetClubById_thenThrowsWithoutReadingFirestore`() =
        runTest {
            val error = runCatching { dataSource.getClubById(" ") }.exceptionOrNull()

            assertTrue(error is IllegalArgumentException)
            verify(exactly = 0) { mockFirestore.collection(any()) }
        }

    @Test
    fun `givenBlankIdOrName_whenUpdateClub_thenThrowsWithoutWritingFirestore`() =
        runTest {
            val blankId = runCatching { dataSource.updateClub("", "Name", null) }.exceptionOrNull()
            val blankName = runCatching { dataSource.updateClub("club-1", " ", null) }.exceptionOrNull()

            assertTrue(blankId is IllegalArgumentException)
            assertTrue(blankName is IllegalArgumentException)
            verify(exactly = 0) { mockFirestore.collection(any()) }
        }
}
