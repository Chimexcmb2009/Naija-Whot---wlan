package com.example.network

import android.content.Context
import android.net.wifi.WifiManager
import com.example.data.ProfilePhotoManager
import com.example.game.AiDifficulty
import com.example.game.AnnouncementType
import com.example.game.GameMode
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.HouseRules
import com.example.game.MoveResult
import com.example.game.PlayerState
import com.example.game.RankingSystem
import com.example.game.VoiceEvent
import com.example.game.VoiceEventType
import com.example.game.WhotAi
import com.example.game.WhotEngine
import com.example.game.WhotShape
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Authoritative Local Wi-Fi / Hotspot Multiplayer engine (2-5 players)
 * with profile photo sync, Elo rank sharing, live lobby announcements,
 * optional room password hashing, and AI seat filling.
 */
class LocalNetworkManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateMutex = Mutex()
    private val notifSeq = AtomicLong(1L)

    private val _connectionState = MutableStateFlow<LanConnectionState>(LanConnectionState.Idle)
    val connectionState: StateFlow<LanConnectionState> = _connectionState.asStateFlow()

    private val _gameState = MutableStateFlow<GameState?>(null)
    val gameState: StateFlow<GameState?> = _gameState.asStateFlow()

    private val _toastErrors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastErrors: SharedFlow<String> = _toastErrors.asSharedFlow()

    private val _lobbyNotifications = MutableSharedFlow<LobbyNotification>(extraBufferCapacity = 16)
    val lobbyNotifications: SharedFlow<LobbyNotification> = _lobbyNotifications.asSharedFlow()

    private val _voiceEvents = MutableSharedFlow<VoiceEvent>(extraBufferCapacity = 16)
    val voiceEvents: SharedFlow<VoiceEvent> = _voiceEvents.asSharedFlow()

    private val _localPlayerId = MutableStateFlow<String?>(null)
    val localPlayerId: StateFlow<String?> = _localPlayerId.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var beaconJob: Job? = null
    private var acceptJob: Job? = null
    private var discoveryJob: Job? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientReadJob: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    private val clientHandlers = ConcurrentHashMap<String, ClientConnection>()
    private val reconnectTokenMap = ConcurrentHashMap<String, String>()
    private val discoveredRoomsMap = ConcurrentHashMap<String, DiscoveredRoom>()

    private var currentRoomId = ""
    private var currentRoomName = ""
    private var currentHostUserId = ""
    private var currentHostName = ""
    private var currentMaxPlayers = 4
    private var currentIsPublic = true
    private var currentPasswordHash: String? = null
    private var currentAiDifficulty = AiDifficulty.NORMAL
    private var currentHouseRules = HouseRules()
    private val lobbyPlayers = mutableListOf<LobbyPlayer>()
    private var myReconnectToken = UUID.randomUUID().toString()
    private var isHostRole = false

    val isHost: Boolean get() = isHostRole

    private data class ClientConnection(
        val playerId: String,
        val socket: Socket,
        val writer: BufferedWriter,
        var job: Job? = null
    )

    // --- HOST API ---

    fun startHosting(
        roomName: String,
        hostNickname: String,
        hostAvatarIndex: Int,
        hostPhotoBase64: String?,
        hostElo: Int,
        maxPlayers: Int,
        isPublic: Boolean,
        roomPassword: String,
        aiDifficulty: AiDifficulty,
        houseRules: HouseRules
    ) {
        stopAll()
        isHostRole = true
        currentRoomId = UUID.randomUUID().toString().take(8)
        // Room name is strictly independent of the host's username.
        currentRoomName = roomName.trim().take(40).ifEmpty { "Whot Table" }
        currentHostName = hostNickname.trim().take(24).ifEmpty { "Host" }
        currentMaxPlayers = maxPlayers.coerceIn(2, 5)
        currentIsPublic = isPublic
        currentPasswordHash = roomPassword.trim().takeIf { it.isNotEmpty() }?.let { RankingSystem.sha256Hex(it) }
        currentAiDifficulty = aiDifficulty
        currentHouseRules = houseRules

        val hostId = "host_${UUID.randomUUID().toString().take(6)}"
        currentHostUserId = hostId
        _localPlayerId.value = hostId

        lobbyPlayers.clear()
        lobbyPlayers.add(
            LobbyPlayer(
                id = hostId,
                name = currentHostName,
                avatarIndex = hostAvatarIndex,
                photoBase64 = hostPhotoBase64?.take(42000),
                eloRating = hostElo,
                isHost = true,
                isConnected = true
            )
        )

        emitHostingState(isMatchActive = false)
        val remaining = (currentMaxPlayers - 1).coerceAtLeast(1)
        emitLobbyNotif("WAITING FOR $remaining MORE ${if (remaining == 1) "PLAYER" else "PLAYERS"}", LobbyVoiceType.WAITING, remainingSlots = remaining)

        acceptJob = scope.launch {
            try {
                val server = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(LanConstants.TCP_PORT))
                }
                serverSocket = server
                while (isActive && !server.isClosed) {
                    val socket = server.accept()
                    handleIncomingClientSocket(socket)
                }
            } catch (e: Exception) {
                if (isActive && serverSocket != null && !serverSocket!!.isClosed) {
                    _connectionState.value = LanConnectionState.Error("Could not start host server: ${e.message}")
                }
            }
        }

        if (isPublic) {
            beaconJob = scope.launch {
                var udpSocket: DatagramSocket? = null
                try {
                    udpSocket = DatagramSocket().apply { broadcast = true }
                    while (isActive) {
                        val beacon = LanProtocol.encodeDiscoveryBeacon(
                            roomId = currentRoomId,
                            roomName = currentRoomName,
                            hostUserId = currentHostUserId,
                            hostUsername = currentHostName,
                            port = LanConstants.TCP_PORT,
                            playerCount = lobbyPlayers.size,
                            maxPlayers = currentMaxPlayers,
                            modeLabel = "Local Match",
                            requiresPassword = currentPasswordHash != null
                        )
                        val data = beacon.toByteArray(Charsets.UTF_8)
                        for (addr in getBroadcastAddresses()) {
                            try {
                                udpSocket.send(DatagramPacket(data, data.size, addr, LanConstants.UDP_DISCOVERY_PORT))
                            } catch (_: Exception) {}
                        }
                        delay(LanConstants.BEACON_INTERVAL_MS)
                    }
                } catch (_: Exception) {
                } finally {
                    udpSocket?.close()
                }
            }
        }
    }

    fun updateHostHouseRules(rules: HouseRules) {
        if (!isHostRole) return
        currentHouseRules = rules
        scope.launch {
            stateMutex.withLock {
                emitHostingState(isMatchActive = _gameState.value != null)
                broadcastLobbyLocked(isMatchActive = _gameState.value != null)
            }
        }
    }

    fun hostStartMatch(fillEmptyWithAi: Boolean) {
        if (!isHostRole) return
        scope.launch {
            stateMutex.withLock {
                val activeList = lobbyPlayers.toMutableList()
                val remaining = (currentMaxPlayers - activeList.size).coerceAtLeast(0)
                if (remaining > 0 && !fillEmptyWithAi) {
                    val word = if (remaining == 1) "PLAYER" else "PLAYERS"
                    emitLobbyNotif("WAITING FOR $remaining MORE $word", LobbyVoiceType.WAITING, remainingSlots = remaining)
                    return@withLock
                }

                if (fillEmptyWithAi && activeList.size < currentMaxPlayers) {
                    val aiProfiles = listOf(
                        Triple("Adaeze", 1, RankingSystem.aiEloForDifficulty(currentAiDifficulty) + 20),
                        Triple("Chinedu", 2, RankingSystem.aiEloForDifficulty(currentAiDifficulty) - 10),
                        Triple("Zainab", 3, RankingSystem.aiEloForDifficulty(currentAiDifficulty) + 35),
                        Triple("Tunde", 0, RankingSystem.aiEloForDifficulty(currentAiDifficulty))
                    )
                    var idx = 0
                    while (activeList.size < currentMaxPlayers) {
                        val (aiName, avatarIdx, aiElo) = aiProfiles[idx % aiProfiles.size]
                        activeList.add(
                            LobbyPlayer(
                                id = "ai_${idx + 1}",
                                name = "$aiName (AI)",
                                avatarIndex = avatarIdx,
                                eloRating = aiElo,
                                isHost = false,
                                isConnected = true,
                                isAi = true
                            )
                        )
                        idx++
                    }
                }

                if (activeList.size < 2) {
                    _toastErrors.tryEmit("At least 2 players are needed to start.")
                    return@withLock
                }

                val players = activeList.map { lp ->
                    PlayerState(
                        id = lp.id,
                        name = lp.name,
                        avatarIndex = lp.avatarIndex,
                        photoBase64 = lp.photoBase64,
                        eloRating = lp.eloRating,
                        isAi = lp.isAi,
                        difficulty = currentAiDifficulty,
                        isConnected = lp.isConnected,
                        isHost = lp.isHost
                    )
                }

                val newState = WhotEngine.startNewGame(
                    players = players,
                    mode = GameMode.LOCAL_MULTIPLAYER,
                    houseRules = currentHouseRules
                )
                _gameState.value = newState
                emitLobbyNotif("GAME STARTING! SHUFFLE UP!", LobbyVoiceType.GAME_STARTING)
                newState.lastVoiceEvent?.let { broadcastVoiceEventLocked(it) }
                emitHostingState(isMatchActive = true)
                broadcastLobbyLocked(isMatchActive = true, eventMessage = "Game starting!")
                broadcastGameStateLocked(newState)
            }
        }
    }

    private fun handleIncomingClientSocket(socket: Socket) {
        scope.launch {
            try {
                socket.tcpNoDelay = true
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                val firstLine = reader.readLine() ?: run { socket.close(); return@launch }
                if (firstLine.length > LanConstants.MAX_MESSAGE_BYTES) { socket.close(); return@launch }

                val joinMsg = JSONObject(firstLine)
                if (joinMsg.optString("type") != LanProtocol.TYPE_JOIN) { socket.close(); return@launch }

                val expectedPass = currentPasswordHash
                if (expectedPass != null) {
                    val providedHash = joinMsg.optString("passwordHash", "")
                    if (providedHash != expectedPass) {
                        sendLineSafe(writer, JSONObject().apply {
                            put("type", LanProtocol.TYPE_ERROR)
                            put("message", "Incorrect room password.")
                        }.toString())
                        socket.close()
                        return@launch
                    }
                }

                val token = joinMsg.optString("token", UUID.randomUUID().toString())
                val nickname = joinMsg.optString("name", "Player").trim().take(18).ifEmpty { "Player" }
                val avatarIndex = joinMsg.optInt("avatarIndex", 1).coerceIn(0, 3)
                val photoBase64 = joinMsg.optString("photoBase64").takeIf { it.isNotEmpty() && it != "null" }?.take(42000)
                val eloRating = joinMsg.optInt("eloRating", 1000).coerceIn(100, 4000)

                val assignedId: String = stateMutex.withLock {
                    val existingId = reconnectTokenMap[token]
                    if (existingId != null && lobbyPlayers.any { it.id == existingId }) {
                        val idx = lobbyPlayers.indexOfFirst { it.id == existingId }
                        lobbyPlayers[idx] = lobbyPlayers[idx].copy(
                            isConnected = true,
                            name = nickname,
                            photoBase64 = photoBase64 ?: lobbyPlayers[idx].photoBase64
                        )
                        _gameState.value?.let { gs ->
                            _gameState.value = gs.copy(
                                players = gs.players.map {
                                    if (it.id == existingId) it.copy(isConnected = true, photoBase64 = photoBase64 ?: it.photoBase64) else it
                                }
                            )
                        }
                        emitLobbyNotif("$nickname reconnected!", LobbyVoiceType.PLAYER_JOINED, subjectName = nickname)
                        existingId
                    } else {
                        if (lobbyPlayers.size >= currentMaxPlayers) {
                            sendLineSafe(writer, JSONObject().apply {
                                put("type", LanProtocol.TYPE_ERROR)
                                put("message", "Room is full ($currentMaxPlayers/$currentMaxPlayers).")
                            }.toString())
                            socket.close()
                            return@launch
                        }
                        if (_gameState.value != null && _gameState.value?.phase != GamePhase.ROUND_OVER) {
                            sendLineSafe(writer, JSONObject().apply {
                                put("type", LanProtocol.TYPE_ERROR)
                                put("message", "Match already in progress.")
                            }.toString())
                            socket.close()
                            return@launch
                        }
                        val newId = "peer_${UUID.randomUUID().toString().take(6)}"
                        reconnectTokenMap[token] = newId
                        if (photoBase64 != null) {
                            ProfilePhotoManager.cachePeerPhoto(context, newId, photoBase64)
                        }
                        lobbyPlayers.add(
                            LobbyPlayer(
                                id = newId,
                                name = nickname,
                                avatarIndex = avatarIndex,
                                photoBase64 = photoBase64,
                                eloRating = eloRating,
                                isHost = false,
                                isConnected = true
                            )
                        )
                        emitLobbyNotif("$nickname joined the room.", LobbyVoiceType.PLAYER_JOINED, subjectName = nickname)
                        if (lobbyPlayers.size >= currentMaxPlayers) {
                            emitLobbyNotif("ROOM FULL! READY TO PLAY.", LobbyVoiceType.ROOM_FULL)
                        }
                        newId
                    }
                }

                val conn = ClientConnection(assignedId, socket, writer)
                clientHandlers[assignedId]?.socket?.close()
                clientHandlers[assignedId] = conn

                sendLineSafe(writer, JSONObject().apply {
                    put("type", LanProtocol.TYPE_JOIN_ACK)
                    put("playerId", assignedId)
                    put("roomId", currentRoomId)
                    put("roomName", currentRoomName)
                    put("hostUserId", currentHostUserId)
                    put("hostUsername", currentHostName)
                    put("maxPlayers", currentMaxPlayers)
                }.toString())

                stateMutex.withLock {
                    emitHostingState(isMatchActive = _gameState.value != null)
                    broadcastLobbyLocked(isMatchActive = _gameState.value != null, eventMessage = "$nickname joined the room.")
                    broadcastVoiceEventLocked(
                        VoiceEvent(
                            eventId = "lan_${currentRoomId}_${notifSeq.incrementAndGet()}_JOIN",
                            type = VoiceEventType.PLAYER_JOINED,
                            phrase = "$nickname has joined!",
                            actorName = nickname,
                            timestampMs = System.currentTimeMillis()
                        )
                    )
                    if (lobbyPlayers.size >= currentMaxPlayers) {
                        broadcastVoiceEventLocked(
                            VoiceEvent(
                                eventId = "lan_${currentRoomId}_${notifSeq.incrementAndGet()}_FULL",
                                type = VoiceEventType.ROOM_FULL,
                                phrase = "Room full! Ready to play!",
                                timestampMs = System.currentTimeMillis()
                            )
                        )
                    }
                    _gameState.value?.let { broadcastGameStateLocked(it) }
                }

                conn.job = launch {
                    try {
                        while (isActive && !socket.isClosed) {
                            val line = reader.readLine() ?: break
                            if (line.length > LanConstants.MAX_MESSAGE_BYTES) continue
                            handleHostIncomingAction(assignedId, line)
                        }
                    } catch (_: Exception) {
                    } finally {
                        handlePeerDisconnected(assignedId)
                    }
                }
            } catch (_: Exception) {
                try { socket.close() } catch (_: Exception) {}
            }
        }
    }

    private suspend fun handleHostIncomingAction(playerId: String, rawJson: String) {
        val msg = try { JSONObject(rawJson) } catch (_: Exception) { return }
        when (msg.optString("type")) {
            LanProtocol.TYPE_PING -> {
                clientHandlers[playerId]?.let {
                    sendLineSafe(it.writer, JSONObject().put("type", LanProtocol.TYPE_PONG).toString())
                }
            }
            LanProtocol.TYPE_LEAVE -> handlePeerDisconnected(playerId)
            LanProtocol.TYPE_PLAY_CARD -> {
                val cardId = msg.optString("cardId")
                val shapeName = msg.optString("chosenShape").takeIf { it.isNotEmpty() && it != "null" }
                applyAuthoritativeMove { gs ->
                    WhotEngine.playCard(gs, playerId, cardId, shapeName?.let { WhotShape.fromName(it) })
                }
            }
            LanProtocol.TYPE_CHOOSE_WHOT_SHAPE -> {
                val shape = WhotShape.fromName(msg.optString("shape"))
                applyAuthoritativeMove { gs -> WhotEngine.chooseWhotShape(gs, playerId, shape) }
            }
            LanProtocol.TYPE_DRAW_MARKET -> {
                applyAuthoritativeMove { gs -> WhotEngine.drawFromMarket(gs, playerId) }
            }
            LanProtocol.TYPE_ANNOUNCE -> {
                val type = AnnouncementType.entries.firstOrNull { it.name == msg.optString("announcement") } ?: return
                applyAuthoritativeMove { gs -> WhotEngine.makeAnnouncement(gs, playerId, type) }
            }
        }
    }

    private suspend fun applyAuthoritativeMove(action: (GameState) -> MoveResult) {
        stateMutex.withLock {
            val current = _gameState.value ?: return
            when (val res = action(current)) {
                is MoveResult.Success -> {
                    _gameState.value = res.state
                    broadcastGameStateLocked(res.state)
                }
                is MoveResult.Invalid -> _toastErrors.tryEmit(res.reason)
            }
        }
    }

    private suspend fun handlePeerDisconnected(playerId: String) {
        clientHandlers.remove(playerId)
        stateMutex.withLock {
            val idx = lobbyPlayers.indexOfFirst { it.id == playerId }
            val peerName = if (idx != -1) lobbyPlayers[idx].name else "Player"
            if (idx != -1) {
                if (_gameState.value == null) lobbyPlayers.removeAt(idx)
                else lobbyPlayers[idx] = lobbyPlayers[idx].copy(isConnected = false)
            }
            _gameState.value?.let { gs ->
                val updated = gs.copy(
                    players = gs.players.map { if (it.id == playerId) it.copy(isConnected = false) else it }
                )
                _gameState.value = updated
                broadcastGameStateLocked(updated)
            }
            emitLobbyNotif("$peerName left the room.", LobbyVoiceType.PLAYER_LEFT, subjectName = peerName)
            emitHostingState(isMatchActive = _gameState.value != null)
            broadcastLobbyLocked(isMatchActive = _gameState.value != null, eventMessage = "$peerName left the room.")
            broadcastVoiceEventLocked(
                VoiceEvent(
                    eventId = "lan_${currentRoomId}_${notifSeq.incrementAndGet()}_LEAVE",
                    type = VoiceEventType.PLAYER_LEFT,
                    phrase = "$peerName has left!",
                    actorName = peerName,
                    timestampMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun emitHostingState(isMatchActive: Boolean) {
        val localIp = getLocalIpv4Addresses().firstOrNull() ?: "192.168.43.1"
        _connectionState.value = LanConnectionState.Hosting(
            roomId = currentRoomId,
            roomName = currentRoomName,
            hostUserId = currentHostUserId,
            hostUsername = currentHostName,
            hostIp = localIp,
            maxPlayers = currentMaxPlayers,
            isPublic = currentIsPublic,
            requiresPassword = currentPasswordHash != null,
            aiDifficulty = currentAiDifficulty,
            players = lobbyPlayers.toList(),
            houseRules = currentHouseRules,
            isMatchActive = isMatchActive
        )
    }

    private fun broadcastLobbyLocked(isMatchActive: Boolean, eventMessage: String? = null) {
        val payload = LanProtocol.encodeLobbyUpdate(
            roomId = currentRoomId,
            roomName = currentRoomName,
            hostUserId = currentHostUserId,
            hostUsername = currentHostName,
            maxPlayers = currentMaxPlayers,
            players = lobbyPlayers,
            houseRules = currentHouseRules,
            isMatchActive = isMatchActive,
            eventMessage = eventMessage
        )
        clientHandlers.values.forEach { conn -> sendLineSafe(conn.writer, payload) }
    }

    private fun broadcastVoiceEventLocked(event: VoiceEvent) {
        _voiceEvents.tryEmit(event)
        val payload = LanProtocol.encodeVoiceEvent(event)
        clientHandlers.values.forEach { conn -> sendLineSafe(conn.writer, payload) }
    }

    private fun broadcastGameStateLocked(state: GameState) {
        clientHandlers.values.forEach { conn ->
            val msg = JSONObject().apply {
                put("type", LanProtocol.TYPE_STATE_UPDATE)
                put("state", state.toRedactedJsonForPlayer(conn.playerId))
            }.toString()
            sendLineSafe(conn.writer, msg)
        }
    }

    // --- CLIENT API ---

    fun startDiscovery() {
        stopAll()
        isHostRole = false
        discoveredRoomsMap.clear()
        _connectionState.value = LanConnectionState.Discovering(emptyList())
        acquireMulticastLock()

        discoveryJob = scope.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(LanConstants.UDP_DISCOVERY_PORT))
                    soTimeout = 1200
                }
                val buffer = ByteArray(4096)
                while (isActive) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        socket.receive(packet)
                        val senderIp = packet.address.hostAddress ?: continue
                        val raw = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        LanProtocol.decodeDiscoveryBeacon(raw, senderIp)?.let { room ->
                            discoveredRoomsMap[room.roomId] = room.copy(lastSeenMs = System.currentTimeMillis())
                        }
                    } catch (_: Exception) {}
                    val now = System.currentTimeMillis()
                    discoveredRoomsMap.entries.removeIf { now - it.value.lastSeenMs > LanConstants.ROOM_STALE_MS }
                    _connectionState.value = LanConnectionState.Discovering(
                        discoveredRoomsMap.values.sortedBy { it.roomName }
                    )
                }
            } catch (e: Exception) {
                if (isActive) {
                    _connectionState.value = LanConnectionState.Error("Discovery unavailable: ${e.message}. Use direct Host IP.")
                }
            } finally {
                socket?.close()
                releaseMulticastLock()
            }
        }
    }

    fun joinRoom(
        hostIp: String,
        port: Int = LanConstants.TCP_PORT,
        nickname: String,
        avatarIndex: Int,
        photoBase64: String?,
        eloRating: Int,
        roomPassword: String = ""
    ) {
        stopAll()
        isHostRole = false
        val cleanIp = hostIp.trim()
        if (cleanIp.isEmpty()) {
            _connectionState.value = LanConnectionState.Error("Enter the host phone's IP address.")
            return
        }
        _connectionState.value = LanConnectionState.Connecting(cleanIp)

        clientReadJob = scope.launch {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(cleanIp, port), 6000)
                socket.tcpNoDelay = true
                clientSocket = socket
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                clientWriter = writer

                val joinMsg = JSONObject().apply {
                    put("type", LanProtocol.TYPE_JOIN)
                    put("name", nickname.trim().ifEmpty { "Player" })
                    put("avatarIndex", avatarIndex)
                    put("photoBase64", photoBase64?.take(42000) ?: JSONObject.NULL)
                    put("eloRating", eloRating)
                    put("passwordHash", roomPassword.trim().takeIf { it.isNotEmpty() }?.let { RankingSystem.sha256Hex(it) } ?: "")
                    put("token", myReconnectToken)
                }.toString()
                sendLineSafe(writer, joinMsg)

                val ackLine = reader.readLine() ?: throw IllegalStateException("Host closed the connection.")
                val ack = JSONObject(ackLine)
                if (ack.optString("type") == LanProtocol.TYPE_ERROR) {
                    throw IllegalStateException(ack.optString("message", "Could not join room."))
                }
                val assignedId = ack.getString("playerId")
                val roomId = ack.optString("roomId", "")
                val roomName = ack.optString("roomName", "Whot Table").ifBlank { "Whot Table" }
                val hostUserId = ack.optString("hostUserId", "")
                val hostUsername = ack.optString("hostUsername", "Host").ifBlank { "Host" }
                val maxP = ack.optInt("maxPlayers", 4)
                _localPlayerId.value = assignedId

                _connectionState.value = LanConnectionState.JoinedLobby(
                    roomId = roomId,
                    roomName = roomName,
                    hostUserId = hostUserId,
                    hostUsername = hostUsername,
                    hostIp = cleanIp,
                    localPlayerId = assignedId,
                    maxPlayers = maxP,
                    players = emptyList(),
                    houseRules = HouseRules(),
                    isMatchActive = false
                )

                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    if (line.length > LanConstants.MAX_MESSAGE_BYTES) continue
                    val msg = JSONObject(line)
                    when (msg.optString("type")) {
                        LanProtocol.TYPE_LOBBY_UPDATE -> {
                            val players = LanProtocol.decodeLobbyPlayers(msg)
                            players.forEach { p ->
                                if (p.photoBase64 != null) ProfilePhotoManager.cachePeerPhoto(context, p.id, p.photoBase64)
                            }
                            val rules = msg.optJSONObject("houseRules")?.let { HouseRules.fromJson(it) } ?: HouseRules()
                            val active = msg.optBoolean("isMatchActive", false)
                            msg.optString("eventMessage").takeIf { it.isNotEmpty() }?.let { ev ->
                                emitLobbyNotif(ev, LobbyVoiceType.NONE)
                            }
                            _connectionState.value = LanConnectionState.JoinedLobby(
                                roomId = msg.optString("roomId", roomId),
                                roomName = msg.optString("roomName", roomName).ifBlank { "Whot Table" },
                                hostUserId = msg.optString("hostUserId", hostUserId),
                                hostUsername = msg.optString("hostUsername", hostUsername).ifBlank { "Host" },
                                hostIp = cleanIp,
                                localPlayerId = assignedId,
                                maxPlayers = msg.optInt("maxPlayers", maxP),
                                players = players,
                                houseRules = rules,
                                isMatchActive = active
                            )
                        }
                        LanProtocol.TYPE_VOICE_EVENT -> {
                            msg.optJSONObject("voiceEvent")?.let { VoiceEvent.fromJson(it) }?.let { ve ->
                                _voiceEvents.tryEmit(ve)
                            }
                        }
                        LanProtocol.TYPE_STATE_UPDATE -> {
                            _gameState.value = GameState.fromJson(msg.getJSONObject("state"))
                        }
                        LanProtocol.TYPE_ERROR -> {
                            _toastErrors.tryEmit(msg.optString("message", "Move rejected by host."))
                        }
                    }
                }
                if (isActive) {
                    _connectionState.value = LanConnectionState.Error("Host disconnected from the match.")
                }
            } catch (e: Exception) {
                if (isActive) {
                    _connectionState.value = LanConnectionState.Error(e.message ?: "Unable to connect to $cleanIp.")
                }
            }
        }
    }

    // --- UNIFIED ACTION DISPATCH ---

    fun sendPlayCard(cardId: String, chosenShape: WhotShape? = null) {
        val pid = _localPlayerId.value ?: return
        if (isHostRole) {
            scope.launch { applyAuthoritativeMove { gs -> WhotEngine.playCard(gs, pid, cardId, chosenShape) } }
        } else {
            sendClientMessage(JSONObject().apply {
                put("type", LanProtocol.TYPE_PLAY_CARD)
                put("cardId", cardId)
                put("chosenShape", chosenShape?.name ?: JSONObject.NULL)
            })
        }
    }

    fun sendChooseWhotShape(shape: WhotShape) {
        val pid = _localPlayerId.value ?: return
        if (isHostRole) {
            scope.launch { applyAuthoritativeMove { gs -> WhotEngine.chooseWhotShape(gs, pid, shape) } }
        } else {
            sendClientMessage(JSONObject().apply {
                put("type", LanProtocol.TYPE_CHOOSE_WHOT_SHAPE)
                put("shape", shape.name)
            })
        }
    }

    fun sendDrawMarket() {
        val pid = _localPlayerId.value ?: return
        if (isHostRole) {
            scope.launch { applyAuthoritativeMove { gs -> WhotEngine.drawFromMarket(gs, pid) } }
        } else {
            sendClientMessage(JSONObject().apply { put("type", LanProtocol.TYPE_DRAW_MARKET) })
        }
    }

    fun sendAnnouncement(type: AnnouncementType) {
        val pid = _localPlayerId.value ?: return
        if (isHostRole) {
            scope.launch { applyAuthoritativeMove { gs -> WhotEngine.makeAnnouncement(gs, pid, type) } }
        } else {
            sendClientMessage(JSONObject().apply {
                put("type", LanProtocol.TYPE_ANNOUNCE)
                put("announcement", type.name)
            })
        }
    }

    fun updateHostAiTurnIfNeeded(state: GameState) {
        if (!isHostRole || state.phase != GamePhase.PLAYING || !state.currentPlayer.isAi) return
        scope.launch {
            delay(1450L)
            stateMutex.withLock {
                val latest = _gameState.value ?: return@withLock
                if (latest.phase != GamePhase.PLAYING || !latest.currentPlayer.isAi) return@withLock
                val decision = WhotAi.chooseMove(latest, latest.currentPlayerIndex)
                val next = if (decision.cardId != null) {
                    WhotEngine.playCard(latest, latest.currentPlayer.id, decision.cardId, decision.chosenShape)
                } else {
                    WhotEngine.drawFromMarket(latest, latest.currentPlayer.id)
                }
                if (next is MoveResult.Success) {
                    _gameState.value = next.state
                    broadcastGameStateLocked(next.state)
                }
            }
        }
    }

    fun hostRematch() {
        if (!isHostRole) return
        scope.launch {
            stateMutex.withLock {
                val prev = _gameState.value ?: return@withLock
                val newState = WhotEngine.startNewGame(
                    players = prev.players.map { it.copy(isEliminated = false) },
                    mode = GameMode.LOCAL_MULTIPLAYER,
                    houseRules = currentHouseRules,
                    roundNumber = prev.roundNumber + 1
                )
                _gameState.value = newState
                broadcastGameStateLocked(newState)
            }
        }
    }

    private fun emitLobbyNotif(msg: String, voiceType: LobbyVoiceType, subjectName: String = "", remainingSlots: Int = 0) {
        _lobbyNotifications.tryEmit(LobbyNotification(notifSeq.incrementAndGet(), msg, voiceType, subjectName, remainingSlots))
    }

    private fun sendClientMessage(obj: JSONObject) {
        val writer = clientWriter ?: return
        scope.launch { sendLineSafe(writer, obj.toString()) }
    }

    private fun sendLineSafe(writer: BufferedWriter, line: String) {
        try {
            synchronized(writer) {
                writer.write(line)
                writer.newLine()
                writer.flush()
            }
        } catch (_: Exception) {}
    }

    fun stopAll() {
        beaconJob?.cancel(); acceptJob?.cancel(); discoveryJob?.cancel(); clientReadJob?.cancel()
        beaconJob = null; acceptJob = null; discoveryJob = null; clientReadJob = null
        clientHandlers.values.forEach { conn ->
            conn.job?.cancel()
            try { conn.socket.close() } catch (_: Exception) {}
        }
        clientHandlers.clear()
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        try { clientSocket?.close() } catch (_: Exception) {}
        clientSocket = null
        clientWriter = null
        releaseMulticastLock()
        _gameState.value = null
        _connectionState.value = LanConnectionState.Idle
    }

    private fun acquireMulticastLock() {
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wm?.createMulticastLock("naija_whot_discovery")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {}
    }

    private fun releaseMulticastLock() {
        try { if (multicastLock?.isHeld == true) multicastLock?.release() } catch (_: Exception) {}
        multicastLock = null
    }

    fun getLocalIpv4Addresses(): List<String> {
        val result = mutableListOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList() ?: emptyList()
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.43.") || ip.startsWith("192.168.") || ip.startsWith("10.")) {
                            result.add(0, ip)
                        } else result.add(ip)
                    }
                }
            }
        } catch (_: Exception) {}
        return result.distinct()
    }

    private fun getBroadcastAddresses(): List<InetAddress> {
        val targets = mutableListOf<InetAddress>()
        try {
            targets.add(InetAddress.getByName("255.255.255.255"))
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList() ?: emptyList()
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (ifAddr in intf.interfaceAddresses) {
                    ifAddr.broadcast?.let { targets.add(it) }
                }
            }
        } catch (_: Exception) {}
        return targets.distinct()
    }
}
