package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.PlayerTimeDataSource
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.PlayerTimeFirestoreModel
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.keepOnePlayerTimePerPlayer
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.parsePlayerTimeDocument
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.playerTimeDocumentId
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.rawData
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.toDomain
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.toFirestoreModel
import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTime
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.FirebaseFirestoreException
import dev.gitlive.firebase.firestore.where
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlin.coroutines.cancellation.CancellationException

class PlayerTimeFirestoreDataSourceImpl(
    private val firestore: FirebaseFirestore,
    private val firebaseAuth: FirebaseAuth,
) : PlayerTimeDataSource {
    companion object {
        private const val PLAYER_TIMES_COLLECTION = "playerTimes"
        private const val TEAMS_COLLECTION = "teams"
        private const val MATCHES_COLLECTION = "matches"
    }

    private suspend fun getTeamDocumentId(): String? {
        val currentUserId = firebaseAuth.currentUser?.uid ?: return null
        return try {
            val snapshot =
                firestore.collection(TEAMS_COLLECTION)
                    .where { "assignedCoachId" equalTo currentUserId }
                    .limit(1)
                    .get()
            snapshot.documents.firstOrNull()?.id
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override fun getPlayerTime(playerId: String): Flow<PlayerTime?> =
        flow {
            val currentUserId = firebaseAuth.currentUser?.uid
            if (currentUserId == null) {
                emit(null)
                return@flow
            }
            val teamDocId = getTeamDocumentId()
            if (teamDocId == null) {
                emit(null)
                return@flow
            }
            // A query instead of a document read, so a document with the legacy id is found too.
            val snapshots =
                firestore.collection(PLAYER_TIMES_COLLECTION)
                    .where { "teamId" equalTo teamDocId }
                    .where { "playerId" equalTo playerId }
                    .snapshots
            emitAll(
                snapshots.map { qs ->
                    val documents =
                        qs.documents.mapNotNull { doc ->
                            try {
                                doc.id to doc.data<PlayerTimeFirestoreModel>().toDomain()
                            } catch (_: Exception) {
                                null
                            }
                        }
                    keepOnePlayerTimePerPlayer(teamDocId, documents).firstOrNull()
                }.catch { e ->
                    if (e is FirebaseFirestoreException) emit(null) else throw e
                },
            )
        }

    /**
     * Gets player times scoped to a specific match from Firestore as a real-time Flow.
     * Documents from previous matches (matchId mismatch) are ignored automatically,
     * which prevents stale data from corrupting a new match even if deletion failed.
     *
     * Note: requires a composite Firestore index on playerTimes(teamId ASC, matchId ASC).
     */
    private suspend fun getTeamDocumentIdOrFromMatch(matchId: String): String? =
        getTeamDocumentId()
            ?: try {
                val doc = firestore.collection(MATCHES_COLLECTION).document(matchId).get()
                if (!doc.exists) {
                    null
                } else {
                    doc.rawData()?.get("teamId") as? String
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreRead("PlayerTime", "teamId lookup for match $matchId failed", e)
                null
            }

    override fun getPlayerTimesByMatch(matchId: String): Flow<List<PlayerTime>> =
        flow {
            val currentUserId = firebaseAuth.currentUser?.uid
            if (currentUserId == null) {
                emit(emptyList())
                return@flow
            }
            val teamDocId = getTeamDocumentIdOrFromMatch(matchId)
            if (teamDocId == null) {
                logFirestoreRead("PlayerTime", "team unresolved for match $matchId")
                emit(emptyList())
                return@flow
            }
            val newTimes =
                firestore.collection(PLAYER_TIMES_COLLECTION)
                    .where { "teamId" equalTo teamDocId }
                    .where { "matchId" equalTo matchId }
                    .snapshots
                    .map { qs ->
                        val documents =
                            qs.documents.mapNotNull { doc ->
                                try {
                                    parsePlayerTimeDocument(doc.rawData(), matchId)?.let { doc.id to it }
                                } catch (e: Exception) {
                                    logFirestoreRead("PlayerTime", "parse failed for doc ${doc.id}", e)
                                    null
                                }
                            }
                        keepOnePlayerTimePerPlayer(teamDocId, documents)
                    }.catch { e ->
                        logFirestoreRead("PlayerTime", "query failed", e)
                        if (e is FirebaseFirestoreException) emit(emptyList()) else throw e
                    }
            emitAll(newTimes)
        }

    override suspend fun upsertPlayerTime(playerTime: PlayerTime) {
        val teamDocId =
            getTeamDocumentId()
                ?: throw IllegalStateException("Team must exist to upsert player time")
        val docId = playerTimeDocumentId(teamDocId, playerTime.playerId)
        val model = playerTime.toFirestoreModel().copy(teamId = teamDocId)
        try {
            firestore.collection(PLAYER_TIMES_COLLECTION).document(docId).set(model)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw e
        }
    }

    override suspend fun batchUpsertPlayerTimes(playerTimes: List<PlayerTime>) {
        if (playerTimes.isEmpty()) return
        val teamDocId =
            getTeamDocumentId()
                ?: throw IllegalStateException("Team must exist to upsert player times")
        try {
            val batch = firestore.batch()
            playerTimes.forEach { playerTime ->
                val docId = playerTimeDocumentId(teamDocId, playerTime.playerId)
                val model = playerTime.toFirestoreModel().copy(teamId = teamDocId)
                val docRef = firestore.collection(PLAYER_TIMES_COLLECTION).document(docId)
                batch.set(docRef, model)
            }
            batch.commit()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw e
        }
    }

    override suspend fun deleteAllPlayerTimes() {
        val teamDocId = getTeamDocumentId() ?: return
        try {
            val snapshot =
                firestore.collection(PLAYER_TIMES_COLLECTION)
                    .where { "teamId" equalTo teamDocId }
                    .get()
            snapshot.documents.forEach { doc ->
                firestore.collection(PLAYER_TIMES_COLLECTION).document(doc.id).delete()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // best-effort
        }
    }

    override suspend fun getAllPlayerTimesDirect(): List<PlayerTime> = emptyList()

    override suspend fun clearLocalData() = Unit
}
