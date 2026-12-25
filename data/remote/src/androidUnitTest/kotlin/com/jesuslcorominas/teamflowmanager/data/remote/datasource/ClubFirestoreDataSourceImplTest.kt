package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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
        every { Log.w(any(), any<String>()) } returns 0
        every { Log.w(any(), any<String>(), any()) } returns 0
        every { Log.e(any(), any<String>()) } returns 0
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

    // --- getClubById ---

    private fun givenClubReadFails(error: Exception) {
        mockkStatic("kotlinx.coroutines.tasks.TasksKt")
        val clubsCollection = mockk<CollectionReference>()
        val clubDocRef = mockk<DocumentReference>()
        val readTask = mockk<Task<DocumentSnapshot>>()
        every { mockFirestore.collection("clubs") } returns clubsCollection
        every { clubsCollection.document("club-1") } returns clubDocRef
        every { clubDocRef.get() } returns readTask
        coEvery { readTask.await() } throws error
    }

    @Test
    fun `givenFirestoreDeniesTheRead_whenGetClubById_thenReturnsNull`() =
        runTest {
            givenClubReadFails(mockk<FirebaseFirestoreException>(relaxed = true))

            assertNull(dataSource.getClubById("club-1"))
        }

    @Test
    fun `givenANonFirestoreError_whenGetClubById_thenRethrows`() =
        runTest {
            givenClubReadFails(IllegalStateException("boom"))

            try {
                dataSource.getClubById("club-1")
                fail("Expected IllegalStateException")
            } catch (e: IllegalStateException) {
                assertEquals("boom", e.message)
            }
        }
}
