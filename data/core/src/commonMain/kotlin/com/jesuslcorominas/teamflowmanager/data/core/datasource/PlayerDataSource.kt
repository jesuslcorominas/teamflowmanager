package com.jesuslcorominas.teamflowmanager.data.core.datasource

import com.jesuslcorominas.teamflowmanager.domain.model.Player
import kotlinx.coroutines.flow.Flow

interface PlayerDataSource {
    fun getAllPlayers(): Flow<List<Player>>

    fun getPlayersByTeam(teamId: String): Flow<List<Player>>

    suspend fun getPlayerById(playerId: String): Player?

    suspend fun getCaptainPlayer(): Player?

    suspend fun setPlayerAsCaptain(playerId: String)

    suspend fun removePlayerAsCaptain(playerId: String)

    suspend fun updatePlayer(player: Player)

    suspend fun insertPlayer(player: Player): String

    suspend fun deletePlayer(playerId: String)

    /**
     * Reads the current team's active players straight from the server, skipping the cache.
     *
     * Unlike [getAllPlayers], it throws when the team or its players cannot be read instead of
     * returning an empty list, so a check built on it never passes because of a failed read.
     */
    suspend fun getTeamPlayersFromServer(): List<Player>

    /**
     * Get all players directly (not as a Flow) for migration purposes.
     * @return List of all players
     */
    suspend fun getAllPlayersDirect(): List<Player>

    /**
     * Clear all player data from local storage.
     * Only applicable for local data sources.
     */
    suspend fun clearLocalData()
}
