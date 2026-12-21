package com.example.game

/**
 * Architecture contract for future cloud/internet multiplayer backends.
 * Keeps game engine and UI decoupled from transport implementation.
 */
interface OnlineMatchmakingService {
    suspend fun signInPlayer(nickname: String): Result<String>
    suspend fun findQuickMatch(houseRules: HouseRules): Result<String>
    suspend fun createPrivateRoom(houseRules: HouseRules): Result<String>
    suspend fun joinPrivateRoom(roomCode: String): Result<String>
    suspend fun leaveMatch(matchId: String)
}

/**
 * Explicit unavailable implementation for offline-first builds until
 * an online game server is configured. Never fakes a connection.
 */
class UnconfiguredOnlineService : OnlineMatchmakingService {
    override suspend fun signInPlayer(nickname: String): Result<String> =
        Result.failure(IllegalStateException("Online server endpoint is not configured yet."))

    override suspend fun findQuickMatch(houseRules: HouseRules): Result<String> =
        Result.failure(IllegalStateException("Online matchmaking is coming in the next cloud release. Use Local Wi-Fi Hotspot to play friends offline right now!"))

    override suspend fun createPrivateRoom(houseRules: HouseRules): Result<String> =
        Result.failure(IllegalStateException("Online private rooms require an active server configuration."))

    override suspend fun joinPrivateRoom(roomCode: String): Result<String> =
        Result.failure(IllegalStateException("Online room joining requires an active server configuration."))

    override suspend fun leaveMatch(matchId: String) = Unit
}

/**
 * Manages 4-player Naija Whot Tournament elimination brackets.
 */
object TournamentManager {
    fun processRoundResult(state: GameState): GameState {
        val activePlayers = state.players.filter { !it.isEliminated }
        if (activePlayers.size <= 2) {
            val champion = state.winner ?: activePlayers.minByOrNull { it.cumulativeScore }
            return state.copy(
                isTournamentElimination = false,
                tournamentChampionId = champion?.id
            )
        }
        // Eliminate the active player with the highest cumulative score (never the round winner).
        val eliminatedCandidate = activePlayers
            .filter { it.id != state.winnerId }
            .maxByOrNull { it.cumulativeScore }
            ?: return state

        val updated = state.players.map {
            if (it.id == eliminatedCandidate.id) it.copy(isEliminated = true) else it
        }
        return state.copy(
            players = updated,
            isTournamentElimination = true,
            eliminatedPlayerName = eliminatedCandidate.name
        )
    }
}
