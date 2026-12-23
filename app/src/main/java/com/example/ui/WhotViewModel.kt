package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhotApplication
import com.example.audio.VoiceStyle
import com.example.data.AchievementEntity
import com.example.data.AppPreferences
import com.example.data.CardBackTheme
import com.example.data.CloudinaryConfig
import com.example.data.CloudinaryPhotoService
import com.example.data.CloudinaryUploadResult
import com.example.data.MatchHistoryEntity
import com.example.data.PlayerProfileEntity
import com.example.data.ProfilePhotoManager
import com.example.data.TableTheme
import com.example.game.AiDifficulty
import com.example.game.AnnouncementType
import com.example.game.GameMode
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.HouseRules
import com.example.game.MoveResult
import com.example.game.PlayerState
import com.example.game.RankingSystem
import com.example.game.SoundHint
import com.example.game.SpecialEffect
import com.example.game.TournamentManager
import com.example.game.WhotAi
import com.example.game.WhotCard
import com.example.game.WhotEngine
import com.example.game.WhotShape
import com.example.network.LanConnectionState
import com.example.network.LobbyNotification
import com.example.network.LobbyVoiceType
import com.example.network.NetworkStatus
import com.example.online.OnlineAuthHelper
import com.example.online.OnlineProfile
import com.example.online.OnlineRoom
import com.google.firebase.auth.FirebaseUser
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
import kotlinx.coroutines.tasks.await

enum class PhotoSyncStatus(val label: String) {
    NONE(""),
    UPLOADING("Uploading photo to Cloudinary..."),
    SYNCED_ONLINE("Synced online • Cached offline"),
    PENDING_OFFLINE("Saved locally • Will upload when online"),
    AWAITING_CONFIG("Saved locally • Configure Cloudinary for online sync"),
    UPLOAD_FAILED("Saved locally • Upload failed (tap to retry)")
}

class WhotViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WhotApplication
    private val repository = app.repository
    private val settings = app.settingsDataStore
    val soundEngine = app.soundEngine
    val voiceEngine = app.voiceEngine
    val connectivityMonitor = app.connectivityMonitor
    val networkManager = app.networkManager
    val onlineRepository = app.onlineRepository

    val networkStatus: StateFlow<NetworkStatus> = connectivityMonitor.status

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

    private val _lobbyNotification = MutableStateFlow<LobbyNotification?>(null)
    val lobbyNotification: StateFlow<LobbyNotification?> = _lobbyNotification.asStateFlow()

    private val _localGameState = MutableStateFlow<GameState?>(null)
    val activeGameState: StateFlow<GameState?> = _localGameState.asStateFlow()

    private val _isLanSession = MutableStateFlow(false)
    val isLanSession: StateFlow<Boolean> = _isLanSession.asStateFlow()

    private val _isOnlineSession = MutableStateFlow(false)
    val isOnlineSession: StateFlow<Boolean> = _isOnlineSession.asStateFlow()

    private val _feedbackMessage = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val feedbackMessage: SharedFlow<String> = _feedbackMessage.asSharedFlow()

    private val _localPlayerId = MutableStateFlow("local_human")
    val localPlayerId: StateFlow<String> = _localPlayerId.asStateFlow()

    // --- ONLINE STATE ---
    private val _firebaseUser = MutableStateFlow<FirebaseUser?>(OnlineAuthHelper.currentUser)
    val firebaseUser: StateFlow<FirebaseUser?> = _firebaseUser.asStateFlow()

    private val _onlineBusy = MutableStateFlow(false)
    val onlineBusy: StateFlow<Boolean> = _onlineBusy.asStateFlow()

    private val _onlineError = MutableStateFlow<String?>(null)
    val onlineError: StateFlow<String?> = _onlineError.asStateFlow()

    private val _onlineRooms = MutableStateFlow<List<OnlineRoom>>(emptyList())
    val onlineRooms: StateFlow<List<OnlineRoom>> = _onlineRooms.asStateFlow()

    private val _activeOnlineRoom = MutableStateFlow<OnlineRoom?>(null)
    val activeOnlineRoom: StateFlow<OnlineRoom?> = _activeOnlineRoom.asStateFlow()

    private val _myOnlineHand = MutableStateFlow<List<WhotCard>>(emptyList())
    val myOnlineHand: StateFlow<List<WhotCard>> = _myOnlineHand.asStateFlow()

    private val _leaderboard = MutableStateFlow<List<OnlineProfile>>(emptyList())
    val leaderboard: StateFlow<List<OnlineProfile>> = _leaderboard.asStateFlow()

    private val _leaderboardRegion = MutableStateFlow("GLOBAL")
    val leaderboardRegion: StateFlow<String> = _leaderboardRegion.asStateFlow()

    private val _photoSyncStatus = MutableStateFlow(PhotoSyncStatus.NONE)
    val photoSyncStatus: StateFlow<PhotoSyncStatus> = _photoSyncStatus.asStateFlow()

    private var aiTurnJob: Job? = null
    private var onlineAiJob: Job? = null
    private var onlineRoomsJob: Job? = null
    private var onlineLeaderboardJob: Job? = null
    private var activeRoomJob: Job? = null
    private var myHandJob: Job? = null
    private var photoUploadJob: Job? = null
    private var lastRecordedGameId: String? = null
    private var lastPlayedBannerId: Long = -1L
    private var lastTurnVoiceKey: String = ""
    private var pendingOnlineWhotCard: WhotCard? = null

    init {
        viewModelScope.launch {
            preferences.collect { pref ->
                soundEngine.sfxEnabled = pref.sfxEnabled
                soundEngine.sfxVolume = pref.sfxVolume
                soundEngine.hapticsEnabled = pref.hapticsEnabled
                voiceEngine.enabled = pref.voiceEnabled
                voiceEngine.volume = pref.voiceVolume
                voiceEngine.style = pref.voiceStyle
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
                        lanGame.lastVoiceEvent?.let { ve ->
                            voiceEngine.playVoiceEvent(ve, _localPlayerId.value, lanGame.winnerId)
                        }
                        if (lanGame.phase == GamePhase.ROUND_OVER) {
                            handleRoundOverStats(lanGame, isCompetitive = true)
                        } else {
                            if (lanGame.lastMoveEvent?.isDraw == true) {
                                soundEngine.playSound(SoundHint.CARD_DRAW)
                            } else {
                                soundEngine.playSound(SoundHint.CARD_PLAY)
                            }
                            maybeAnnounceYourTurn(lanGame)
                        }
                    }
                    networkManager.updateHostAiTurnIfNeeded(lanGame)
                }
            }
        }
        viewModelScope.launch {
            networkManager.voiceEvents.collect { ve ->
                voiceEngine.playVoiceEvent(ve, _localPlayerId.value)
            }
        }
        viewModelScope.launch {
            networkManager.lobbyNotifications.collect { notif ->
                _lobbyNotification.value = notif
                if (networkManager.isHost) {
                    when (notif.voiceType) {
                        LobbyVoiceType.PLAYER_JOINED -> voiceEngine.announcePlayerJoined(notif.subjectName)
                        LobbyVoiceType.PLAYER_LEFT -> voiceEngine.announcePlayerLeft(notif.subjectName)
                        LobbyVoiceType.WAITING -> voiceEngine.announceWaiting(notif.remainingSlots)
                        LobbyVoiceType.ROOM_FULL -> voiceEngine.announceRoomFull()
                        LobbyVoiceType.GAME_STARTING -> voiceEngine.announceGameStarting()
                        LobbyVoiceType.NONE -> Unit
                    }
                }
            }
        }
        viewModelScope.launch {
            networkManager.toastErrors.collect { err ->
                _feedbackMessage.tryEmit(err)
            }
        }
        // Derive initial photo sync status and retry pending uploads automatically when online
        viewModelScope.launch {
            profile.collect { p ->
                val cfg = CloudinaryConfig.fromContext(app)
                if (_photoSyncStatus.value != PhotoSyncStatus.UPLOADING) {
                    _photoSyncStatus.value = when {
                        p.customPhotoBase64.isNullOrBlank() && p.customPhotoUrl.isNullOrBlank() -> PhotoSyncStatus.NONE
                        !p.customPhotoUrl.isNullOrBlank() && !p.photoSyncPending -> PhotoSyncStatus.SYNCED_ONLINE
                        !cfg.isConfigured -> PhotoSyncStatus.AWAITING_CONFIG
                        !networkStatus.value.isOnline -> PhotoSyncStatus.PENDING_OFFLINE
                        else -> PhotoSyncStatus.PENDING_OFFLINE
                    }
                }
            }
        }
        viewModelScope.launch {
            var wasOnline = networkStatus.value.isOnline
            networkStatus.collect { status ->
                if (status.isOnline && !wasOnline) {
                    val p = profile.value
                    if (p.photoSyncPending && !p.customPhotoBase64.isNullOrBlank()) {
                        retryPendingPhotoUpload()
                    }
                }
                wasOnline = status.isOnline
            }
        }
        // Start online listeners only when already signed in & online
        if (_firebaseUser.value != null && networkStatus.value.isOnline) {
            attachOnlineDirectoryListeners()
        }
    }

    // --- STARTING OFFLINE / SINGLE-PLAYER GAMES ---

    fun startSinglePlayerGame(
        mode: GameMode,
        opponentCount: Int = 1,
        difficulty: AiDifficulty = AiDifficulty.NORMAL,
        customRules: HouseRules? = null
    ) {
        aiTurnJob?.cancel()
        stopOnlineSessionListeners()
        networkManager.stopAll()
        _isLanSession.value = false
        _isOnlineSession.value = false
        _localPlayerId.value = "local_human"
        lastRecordedGameId = null
        lastPlayedBannerId = -1L
        lastTurnVoiceKey = ""
        voiceEngine.resetSessionGuards()

        val p = profile.value
        val aiNames = listOf("Adaeze", "Emeka", "Zainab", "Chinedu")
        val human = PlayerState(
            id = "local_human",
            name = p.nickname.ifEmpty { "You" },
            avatarIndex = p.avatarIndex,
            photoBase64 = p.customPhotoBase64,
            photoUrl = p.customPhotoUrl,
            eloRating = p.eloRating,
            isAi = false,
            isHost = true
        )
        val count = when (mode) {
            GameMode.TOURNAMENT -> 3
            GameMode.PRACTICE -> 1
            else -> opponentCount.coerceIn(1, 4) // Up to 5 total players!
        }
        val effectiveDiff = if (mode == GameMode.PRACTICE) AiDifficulty.EASY else difficulty
        val opponents = (0 until count).map { idx ->
            PlayerState(
                id = "ai_${idx + 1}",
                name = aiNames[idx % aiNames.size],
                avatarIndex = (idx + 1) % 4,
                eloRating = RankingSystem.aiEloForDifficulty(effectiveDiff) + (idx * 25 - 20),
                isAi = true,
                difficulty = effectiveDiff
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
        state.lastVoiceEvent?.let { voiceEngine.playVoiceEvent(it, _localPlayerId.value) }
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
        if (_isOnlineSession.value) {
            val room = _activeOnlineRoom.value ?: return
            if (room.hostId == _firebaseUser.value?.uid) {
                viewModelScope.launch {
                    onlineRepository.startOnlineMatch(room, fillEmptyWithAi = true, aiDifficulty = AiDifficulty.NORMAL)
                }
            }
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
        onlineAiJob?.cancel()
        if (_isLanSession.value) {
            networkManager.stopAll()
            _isLanSession.value = false
        }
        if (_isOnlineSession.value) {
            val roomId = _activeOnlineRoom.value?.id
            if (roomId != null) {
                viewModelScope.launch { onlineRepository.closeRoomAsHost(roomId) }
            }
            stopOnlineSessionListeners()
            _isOnlineSession.value = false
            _activeOnlineRoom.value = null
            _myOnlineHand.value = emptyList()
        }
        _localGameState.value = null
    }

    // --- PLAYER ACTIONS ---

    fun playCard(cardId: String) {
        val state = _localGameState.value ?: return
        if (_isOnlineSession.value) {
            val room = _activeOnlineRoom.value ?: return
            val card = _myOnlineHand.value.firstOrNull { it.id == cardId } ?: return
            if (card.shape == WhotShape.WHOT) {
                pendingOnlineWhotCard = card
                _localGameState.value = state.copy(phase = GamePhase.AWAITING_WHOT_SHAPE, pendingWhotPlayerId = _localPlayerId.value)
                soundEngine.playSound(SoundHint.WHOT_CALL)
                voiceEngine.announceSpecialCard(SpecialEffect.WHOT_WILD)
                return
            }
            viewModelScope.launch {
                val res = onlineRepository.playOnlineCard(room, _myOnlineHand.value, card, null)
                if (res.isSuccess) soundEngine.playSound(SoundHint.CARD_PLAY)
                else _feedbackMessage.tryEmit(res.exceptionOrNull()?.message ?: "Could not play card.")
            }
            return
        }
        if (_isLanSession.value) {
            networkManager.sendPlayCard(cardId)
            return
        }
        when (val result = WhotEngine.playCard(state, _localPlayerId.value, cardId)) {
            is MoveResult.Success -> {
                soundEngine.playSound(result.soundHint)
                result.state.lastVoiceEvent?.let { ve ->
                    voiceEngine.playVoiceEvent(ve, _localPlayerId.value, result.state.winnerId)
                }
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
        if (_isOnlineSession.value) {
            val room = _activeOnlineRoom.value ?: return
            val card = pendingOnlineWhotCard ?: return
            pendingOnlineWhotCard = null
            viewModelScope.launch {
                val res = onlineRepository.playOnlineCard(room, _myOnlineHand.value, card, shape)
                if (res.isSuccess) voiceEngine.announceWhotShape(shape.displayName)
                else _feedbackMessage.tryEmit(res.exceptionOrNull()?.message ?: "Move failed.")
            }
            return
        }
        if (_isLanSession.value) {
            networkManager.sendChooseWhotShape(shape)
            voiceEngine.announceWhotShape(shape.displayName)
            return
        }
        when (val result = WhotEngine.chooseWhotShape(state, _localPlayerId.value, shape)) {
            is MoveResult.Success -> {
                soundEngine.playSound(result.soundHint)
                voiceEngine.announceWhotShape(shape.displayName)
                applyLocalState(result.state)
            }
            is MoveResult.Invalid -> _feedbackMessage.tryEmit(result.reason)
        }
    }

    fun drawMarket() {
        val state = _localGameState.value ?: return
        if (_isOnlineSession.value) {
            val room = _activeOnlineRoom.value ?: return
            viewModelScope.launch {
                val res = onlineRepository.drawOnlineMarket(room, _myOnlineHand.value)
                if (res.isSuccess) soundEngine.playSound(SoundHint.CARD_DRAW)
                else _feedbackMessage.tryEmit(res.exceptionOrNull()?.message ?: "Could not draw card.")
            }
            return
        }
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
        when (type) {
            AnnouncementType.LAST_CARD -> voiceEngine.announceLastCard()
            AnnouncementType.SEMI_LAST -> voiceEngine.announceSemiLast()
            AnnouncementType.CHECK_UP -> voiceEngine.announceCheckUp(profile.value.nickname, true)
        }
        if (_isOnlineSession.value) {
            soundEngine.playSound(SoundHint.ANNOUNCEMENT)
            _feedbackMessage.tryEmit(type.label)
            return
        }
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
            val isCompetitive = processed.mode != GameMode.PRACTICE
            handleRoundOverStats(processed, isCompetitive = isCompetitive)
        } else {
            maybeAnnounceYourTurn(processed)
            scheduleAiTurnIfNeeded(processed)
        }
    }

    private fun maybeAnnounceYourTurn(state: GameState) {
        if (state.phase != GamePhase.PLAYING) return
        val key = "${state.gameId}_${state.turnNumber}_${state.currentPlayer.id}"
        if (key != lastTurnVoiceKey && state.currentPlayer.id == _localPlayerId.value && state.turnNumber > 1) {
            lastTurnVoiceKey = key
            voiceEngine.announceYourTurn()
        }
    }

    private fun announceGameBannerIfNeeded(state: GameState) {
        val banner = state.lastActionBanner ?: return
        when (banner.effect) {
            SpecialEffect.HOLD_ON,
            SpecialEffect.PICK_TWO,
            SpecialEffect.PICK_THREE,
            SpecialEffect.SUSPENSION,
            SpecialEffect.GENERAL_MARKET,
            SpecialEffect.WHOT_WILD -> voiceEngine.announceSpecialCard(banner.effect)
            SpecialEffect.NONE -> Unit
        }
    }

    private fun scheduleAiTurnIfNeeded(state: GameState) {
        aiTurnJob?.cancel()
        if (state.phase != GamePhase.PLAYING) return
        val current = state.currentPlayer
        if (!current.isAi) return

        aiTurnJob = viewModelScope.launch {
            delay(1450L)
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
                    working.lastVoiceEvent?.let { ve ->
                        voiceEngine.playVoiceEvent(ve, _localPlayerId.value)
                    }
                    delay(620L)
                }
            }
            val result = if (decision.cardId != null) {
                WhotEngine.playCard(working, working.currentPlayer.id, decision.cardId, decision.chosenShape)
            } else {
                WhotEngine.drawFromMarket(working, working.currentPlayer.id)
            }
            if (result is MoveResult.Success) {
                soundEngine.playSound(result.soundHint)
                result.state.lastVoiceEvent?.let { ve ->
                    voiceEngine.playVoiceEvent(ve, _localPlayerId.value, result.state.winnerId)
                }
                applyLocalState(result.state)
            }
        }
    }

    private fun handleRoundOverStats(state: GameState, isCompetitive: Boolean) {
        if (lastRecordedGameId == state.gameId) return
        lastRecordedGameId = state.gameId
        val localId = _localPlayerId.value
        val humanWon = state.winnerId == localId
        val isChampion = state.tournamentChampionId == localId
        val human = state.players.firstOrNull { it.id == localId }
        val opps = state.players.filter { it.id != localId }
        val oppsSummary = opps.joinToString(", ") { it.name }
        val avgOppElo = if (opps.isEmpty()) 1000 else opps.map { it.eloRating }.average().toInt()
        val anyDisconnect = opps.any { !it.isConnected && !it.isAi }
        val eloDelta = RankingSystem.calculateEloDelta(
            playerElo = profile.value.eloRating,
            averageOpponentElo = avgOppElo,
            won = humanWon,
            isValidCompetitiveMatch = isCompetitive && !anyDisconnect,
            isTournament = state.mode == GameMode.TOURNAMENT
        )

        val isDraw = state.isDrawResult
        soundEngine.playSound(
            when {
                isDraw -> SoundHint.DRAW
                humanWon -> SoundHint.VICTORY
                else -> SoundHint.DEFEAT
            }
        )
        val winnerName = state.winner?.name ?: "Champion"
        val gameOverEvent = state.lastVoiceEvent
        if (gameOverEvent != null) {
            voiceEngine.playVoiceEvent(gameOverEvent, localId, state.winnerId)
        } else if (isDraw) {
            voiceEngine.announceDraw()
        } else {
            voiceEngine.announceCheckUp(winnerName, humanWon)
        }

        viewModelScope.launch {
            repository.recordMatchResult(
                mode = state.mode.label,
                opponentSummary = oppsSummary.ifEmpty { "Opponents" },
                won = humanWon,
                remainingCards = human?.cardCount ?: 0,
                eloDelta = eloDelta,
                isTournamentChampion = isChampion
            )
            // Sync updated Elo to online profile if signed in & online
            if (_firebaseUser.value != null && networkStatus.value.isOnline) {
                syncOnlineProfile()
            }
        }
    }

    // --- LOCAL MULTIPLAYER CONTROLS ---

    fun hostLocalRoom(
        roomName: String,
        maxPlayers: Int,
        isPublic: Boolean,
        password: String,
        aiDifficulty: AiDifficulty,
        rules: HouseRules
    ) {
        val p = profile.value
        _isLanSession.value = true
        _isOnlineSession.value = false
        lastRecordedGameId = null
        lastPlayedBannerId = -1L
        voiceEngine.resetWaitingGuard()
        networkManager.startHosting(
            roomName = roomName,
            hostNickname = p.nickname,
            hostAvatarIndex = p.avatarIndex,
            hostPhotoBase64 = p.customPhotoBase64,
            hostElo = p.eloRating,
            maxPlayers = maxPlayers.coerceIn(2, 5),
            isPublic = isPublic,
            roomPassword = password,
            aiDifficulty = aiDifficulty,
            houseRules = rules
        )
    }

    fun startDiscovery() {
        _isLanSession.value = true
        networkManager.startDiscovery()
    }

    fun joinLocalRoom(hostIp: String, port: Int = 45455, password: String = "") {
        val p = profile.value
        _isLanSession.value = true
        _isOnlineSession.value = false
        lastRecordedGameId = null
        lastPlayedBannerId = -1L
        networkManager.joinRoom(
            hostIp = hostIp,
            port = port,
            nickname = p.nickname,
            avatarIndex = p.avatarIndex,
            photoBase64 = p.customPhotoBase64,
            eloRating = p.eloRating,
            roomPassword = password
        )
    }

    fun startHostedMatch(fillWithAi: Boolean) {
        networkManager.hostStartMatch(fillWithAi)
    }

    fun cancelLan() {
        networkManager.stopAll()
        _lobbyNotification.value = null
        _isLanSession.value = false
    }

    // --- ONLINE MULTIPLAYER CONTROLS ---

    fun signInOnline(context: Context) {
        if (!networkStatus.value.isOnline) {
            _onlineError.value = "You are offline. Connect to the internet for Online Arena or play Local Wi-Fi."
            return
        }
        viewModelScope.launch {
            _onlineBusy.value = true
            _onlineError.value = null
            val res = OnlineAuthHelper.signInWithGoogle(context)
            _onlineBusy.value = false
            res.onSuccess { user ->
                _firebaseUser.value = user
                syncOnlineProfile()
                attachOnlineDirectoryListeners()
            }.onFailure { err ->
                _onlineError.value = err.message
            }
        }
    }

    fun signOutOnline(context: Context) {
        viewModelScope.launch {
            stopOnlineSessionListeners()
            onlineRoomsJob?.cancel()
            onlineLeaderboardJob?.cancel()
            OnlineAuthHelper.signOut(context)
            _firebaseUser.value = null
            _onlineRooms.value = emptyList()
            _leaderboard.value = emptyList()
            _activeOnlineRoom.value = null
            _isOnlineSession.value = false
        }
    }

    fun setLeaderboardRegion(region: String) {
        _leaderboardRegion.value = region
        if (_firebaseUser.value != null && networkStatus.value.isOnline) {
            onlineLeaderboardJob?.cancel()
            onlineLeaderboardJob = viewModelScope.launch {
                onlineRepository.observeLeaderboard(region).collect { _leaderboard.value = it }
            }
        }
    }

    fun attachOnlineDirectoryListeners() {
        if (_firebaseUser.value == null || !networkStatus.value.isOnline) return
        onlineRoomsJob?.cancel()
        onlineRoomsJob = viewModelScope.launch {
            onlineRepository.observeWaitingRooms().collect { _onlineRooms.value = it }
        }
        onlineLeaderboardJob?.cancel()
        onlineLeaderboardJob = viewModelScope.launch {
            onlineRepository.observeLeaderboard(_leaderboardRegion.value).collect { _leaderboard.value = it }
        }
    }

    fun syncOnlineProfile(clearPhotoFields: Boolean = false) {
        val p = profile.value
        if (_firebaseUser.value == null || !networkStatus.value.isOnline) return
        viewModelScope.launch {
            onlineRepository.upsertProfile(
                nickname = p.nickname,
                avatarIndex = p.avatarIndex,
                photoBase64 = if (clearPhotoFields) null else p.customPhotoBase64,
                photoUrl = if (clearPhotoFields) null else p.customPhotoUrl,
                regionCode = p.regionCode,
                eloRating = p.eloRating,
                wins = p.wins,
                losses = p.losses,
                tournamentsWon = p.tournamentsWon,
                level = p.level,
                clearPhotoFields = clearPhotoFields
            )
        }
    }

    fun createOnlineRoom(
        roomName: String,
        maxPlayers: Int,
        isPublic: Boolean,
        isRanked: Boolean,
        password: String
    ) {
        val p = profile.value
        viewModelScope.launch {
            _onlineBusy.value = true
            _onlineError.value = null
            val res = onlineRepository.createRoom(
                roomName = roomName,
                nickname = p.nickname,
                avatarIndex = p.avatarIndex,
                photoBase64 = p.customPhotoBase64,
                photoUrl = p.customPhotoUrl,
                eloRating = p.eloRating,
                maxPlayers = maxPlayers,
                isPublic = isPublic,
                isRanked = isRanked,
                roomPassword = password,
                penaltyRuleMode = preferences.value.houseRules.penaltyRuleMode
            )
            _onlineBusy.value = false
            res.onSuccess { enterOnlineRoom(it) }
                .onFailure { _onlineError.value = it.message }
        }
    }

    fun startOnlineQuickMatch(isRanked: Boolean) {
        val p = profile.value
        viewModelScope.launch {
            _onlineBusy.value = true
            _onlineError.value = null
            _feedbackMessage.tryEmit("Searching for players...")
            val res = onlineRepository.findQuickMatch(
                nickname = p.nickname,
                avatarIndex = p.avatarIndex,
                photoBase64 = p.customPhotoBase64,
                photoUrl = p.customPhotoUrl,
                eloRating = p.eloRating,
                isRanked = isRanked
            )
            _onlineBusy.value = false
            res.onSuccess {
                voiceEngine.announceGameStarting()
                enterOnlineRoom(it)
            }.onFailure { _onlineError.value = it.message }
        }
    }

    fun joinOnlineRoomByCode(code: String, password: String) {
        val p = profile.value
        viewModelScope.launch {
            _onlineBusy.value = true
            _onlineError.value = null
            val res = onlineRepository.joinRoomByCode(
                roomCode = code,
                roomPassword = password,
                nickname = p.nickname,
                avatarIndex = p.avatarIndex,
                photoBase64 = p.customPhotoBase64,
                photoUrl = p.customPhotoUrl,
                eloRating = p.eloRating
            )
            _onlineBusy.value = false
            res.onSuccess { enterOnlineRoom(it) }
                .onFailure { _onlineError.value = it.message }
        }
    }

    fun joinOnlineRoom(room: OnlineRoom, password: String = "") {
        val p = profile.value
        viewModelScope.launch {
            _onlineBusy.value = true
            _onlineError.value = null
            val res = onlineRepository.joinExistingRoom(
                room = room,
                roomPassword = password,
                nickname = p.nickname,
                avatarIndex = p.avatarIndex,
                photoBase64 = p.customPhotoBase64,
                photoUrl = p.customPhotoUrl,
                eloRating = p.eloRating
            )
            _onlineBusy.value = false
            res.onSuccess { enterOnlineRoom(it) }
                .onFailure { _onlineError.value = it.message }
        }
    }

    fun startOnlineMatch(fillEmptyWithAi: Boolean, aiDifficulty: AiDifficulty = AiDifficulty.NORMAL) {
        val room = _activeOnlineRoom.value ?: return
        viewModelScope.launch {
            _onlineBusy.value = true
            val res = onlineRepository.startOnlineMatch(room, fillEmptyWithAi, aiDifficulty)
            _onlineBusy.value = false
            res.onSuccess { voiceEngine.announceGameStarting() }
                .onFailure { _onlineError.value = it.message }
        }
    }

    fun leaveOnlineRoom() {
        val roomId = _activeOnlineRoom.value?.id
        if (roomId != null) {
            viewModelScope.launch { onlineRepository.closeRoomAsHost(roomId) }
        }
        stopOnlineSessionListeners()
        _activeOnlineRoom.value = null
        _myOnlineHand.value = emptyList()
        _isOnlineSession.value = false
    }

    private fun enterOnlineRoom(room: OnlineRoom) {
        stopOnlineSessionListeners()
        networkManager.stopAll()
        _isLanSession.value = false
        _isOnlineSession.value = true
        _activeOnlineRoom.value = room
        _localPlayerId.value = _firebaseUser.value?.uid ?: ""
        lastRecordedGameId = null
        lastPlayedBannerId = -1L
        voiceEngine.resetSessionGuards()
        // Prevent stale pre-join voice events from replaying on reconnect/join.
        voiceEngine.setReconnectBaseline(System.currentTimeMillis())
        room.voiceEventId?.let { voiceEngine.markEventSeen(it) }

        activeRoomJob = viewModelScope.launch {
            onlineRepository.observeRoom(room.id).collect { liveRoom ->
                if (liveRoom != null) {
                    _activeOnlineRoom.value = liveRoom
                    val liveVoice = liveRoom.voiceEventId?.let { id ->
                        liveRoom.voiceEventPhrase?.let { phrase ->
                            com.example.game.VoiceEvent(
                                eventId = id,
                                type = com.example.game.VoiceEventType.fromName(liveRoom.voiceEventType),
                                phrase = phrase,
                                actorName = liveRoom.voiceEventActor.orEmpty(),
                                detail = liveRoom.voiceEventDetail.orEmpty(),
                                timestampMs = if (liveRoom.voiceEventTimeMs > 0L) liveRoom.voiceEventTimeMs else System.currentTimeMillis()
                            )
                        }
                    }
                    if (liveRoom.status == "WAITING" && liveVoice != null && liveRoom.eventSequence > lastPlayedBannerId) {
                        lastPlayedBannerId = liveRoom.eventSequence
                        voiceEngine.playVoiceEvent(liveVoice, _localPlayerId.value)
                    }
                    if (liveRoom.status == "PLAYING" || liveRoom.status == "ROUND_OVER") {
                        val mapped = onlineRepository.mapRoomToGameState(liveRoom, _myOnlineHand.value)
                        _localGameState.value = mapped
                        if (liveRoom.eventSequence > lastPlayedBannerId) {
                            lastPlayedBannerId = liveRoom.eventSequence
                            if (liveRoom.status == "ROUND_OVER") {
                                handleRoundOverStats(mapped, isCompetitive = liveRoom.isRanked)
                            } else {
                                if (liveVoice != null) {
                                    voiceEngine.playVoiceEvent(liveVoice, _localPlayerId.value, liveRoom.winnerId)
                                }
                                if (liveRoom.lastMoveIsDraw) {
                                    soundEngine.playSound(SoundHint.CARD_DRAW)
                                } else {
                                    soundEngine.playSound(SoundHint.CARD_PLAY)
                                }
                                maybeAnnounceYourTurn(mapped)
                            }
                        }
                        maybeRunOnlineAiTurn(liveRoom)
                    }
                }
            }
        }
        myHandJob = viewModelScope.launch {
            onlineRepository.observeMyHand(room.id).collect { hand ->
                _myOnlineHand.value = hand
                val currentRoom = _activeOnlineRoom.value
                if (currentRoom != null && (currentRoom.status == "PLAYING" || currentRoom.status == "ROUND_OVER")) {
                    _localGameState.value = onlineRepository.mapRoomToGameState(currentRoom, hand)
                }
            }
        }
    }

    private fun maybeRunOnlineAiTurn(room: OnlineRoom) {
        val uid = _firebaseUser.value?.uid ?: return
        if (room.hostId != uid || room.status != "PLAYING") return
        val activePlayer = room.playersData.getOrNull(room.currentPlayerIndex) ?: return
        if (!activePlayer.isAi) return
        onlineAiJob?.cancel()
        onlineAiJob = viewModelScope.launch {
            delay(1550L)
            val latest = _activeOnlineRoom.value ?: return@launch
            if (latest.id == room.id && latest.eventSequence == room.eventSequence) {
                onlineRepository.executeOnlineAiTurn(latest, AiDifficulty.NORMAL)
            }
        }
    }

    private fun stopOnlineSessionListeners() {
        activeRoomJob?.cancel()
        myHandJob?.cancel()
        onlineAiJob?.cancel()
        pendingOnlineWhotCard = null
    }

    // --- PROFILE, PHOTOS, CUSTOMIZATION, SETTINGS ---

    fun updateProfile(nickname: String, avatarIndex: Int, regionCode: String? = null) {
        viewModelScope.launch {
            repository.updateProfile(nickname, avatarIndex, regionCode)
            if (_firebaseUser.value != null && networkStatus.value.isOnline) {
                syncOnlineProfile()
            }
            _feedbackMessage.tryEmit("Profile saved!")
        }
    }

    fun saveCustomPhoto(bitmap: Bitmap) {
        viewModelScope.launch {
            val base64 = try {
                ProfilePhotoManager.saveLocalProfilePhoto(app, bitmap).second
            } catch (_: Exception) {
                null
            }
            if (base64 != null) {
                repository.updateProfilePhoto(base64)
                _feedbackMessage.tryEmit("Profile photo saved locally!")
                retryPendingPhotoUpload()
            } else {
                _feedbackMessage.tryEmit("Could not save profile photo.")
            }
        }
    }

    fun retryPendingPhotoUpload() {
        photoUploadJob?.cancel()
        photoUploadJob = viewModelScope.launch {
            val cfg = CloudinaryConfig.fromContext(app)
            val bytes = ProfilePhotoManager.loadLocalProfilePhotoBytes(app) ?: return@launch
            if (!cfg.isConfigured) {
                _photoSyncStatus.value = PhotoSyncStatus.AWAITING_CONFIG
                if (_firebaseUser.value != null && networkStatus.value.isOnline) {
                    syncOnlineProfile()
                }
                return@launch
            }
            if (!networkStatus.value.isOnline) {
                _photoSyncStatus.value = PhotoSyncStatus.PENDING_OFFLINE
                return@launch
            }
            _photoSyncStatus.value = PhotoSyncStatus.UPLOADING
            val idToken = try {
                _firebaseUser.value?.getIdToken(false)?.await()?.token
            } catch (_: Exception) {
                null
            }
            val playerKey = _firebaseUser.value?.uid ?: profile.value.nickname
            when (
                val res = CloudinaryPhotoService.uploadProfilePhoto(
                    jpegBytes = bytes,
                    playerKey = playerKey,
                    config = cfg,
                    isOnline = networkStatus.value.isOnline,
                    firebaseIdToken = idToken
                )
            ) {
                is CloudinaryUploadResult.Success -> {
                    ProfilePhotoManager.cacheRemotePhotoBytes(app, res.secureUrl, bytes)
                    repository.markProfilePhotoUploaded(res.secureUrl)
                    _photoSyncStatus.value = PhotoSyncStatus.SYNCED_ONLINE
                    if (_firebaseUser.value != null && networkStatus.value.isOnline) {
                        syncOnlineProfile()
                    }
                    _feedbackMessage.tryEmit("Photo uploaded to Cloudinary!")
                }
                CloudinaryUploadResult.NotConfigured -> {
                    _photoSyncStatus.value = PhotoSyncStatus.AWAITING_CONFIG
                }
                CloudinaryUploadResult.Offline -> {
                    _photoSyncStatus.value = PhotoSyncStatus.PENDING_OFFLINE
                }
                is CloudinaryUploadResult.Error -> {
                    _photoSyncStatus.value = PhotoSyncStatus.UPLOAD_FAILED
                    _feedbackMessage.tryEmit(res.message)
                }
            }
        }
    }

    fun removeCustomPhoto() {
        photoUploadJob?.cancel()
        viewModelScope.launch {
            ProfilePhotoManager.deleteLocalProfilePhoto(app)
            repository.clearProfilePhoto()
            _photoSyncStatus.value = PhotoSyncStatus.NONE
            if (_firebaseUser.value != null && networkStatus.value.isOnline) {
                syncOnlineProfile(clearPhotoFields = true)
            }
            _feedbackMessage.tryEmit("Profile photo removed.")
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
        hapticsEnabled: Boolean? = null,
        voiceEnabled: Boolean? = null,
        voiceVolume: Float? = null,
        voiceStyle: VoiceStyle? = null
    ) {
        viewModelScope.launch {
            settings.updateAudio(
                sfxEnabled = sfxEnabled,
                sfxVolume = sfxVolume,
                musicEnabled = musicEnabled,
                musicVolume = musicVolume,
                hapticsEnabled = hapticsEnabled,
                voiceEnabled = voiceEnabled,
                voiceVolume = voiceVolume,
                voiceStyle = voiceStyle
            )
        }
    }

    fun testVoiceAnnouncement() {
        voiceEngine.speak("Welcome to Naija Whot Unleashed! Check up!", flush = true)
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
        onlineAiJob?.cancel()
        stopOnlineSessionListeners()
        networkManager.stopAll()
    }
}
