package com.jesuslcorominas.teamflowmanager.usecase.repository

import com.jesuslcorominas.teamflowmanager.domain.model.Player
import kotlinx.coroutines.flow.Flow

interface PlayerRepository {
    fun getAllPlayers(): Flow<List<Player>>

    fun getPlayersByTeam(teamId: String): Flow<List<Player>>

    suspend fun getPlayerById(playerId: String): Player?

    /**
     * Reads the current team's active players straight from the server, skipping the cache.
     *
     * Unlike [getAllPlayers], it throws when the team or its players cannot be read instead of
     * returning an empty list, so a check built on it never passes because of a failed read.
     */
    suspend fun getTeamPlayersFromServer(): List<Player>

    suspend fun getCaptainPlayer(): Player?

    suspend fun addPlayer(player: Player): String

    suspend fun deletePlayer(playerId: String)

    suspend fun updatePlayer(player: Player)

    suspend fun setPlayerAsCaptain(playerId: String)

    suspend fun removePlayerAsCaptain(playerId: String)
}
