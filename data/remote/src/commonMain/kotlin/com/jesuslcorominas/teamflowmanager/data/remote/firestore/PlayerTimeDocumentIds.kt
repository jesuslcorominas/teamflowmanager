package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import com.jesuslcorominas.teamflowmanager.domain.model.PlayerTime

/**
 * Document id of a player's current time: one document per team and player.
 */
fun playerTimeDocumentId(
    teamId: String,
    playerId: String,
): String = "${teamId}_$playerId"

/**
 * Id that app versions before [playerTimeDocumentId] used. Those documents are still read, so a
 * match in progress while the app updates keeps its times, but never written.
 */
fun legacyPlayerTimeDocumentId(playerId: String): String = "player_$playerId"

/**
 * Keeps one player time per player when both the current and the legacy document exist,
 * preferring the one with the current id. Order follows the first appearance of each player.
 *
 * @param documents pairs of document id and parsed player time.
 */
fun keepOnePlayerTimePerPlayer(
    teamId: String,
    documents: List<Pair<String, PlayerTime>>,
): List<PlayerTime> =
    documents
        .groupBy { (_, playerTime) -> playerTime.playerId }
        .map { (playerId, samePlayer) ->
            val current = playerTimeDocumentId(teamId, playerId)
            (samePlayer.firstOrNull { (id, _) -> id == current } ?: samePlayer.first()).second
        }
