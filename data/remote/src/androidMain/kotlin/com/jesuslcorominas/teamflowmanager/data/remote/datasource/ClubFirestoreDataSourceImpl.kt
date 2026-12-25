package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubDataSource
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.ClubFirestoreModel
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.toDomain
import com.jesuslcorominas.teamflowmanager.domain.model.Club
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

/**
 * Firestore-based implementation of ClubDataSource: reads and edits club documents in the
 * "clubs" collection. Creating a club and renewing its invitation code go through
 * [ClubFunctionsDataSourceImpl].
 */
class ClubFirestoreDataSourceImpl(
    private val firestore: FirebaseFirestore,
) : ClubDataSource {
    companion object {
        private const val TAG = "ClubFirestoreDataSource"
        private const val CLUBS_COLLECTION = "clubs"
        private const val NAME_FIELD = "name"
        private const val HOME_GROUND_FIELD = "homeGround"
    }

    override suspend fun getClubById(id: String): Club? {
        require(id.isNotBlank()) { "ID cannot be blank" }

        return try {
            val document = firestore.collection(CLUBS_COLLECTION).document(id).get().await()
            if (!document.exists()) {
                Log.d(TAG, "No club found with id: $id")
                return null
            }
            val model = document.toObject(ClubFirestoreModel::class.java) ?: return null
            val modelWithId = if (model.id.isEmpty()) model.copy(id = id) else model
            Log.d(TAG, "Found club: ${modelWithId.name} (id: $id)")
            modelWithId.toDomain()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            // Only the club owner and its members can read a club; for anyone else it is not
            // available. Same behaviour as the iOS data source.
            Log.w(TAG, "Club not available for the current user (id: $id)", e)
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error getting club by id from Firestore", e)
            throw e
        }
    }

    override suspend fun updateClub(
        id: String,
        name: String,
        homeGround: String?,
    ): Club {
        require(id.isNotBlank()) { "ID cannot be blank" }
        require(name.isNotBlank()) { "Club name cannot be blank" }

        return try {
            val docRef = firestore.collection(CLUBS_COLLECTION).document(id)
            val updates =
                hashMapOf<String, Any?>(
                    NAME_FIELD to name,
                    HOME_GROUND_FIELD to homeGround,
                )
            docRef.update(updates).await()
            Log.d(TAG, "Club updated: $id, name=$name, homeGround=$homeGround")
            // Re-fetch to return authoritative state
            val updated =
                getClubById(id)
                    ?: throw IllegalStateException("Club not found after update: $id")
            updated
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error updating club in Firestore", e)
            throw e
        }
    }
}
