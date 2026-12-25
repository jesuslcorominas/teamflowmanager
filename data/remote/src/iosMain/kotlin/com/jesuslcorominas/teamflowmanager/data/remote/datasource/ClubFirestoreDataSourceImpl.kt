package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.ClubDataSource
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.ClubFirestoreModel
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.toDomain
import com.jesuslcorominas.teamflowmanager.domain.model.Club
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.FirebaseFirestoreException

/**
 * Reads and edits club documents. Creating a club and renewing its invitation code go
 * through [ClubFunctionsDataSourceImpl].
 */
class ClubFirestoreDataSourceImpl(
    private val firestore: FirebaseFirestore,
) : ClubDataSource {
    companion object {
        private const val CLUBS_COLLECTION = "clubs"
        private const val NAME_FIELD = "name"
        private const val HOME_GROUND_FIELD = "homeGround"
    }

    override suspend fun getClubById(id: String): Club? {
        require(id.isNotBlank()) { "ID cannot be blank" }
        return try {
            val doc = firestore.collection(CLUBS_COLLECTION).document(id).get()
            if (!doc.exists) return null
            doc.data<ClubFirestoreModel>().copy(id = doc.id).toDomain()
        } catch (e: FirebaseFirestoreException) {
            null
        }
    }

    override suspend fun updateClub(
        id: String,
        name: String,
        homeGround: String?,
    ): Club {
        require(id.isNotBlank()) { "ID cannot be blank" }
        require(name.isNotBlank()) { "Club name cannot be blank" }
        firestore.collection(CLUBS_COLLECTION).document(id)
            .update(mapOf(NAME_FIELD to name, HOME_GROUND_FIELD to homeGround))
        return getClubById(id)
            ?: throw IllegalStateException("Club not found after update: $id")
    }
}
