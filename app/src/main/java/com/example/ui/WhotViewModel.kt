package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhotApplication
import com.example.data.AchievementEntity
import com.example.data.AppPreferences
import com.example.data.CardBackTheme
import com.example.data.MatchHistoryEntity
import com.example.data.PlayerProfileEntity
import com.example.data.TableTheme
import com.example.game.AiDifficulty
import com.example.game.AnnouncementType
import com.example.game.GameMode
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.HouseRules
import com.example.game.MoveResult
import com.example.game.PlayerState
import com.example.game.SoundHint
import com.example.game.TournamentManager
import com.example.game.UnconfiguredOnlineService
import com.example.game.WhotAi
import com.example.game.WhotEngine
import com.example.game.WhotShape
import com.example.network.LanConnectionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WhotViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhotApplication
    private val repository = app.repository
    private val settings = app.settingsDataStore
    val soundEngine = app.soundEngine
    val networkManager = app.networkManager
    private val onlineService = UnconfiguredOnlineService()

    val profile: StateFlow<PlayerProfileEntity> = repository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerProfileEntity())
        .let { flow ->
            val out = MutableStateFlow(PlayerProfileEntity())
            viewModelScope.launch {
                flow.collect { if (it != null) out.value = it }
            }
            out.asStateFlow()
        }

    val recentMatches: StateFlow<List<MatchHistoryEntity>> = repository.recentMatches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val achievements: StateFlow<List<AchievementEntity>> = repository.achievements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<AppPreferences> = settings.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val lanState: StateFlow<LanConnectionState> = networkManager.connectionState
    val localNetworkPlayerId: StateFlow<String?> = networkManager.localPlayerId

    private val _localGameState = MutableStateFlow<GameState?>(null)
    val activeGameState: StateFlow<GameState?> = _localGameState.asStateFlow()

    private val _isLanSession = MutableStateFlow(false)
    val isLanSession: StateFlow<Boolean> = _isLanSession.asStateFlow()

    private val _feedbackMessage = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val feedbackMessage: SharedFlow<String> = _feedbackMessage.asSharedFlow()

    private val _onlineStatus = MutableStateFlow<String?>(null)
    val onlineStatus: StateFlow<String?> = _onlineStatus.asStateFlow()

    private val _localPlayerId = MutableStateFlow("local_human")
    val localPlayerId: StateFlow<String> = _localPlayerId.asStateFlow()

    private var aiTurnJob: Job? = null
    private var lastRecordedGameId: String? = null
    private var lastPlayedBannerId: Long = -1L

    init {
        viewModelScope.launch {
            preferences.collect { pref ->
                soundEngine.sfxEnabled = pref.sfxEnabled
                soundEngine.sfxVolume = pref.sfxVolume
                soundEngine.hapticsEnabled = pref.hapticsEnabled
            }
        }
        viewModelScope.launch {
            networkManager.gameState.collect { lanGame ->
                if (_isLanSession.value && lanGame != null) {
                    _localGameState.value = lanGame
                    networkManager.localPlayerId.value?.let { _localPlayerId.value = it }
                    val bannerId = lanGame.lastActionBanner?.id ?: -1L
                    if (bannerId > lastPlayedBannerId) {
                        lastPlayedBannerId = bannerId
                        if (lanGame.phase == GamePhase.ROUND_OVER) {
                            handleRoundOverStats(lanGame)
                        } else {
                            soundEngine.playSound(SoundHint.CARD_PLAY)
                        }
                    }
                    networkManager.updateHostAiTurnIfNeeded(lanGame)
                }
            }
        }
        viewModelScope.launch {
            networkManager.toastErrors.collect { err ->
                _feedbackMessage.tryEmit(err)
            }
        }
    }

    // --- STARTING GAMES ---

    fun startSinglePlayerGame(
        mode: GameMode,
        opponentCount: Int = 1,
        difficulty: AiDifficulty = AiDifficulty.NORMAL,
        customRules: HouseRules? = null
    ) {
        aiTurnJob?.cancel()
        networkManager.stopAll()
        _isLanSession.value = false
        _localPlayerId.value = "local_human"
        lastRecordedGameId = null
        lastPlayedBannerId = -1L

        val p = profile.value
        val aiNames = listOf("Adaeze", "Emeka", "Zainab")
        val human = PlayerState(
            id = "local_human",
            name = p.nickname.ifEmpty { "You" },
            avatarIndex = p.avatarIndex,
            isAi = false,
            isHost = true
        )
        val count = when (mode) {
            GameMode.TOURNAMENT -> 3
            GameMode.PRACTICE -> 1
            else -> opponentCount.coerceIn(1, 3)
        }
        val opponents = (0 until count).map { idx ->
            PlayerState(
                id = "ai_${idx + 1}",
                name = aiNames[idx % aiNames.size],
                avatarIndex = (idx + 1) % 4,
                isAi = true,
                difficulty = if (mode == GameMode.PRACTICE) AiDifficulty.EASY else difficulty
            )
        }
        val rules = customRules ?: preferences.value.houseRules
        val state = WhotEngine.startNewGame(
            players = listOf(human) + opponents,
            mode = mode,
            houseRules = rules
        )
        _localGameState.value = state
        soundEngine.playSound(SoundHint.CARD_DEAL)
        scheduleAiTurnIfNeeded(state)
    }

    fun startNextTournamentRound() {
        val prev = _localGameState.value ?: return
        val rules = prev.houseRules
        if (prev.tournamentChampionId != null) {
            startSinglePlayerGame(GameMode.TOURNAMENT, 3, AiDifficulty.NORMAL, rules)
            return
        }
        val nextState = WhotEngine.startNewGame(
            players = prev.players,
            mode = GameMode.TOURNAMENT,
            houseRules = rules,
            roundNumber = prev.roundNumber + 1
        )
        lastRecordedGameId = null
        _localGameState.value = nextState
        soundEngine.playSound(SoundHint.CARD_DEAL)
        scheduleAiTurnIfNeeded(nextState)
    }

    fun rematchCurrentGame() {
        if (_isLanSession.value) {
            networkManager.hostRematch()
            return
        }
        val prev = _localGameState.value ?: return
        if (prev.mode == GameMode.TOURNAMENT) {
            startNextTournamentRound()
            return
        }
        val nextState = WhotEngine.startNewGame(
            players = prev.players.map { it.copy(isEliminated = false) },
            mode = prev.mode,
            houseRules = prev.houseRules,
            roundNumber = prev.roundNumber + 1
        )
        lastRecordedGameId = null
        _localGameState.value = nextState
        soundEngine.playSound(SoundHint.CARD_DEAL)
        scheduleAiTurnIfNeeded(nextState)
    }

    fun leaveGame() {
        aiTurnJob?.cancel()
        if (_isLanSession.value) {
            networkManager.stopAll()
            _isLanSession.value = false
        }
        _localGameState.value = null
    }

    // --- PLAYER ACTIONS ---

    fun playCard(cardId: String) {
        val state = _localGameState.value ?: return
        if (_isLanSession.value) {
            networkManager.sendPlayCard(cardId)
            return
        }
        when (val result = WhotEngine.playCard(state, _localPlayerId.value, cardId)) {
            is MoveResult.Success -> {
                soundEngine.playSound(result.soundHint)
                applyLocalState(result.state)
            }
            is MoveResult.Invalid -> {
                _feedbackMessage.tryEmit(result.reason)
                soundEngine.playSound(SoundHint.PENALTY)
            }
        }
    }

    fun chooseWhotShape(shape: WhotShape) {
        val state = _localGameState.value ?: return
        if (_isLanSession.value) {
            networkManager.sendChooseWhotShape(shape)
            return
        }
        when (val result = WhotEngine.chooseWhotShape(state, _localPlayerId.value, shape)) {
            is MoveResult.Success -> {
                soundEngine.playSound(result.soundHint)
                applyLocalState(result.state)
            }
            is MoveResult.Invalid -> _feedbackMessage.tryEmit(result.reason)
        }
    }

    fun drawMarket() {
        val state = _localGameState.value ?: return
        if (_isLanSession.value) {
            networkManager.sendDrawMarket()
            return
        }
        when (val result = WhotEngine.drawFromMarket(state, _localPlayerId.value)) {
            is MoveResult.Success -> {
                soundEngine.playSound(result.soundHint)
                applyLocalState(result.state)
            }
            is MoveResult.Invalid -> _feedbackMessage.tryEmit(result.reason)
        }
    }

    fun announce(type: AnnouncementType) {
        val state = _localGameState.value ?: return
        if (_isLanSession.value) {
            networkManager.sendAnnouncement(type)
            return
        }
        when (val result = WhotEngine.makeAnnouncement(state, _localPlayerId.value, type)) {
            is MoveResult.Success -> {
                soundEngine.playSound(SoundHint.ANNOUNCEMENT)
                _localGameState.value = result.state
            }
            is MoveResult.Invalid -> _feedbackMessage.tryEmit(result.reason)
        }
    }

    private fun applyLocalState(next: GameState) {
        val processed = if (next.phase == GamePhase.ROUND_OVER && next.mode == GameMode.TOURNAMENT) {
            TournamentManager.processRoundResult(next)
        } else {
            next
        }
        _localGameState.value = processed
        if (processed.phase == GamePhase.ROUND_OVER) {
            handleRoundOverStats(processed)
        } else {
            scheduleAiTurnIfNeeded(processed)
        }
    }

    private fun scheduleAiTurnIfNeeded(state: GameState) {
        aiTurnJob?.cancel()
        if (state.phase != GamePhase.PLAYING) return
        val current = state.currentPlayer
        if (!current.isAi) return

        aiTurnJob = viewModelScope.launch {
            delay(880L)
            val latest = _localGameState.value ?: return@launch
            if (latest.phase != GamePhase.PLAYING || !latest.currentPlayer.isAi) return@launch
            val decision = WhotAi.chooseMove(latest, latest.currentPlayerIndex)
            var working = latest
            decision.announcement?.let { ann ->
                val annRes = WhotEngine.makeAnnouncement(working, working.currentPlayer.id, ann)
                if (annRes is MoveResult.Success) {
                    working = annRes.state
                    _localGameState.value = working
                    soundEngine.playSound(SoundHint.ANNOUNCEMENT)
                    delay(420L)
                }
            }
            val result = if (decision.cardId != null) {
                WhotEngine.playCard(working, working.currentPlayer.id, decision.cardId, decision.chosenShape)
            } else {
                WhotEngine.drawFromMarket(working, working.currentPlayer.id)
            }
            if (result is MoveResult.Success) {
                soundEngine.playSound(result.soundHint)
                applyLocalState(result.state)
            }
        }
    }

    private fun handleRoundOverStats(state: GameState) {
        if (lastRecordedGameId == state.gameId) return
        lastRecordedGameId = state.gameId
        val localId = _localPlayerId.value
        val humanWon = state.winnerId == localId
        val isChampion = state.tournamentChampionId == localId
        val human = state.players.firstOrNull { it.id == localId }
        val opps = state.players.filter { it.id != localId }.joinToString(", ") { it.name }

        soundEngine.playSound(if (humanWon) SoundHint.VICTORY else SoundHint.DEFEAT)
        viewModelScope.launch {
            repository.recordMatchResult(
                mode = state.mode.label,
                opponentSummary = opps.ifEmpty { "Opponents" },
                won = humanWon,
                remainingCards = human?.cardCount ?: 0,
                isTournamentChampion = isChampion
            )
        }
    }

    // --- LOCAL MULTIPLAYER CONTROLS ---

    fun hostLocalRoom(roomName: String, maxPlayers: Int, rules: HouseRules) {
        val p = profile.value
        _isLanSession.value = true
        lastRecordedGameId = null
        lastPlayedBannerId = -1L
        networkManager.startHosting(
            roomName = roomName,
            hostNickname = p.nickname,
            hostAvatarIndex = p.avatarIndex,
            maxPlayers = maxPlayers,
            houseRules = rules
        )
    }

    fun startDiscovery() {
        _isLanSession.value = true
        networkManager.startDiscovery()
    }

    fun joinLocalRoom(hostIp: String, port: Int = 45455) {
        val p = profile.value
        _isLanSession.value = true
        lastRecordedGameId = null
        lastPlayedBannerId = -1L
        networkManager.joinRoom(
            hostIp = hostIp,
            port = port,
            nickname = p.nickname,
            avatarIndex = p.avatarIndex
        )
    }

    fun startHostedMatch(fillWithAi: Boolean) {
        networkManager.hostStartMatch(fillWithAi)
    }

    fun cancelLan() {
        networkManager.stopAll()
        _isLanSession.value = false
    }

    // --- ONLINE ARCHITECTURE STATUS ---

    fun tryOnlineQuickMatch() {
        viewModelScope.launch {
            val res = onlineService.findQuickMatch(preferences.value.houseRules)
            _onlineStatus.value = res.exceptionOrNull()?.message
        }
    }

    // --- PROFILE, CUSTOMIZATION, SETTINGS ---

    fun updateProfile(nickname: String, avatarIndex: Int) {
        viewModelScope.launch {
            repository.updateNicknameAndAvatar(nickname, avatarIndex)
            _feedbackMessage.tryEmit("Profile saved!")
        }
    }

    fun selectOrBuyCardBack(theme: CardBackTheme) {
        viewModelScope.launch {
            val owned = profile.value.unlockedCardBacks.split(",").contains(theme.code) || theme.cost == 0
            if (owned) {
                settings.updateCardBack(theme)
                soundEngine.playButtonClick()
            } else {
                val ok = repository.unlockCardBack(theme.code, theme.cost)
                if (ok) {
                    settings.updateCardBack(theme)
                    soundEngine.playSound(SoundHint.ANNOUNCEMENT)
                    _feedbackMessage.tryEmit("Unlocked ${theme.label}!")
                } else {
                    _feedbackMessage.tryEmit("Need ${theme.cost} coins to unlock ${theme.label}.")
                }
            }
        }
    }

    fun selectOrBuyTable(theme: TableTheme) {
        viewModelScope.launch {
            val owned = profile.value.unlockedTables.split(",").contains(theme.code) || theme.cost == 0
            if (owned) {
                settings.updateTableTheme(theme)
                soundEngine.playButtonClick()
            } else {
                val ok = repository.unlockTable(theme.code, theme.cost)
                if (ok) {
                    settings.updateTableTheme(theme)
                    soundEngine.playSound(SoundHint.ANNOUNCEMENT)
                    _feedbackMessage.tryEmit("Unlocked ${theme.label}!")
                } else {
                    _feedbackMessage.tryEmit("Need ${theme.cost} coins to unlock ${theme.label}.")
                }
            }
        }
    }

    fun setCardFaceCream(isCream: Boolean) {
        viewModelScope.launch { settings.updateCardFaceCream(isCream) }
    }

    fun updateAudioSettings(
        sfxEnabled: Boolean? = null,
        sfxVolume: Float? = null,
        musicEnabled: Boolean? = null,
        musicVolume: Float? = null,
        hapticsEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            settings.updateAudio(sfxEnabled, sfxVolume, musicEnabled, musicVolume, hapticsEnabled)
        }
    }

    fun updateHouseRules(rules: HouseRules) {
        viewModelScope.launch {
            settings.updateHouseRules(rules)
            if (_isLanSession.value && networkManager.isHost) {
                networkManager.updateHostHouseRules(rules)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        aiTurnJob?.cancel()
        networkManager.stopAll()
    }
}
