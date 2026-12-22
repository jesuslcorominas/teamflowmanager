package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.jesuslcorominas.teamflowmanager.data.core.datasource.PlayerDataSource
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.PlayerFirestoreModel
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.toDomain
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.toFirestoreModel
import com.jesuslcorominas.teamflowmanager.domain.model.Player
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

/**
 * Firestore-based implementation of PlayerDataSource.
 */
class PlayerFirestoreDataSourceImpl(
    private val firestore: FirebaseFirestore,
    private val firebaseAuth: FirebaseAuth,
) : PlayerDataSource {
    companion object {
        private const val PLAYERS_COLLECTION = "players"
        private const val TEAMS_COLLECTION = "teams"
        private const val IMAGE_URI_FIELD = "imageUri"
    }

    private suspend fun getTeamDocumentId(): String? {
        val currentUserId = firebaseAuth.currentUser?.uid ?: return null
        return try {
            val snapshot =
                firestore.collection(TEAMS_COLLECTION)
                    .whereEqualTo("assignedCoachId", currentUserId)
                    .limit(1)
                    .get()
                    .await()
            snapshot.documents.firstOrNull()?.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private fun documentToPlayer(document: DocumentSnapshot): Player? {
        return try {
            val model = document.toObject(PlayerFirestoreModel::class.java) ?: return null
            model.copy(id = document.id).toDomain()
        } catch (_: Exception) {
            null
        }
    }

    override fun getPlayersByTeam(teamId: String): Flow<List<Player>> =
        callbackFlow {
            val listenerRegistration =
                firestore.collection(PLAYERS_COLLECTION)
                    .whereEqualTo("teamId", teamId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            trySend(emptyList())
                            return@addSnapshotListener
                        }
                        val players =
                            snapshot?.documents
                                ?.mapNotNull { documentToPlayer(it) }
                                ?.filter { !it.deleted }
                                ?: emptyList()
                        trySend(players)
                    }
            awaitClose { listenerRegistration.remove() }
        }

    override fun getAllPlayers(): Flow<List<Player>> =
        callbackFlow {
            val currentUserId = firebaseAuth.currentUser?.uid
            if (currentUserId == null) {
                trySend(emptyList())
                awaitClose { }
                return@callbackFlow
            }

            val teamDocId = getTeamDocumentId()
            if (teamDocId == null) {
                trySend(emptyList())
                awaitClose { }
                return@callbackFlow
            }

            val listenerRegistration =
                firestore.collection(PLAYERS_COLLECTION)
                    .whereEqualTo("teamId", teamDocId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            trySend(emptyList())
                            return@addSnapshotListener
                        }
                        val players =
                            snapshot?.documents
                                ?.mapNotNull { documentToPlayer(it) }
                                ?.filter { !it.deleted }
                                ?: emptyList()
                        trySend(players)
                    }

            awaitClose { listenerRegistration.remove() }
        }

    override suspend fun getPlayerById(playerId: String): Player? {
        return try {
            val snapshot =
                firestore.collection(PLAYERS_COLLECTION)
                    .document(playerId)
                    .get()
                    .await()
            if (!snapshot.exists()) return null
            documentToPlayer(snapshot)?.takeIf { !it.deleted }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun getTeamPlayersFromServer(): List<Player> {
        val currentUserId = firebaseAuth.currentUser?.uid ?: throw IllegalStateException("No signed-in user")
        val teamDocId =
            firestore.collection(TEAMS_COLLECTION)
                .whereEqualTo("assignedCoachId", currentUserId)
                .limit(1)
                .get(Source.SERVER)
                .await()
                .documents
                .firstOrNull()
                ?.id
                ?: throw IllegalStateException("Team must exist to read its players")
        return firestore.collection(PLAYERS_COLLECTION)
            .whereEqualTo("teamId", teamDocId)
            .get(Source.SERVER)
            .await()
            .documents
            .mapNotNull { documentToPlayer(it) }
            .filter { !it.deleted }
    }

    override suspend fun getCaptainPlayer(): Player? {
        val teamDocId = getTeamDocumentId() ?: return null
        return try {
            val snapshot =
                firestore.collection(PLAYERS_COLLECTION)
                    .whereEqualTo("teamId", teamDocId)
                    .whereEqualTo("isCaptain", true)
                    .limit(1)
                    .get()
                    .await()
            val document = snapshot.documents.firstOrNull() ?: return null
            documentToPlayer(document)?.takeIf { !it.deleted }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun setPlayerAsCaptain(playerId: String) {
        val teamDocId = getTeamDocumentId() ?: throw IllegalStateException("Team must exist to set captain")
        try {
            clearAllCaptains(teamDocId)
            firestore.collection(PLAYERS_COLLECTION)
                .document(playerId)
                .update("isCaptain", true)
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw e
        }
    }

    override suspend fun removePlayerAsCaptain(playerId: String) {
        try {
            firestore.collection(PLAYERS_COLLECTION)
                .document(playerId)
                .update("isCaptain", false)
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw e
        }
    }

    override suspend fun insertPlayer(player: Player): String {
        val teamDocId = getTeamDocumentId() ?: throw IllegalStateException("Team must exist to create a player")
        try {
            val docRef = firestore.collection(PLAYERS_COLLECTION).document()
            val firestoreModel = player.toFirestoreModel().copy(id = docRef.id, teamId = teamDocId)
            docRef.set(firestoreModel).await()
            return docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw e
        }
    }

    override suspend fun deletePlayer(playerId: String) {
        try {
            firestore.collection(PLAYERS_COLLECTION)
                .document(playerId)
                .update("deleted", true)
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw e
        }
    }

    override suspend fun updatePlayer(player: Player) {
        val teamDocId = getTeamDocumentId() ?: throw IllegalStateException("Team must exist to update a player")
        try {
            val docRef = firestore.collection(PLAYERS_COLLECTION).document(player.id)
            // set() replaces the whole document. Player photos are gone from the app, but account
            // deletion still needs the stored reference to remove the file, so it is carried over.
            // A failed read must abort the save: writing without it would orphan the photo.
            val storedImageUri = docRef.get().await().getString(IMAGE_URI_FIELD)
            val firestoreModel = player.toFirestoreModel().copy(id = player.id, teamId = teamDocId, imageUri = storedImageUri)
            docRef.set(firestoreModel).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw e
        }
    }

    private suspend fun clearAllCaptains(teamDocId: String) {
        val snapshot =
            firestore.collection(PLAYERS_COLLECTION)
                .whereEqualTo("teamId", teamDocId)
                .whereEqualTo("isCaptain", true)
                .get()
                .await()
        for (document in snapshot.documents) {
            val player = documentToPlayer(document) ?: continue
            if (!player.deleted) {
                firestore.collection(PLAYERS_COLLECTION)
                    .document(document.id)
                    .update("isCaptain", false)
                    .await()
            }
        }
    }

    override suspend fun getAllPlayersDirect(): List<Player> = emptyList()

    override suspend fun clearLocalData() {
        // No-op for remote data source
    }
}
