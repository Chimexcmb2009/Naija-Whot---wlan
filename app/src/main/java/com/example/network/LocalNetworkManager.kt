package com.example.network

import android.content.Context
import android.net.wifi.WifiManager
import com.example.game.AiDifficulty
import com.example.game.AnnouncementType
import com.example.game.GameMode
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.HouseRules
import com.example.game.MoveResult
import com.example.game.PlayerState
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

/**
 * Authoritative Local Wi-Fi / Hotspot Multiplayer engine using TCP sockets
 * for reliable game state sync and UDP broadcasts for zero-internet discovery.
 */
class LocalNetworkManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateMutex = Mutex()

    private val _connectionState = MutableStateFlow<LanConnectionState>(LanConnectionState.Idle)
    val connectionState: StateFlow<LanConnectionState> = _connectionState.asStateFlow()

    private val _gameState = MutableStateFlow<GameState?>(null)
    val gameState: StateFlow<GameState?> = _gameState.asStateFlow()

    private val _toastErrors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastErrors: SharedFlow<String> = _toastErrors.asSharedFlow()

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
    private val reconnectTokenMap = ConcurrentHashMap<String, String>() // token -> playerId
    private val discoveredRoomsMap = ConcurrentHashMap<String, DiscoveredRoom>()

    private var currentRoomId: String = ""
    private var currentRoomName: String = ""
    private var currentHostName: String = ""
    private var currentMaxPlayers: Int = 4
    private var currentHouseRules: HouseRules = HouseRules()
    private val lobbyPlayers = mutableListOf<LobbyPlayer>()
    private var myReconnectToken: String = UUID.randomUUID().toString()
    private var isHostRole: Boolean = false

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
        maxPlayers: Int,
        houseRules: HouseRules
    ) {
        stopAll()
        isHostRole = true
        currentRoomId = UUID.randomUUID().toString().take(8)
        currentRoomName = roomName.trim().ifEmpty { "$hostNickname's Table" }
        currentHostName = hostNickname.trim().ifEmpty { "Host" }
        currentMaxPlayers = maxPlayers.coerceIn(2, 4)
        currentHouseRules = houseRules
        val hostId = "host_${UUID.randomUUID().toString().take(6)}"
        _localPlayerId.value = hostId

        val hostPlayer = LobbyPlayer(
            id = hostId,
            name = currentHostName,
            avatarIndex = hostAvatarIndex,
            isHost = true,
            isConnected = true
        )
        lobbyPlayers.clear()
        lobbyPlayers.add(hostPlayer)

        val localIp = getLocalIpv4Addresses().firstOrNull() ?: "192.168.43.1"
        _connectionState.value = LanConnectionState.Hosting(
            roomId = currentRoomId,
            roomName = currentRoomName,
            hostIp = localIp,
            maxPlayers = currentMaxPlayers,
            players = lobbyPlayers.toList(),
            houseRules = currentHouseRules,
            isMatchActive = false
        )

        acceptJob = scope.launch {
            try {
                val server = ServerSocket()
                server.reuseAddress = true
                server.bind(InetSocketAddress(LanConstants.TCP_PORT))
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

        beaconJob = scope.launch {
            var udpSocket: DatagramSocket? = null
            try {
                udpSocket = DatagramSocket().apply { broadcast = true }
                while (isActive) {
                    val beacon = LanProtocol.encodeDiscoveryBeacon(
                        roomId = currentRoomId,
                        roomName = currentRoomName,
                        hostName = currentHostName,
                        port = LanConstants.TCP_PORT,
                        playerCount = lobbyPlayers.size,
                        maxPlayers = currentMaxPlayers,
                        modeLabel = "Local Match"
                    )
                    val data = beacon.toByteArray(Charsets.UTF_8)
                    val targets = getBroadcastAddresses()
                    for (addr in targets) {
                        try {
                            val packet = DatagramPacket(data, data.size, addr, LanConstants.UDP_DISCOVERY_PORT)
                            udpSocket.send(packet)
                        } catch (_: Exception) {
                        }
                    }
                    delay(LanConstants.BEACON_INTERVAL_MS)
                }
            } catch (_: Exception) {
            } finally {
                udpSocket?.close()
            }
        }
    }

    fun updateHostHouseRules(rules: HouseRules) {
        if (!isHostRole) return
        currentHouseRules = rules
        scope.launch {
            stateMutex.withLock {
                emitHostingState()
                broadcastLobbyLocked()
            }
        }
    }

    fun hostStartMatch(fillEmptyWithAi: Boolean = false) {
        if (!isHostRole) return
        scope.launch {
            stateMutex.withLock {
                val activeList = lobbyPlayers.toMutableList()
                if (fillEmptyWithAi && activeList.size < currentMaxPlayers) {
                    val aiNames = listOf("Ada", "Tunde", "Chidi")
                    var idx = 0
                    while (activeList.size < currentMaxPlayers) {
                        val aiName = aiNames[idx % aiNames.size]
                        activeList.add(
                            LobbyPlayer(
                                id = "ai_${idx + 1}",
                                name = "$aiName (AI)",
                                avatarIndex = (idx + 1) % 4,
                                isHost = false,
                                isConnected = true,
                                isAi = true
                            )
                        )
                        idx++
                    }
                }
                if (activeList.size < 2) {
                    _toastErrors.tryEmit("Wait for at least 1 other player to join (or enable AI fill).")
                    return@withLock
                }

                val players = activeList.map { lp ->
                    PlayerState(
                        id = lp.id,
                        name = lp.name,
                        avatarIndex = lp.avatarIndex,
                        isAi = lp.isAi,
                        difficulty = AiDifficulty.NORMAL,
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
                emitHostingState(isMatchActive = true)
                broadcastLobbyLocked(isMatchActive = true)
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
                val firstLine = reader.readLine() ?: run {
                    socket.close()
                    return@launch
                }
                if (firstLine.length > LanConstants.MAX_MESSAGE_BYTES) {
                    socket.close()
                    return@launch
                }
                val joinMsg = JSONObject(firstLine)
                if (joinMsg.optString("type") != LanProtocol.TYPE_JOIN) {
                    socket.close()
                    return@launch
                }

                val token = joinMsg.optString("token", UUID.randomUUID().toString())
                val nickname = joinMsg.optString("name", "Player").trim().take(18).ifEmpty { "Player" }
                val avatarIndex = joinMsg.optInt("avatarIndex", 1).coerceIn(0, 3)

                val assignedId: String = stateMutex.withLock {
                    val existingId = reconnectTokenMap[token]
                    if (existingId != null && lobbyPlayers.any { it.id == existingId }) {
                        // Reconnection!
                        val idx = lobbyPlayers.indexOfFirst { it.id == existingId }
                        lobbyPlayers[idx] = lobbyPlayers[idx].copy(isConnected = true, name = nickname)
                        _gameState.value?.let { gs ->
                            val updated = gs.copy(
                                players = gs.players.map {
                                    if (it.id == existingId) it.copy(isConnected = true) else it
                                }
                            )
                            _gameState.value = updated
                        }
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
                                put("message", "Match is already in progress.")
                            }.toString())
                            socket.close()
                            return@launch
                        }
                        val newId = "peer_${UUID.randomUUID().toString().take(6)}"
                        reconnectTokenMap[token] = newId
                        lobbyPlayers.add(
                            LobbyPlayer(
                                id = newId,
                                name = nickname,
                                avatarIndex = avatarIndex,
                                isHost = false,
                                isConnected = true
                            )
                        )
                        newId
                    }
                }

                val conn = ClientConnection(assignedId, socket, writer)
                clientHandlers[assignedId]?.socket?.close()
                clientHandlers[assignedId] = conn

                sendLineSafe(writer, JSONObject().apply {
                    put("type", LanProtocol.TYPE_JOIN_ACK)
                    put("playerId", assignedId)
                    put("roomName", currentRoomName)
                }.toString())

                stateMutex.withLock {
                    emitHostingState(isMatchActive = _gameState.value != null)
                    broadcastLobbyLocked(isMatchActive = _gameState.value != null)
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
                val chosenShape = shapeName?.let { WhotShape.fromName(it) }
                applyAuthoritativeMove { gs ->
                    WhotEngine.playCard(gs, playerId, cardId, chosenShape)
                }
            }
            LanProtocol.TYPE_CHOOSE_WHOT_SHAPE -> {
                val shape = WhotShape.fromName(msg.optString("shape"))
                applyAuthoritativeMove { gs ->
                    WhotEngine.chooseWhotShape(gs, playerId, shape)
                }
            }
            LanProtocol.TYPE_DRAW_MARKET -> {
                applyAuthoritativeMove { gs ->
                    WhotEngine.drawFromMarket(gs, playerId)
                }
            }
            LanProtocol.TYPE_ANNOUNCE -> {
                val type = AnnouncementType.entries.firstOrNull {
                    it.name == msg.optString("announcement")
                } ?: return
                applyAuthoritativeMove { gs ->
                    WhotEngine.makeAnnouncement(gs, playerId, type)
                }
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
                is MoveResult.Invalid -> {
                    _toastErrors.tryEmit(res.reason)
                }
            }
        }
    }

    private suspend fun handlePeerDisconnected(playerId: String) {
        clientHandlers.remove(playerId)
        stateMutex.withLock {
            val idx = lobbyPlayers.indexOfFirst { it.id == playerId }
            if (idx != -1) {
                if (_gameState.value == null) {
                    lobbyPlayers.removeAt(idx)
                } else {
                    lobbyPlayers[idx] = lobbyPlayers[idx].copy(isConnected = false)
                }
            }
            _gameState.value?.let { gs ->
                val updated = gs.copy(
                    players = gs.players.map {
                        if (it.id == playerId) it.copy(isConnected = false) else it
                    }
                )
                _gameState.value = updated
                broadcastGameStateLocked(updated)
            }
            emitHostingState(isMatchActive = _gameState.value != null)
            broadcastLobbyLocked(isMatchActive = _gameState.value != null)
        }
    }

    private fun emitHostingState(isMatchActive: Boolean = false) {
        val localIp = getLocalIpv4Addresses().firstOrNull() ?: "192.168.43.1"
        _connectionState.value = LanConnectionState.Hosting(
            roomId = currentRoomId,
            roomName = currentRoomName,
            hostIp = localIp,
            maxPlayers = currentMaxPlayers,
            players = lobbyPlayers.toList(),
            houseRules = currentHouseRules,
            isMatchActive = isMatchActive
        )
    }

    private fun broadcastLobbyLocked(isMatchActive: Boolean = false) {
        val payload = LanProtocol.encodeLobbyUpdate(currentRoomName, lobbyPlayers, currentHouseRules, isMatchActive)
        clientHandlers.values.forEach { conn ->
            sendLineSafe(conn.writer, payload)
        }
    }

    private fun broadcastGameStateLocked(state: GameState) {
        clientHandlers.values.forEach { conn ->
            val redacted = state.toRedactedJsonForPlayer(conn.playerId)
            val msg = JSONObject().apply {
                put("type", LanProtocol.TYPE_STATE_UPDATE)
                put("state", redacted)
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
                        val room = LanProtocol.decodeDiscoveryBeacon(raw, senderIp)
                        if (room != null) {
                            discoveredRoomsMap[room.roomId] = room.copy(lastSeenMs = System.currentTimeMillis())
                        }
                    } catch (_: Exception) {
                        // Timeout tick to prune stale rooms.
                    }
                    val now = System.currentTimeMillis()
                    discoveredRoomsMap.entries.removeIf { now - it.value.lastSeenMs > LanConstants.ROOM_STALE_MS }
                    _connectionState.value = LanConnectionState.Discovering(
                        discoveredRoomsMap.values.sortedBy { it.roomName }
                    )
                }
            } catch (e: Exception) {
                if (isActive) {
                    _connectionState.value = LanConnectionState.Error("Discovery unavailable: ${e.message}. You can still join via Host IP.")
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
        avatarIndex: Int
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
                    put("token", myReconnectToken)
                }.toString()
                sendLineSafe(writer, joinMsg)

                val ackLine = reader.readLine()
                    ?: throw IllegalStateException("Host closed the connection.")
                val ack = JSONObject(ackLine)
                if (ack.optString("type") == LanProtocol.TYPE_ERROR) {
                    throw IllegalStateException(ack.optString("message", "Could not join room."))
                }
                val assignedId = ack.getString("playerId")
                val roomName = ack.optString("roomName", "Whot Table")
                _localPlayerId.value = assignedId

                _connectionState.value = LanConnectionState.JoinedLobby(
                    roomName = roomName,
                    hostIp = cleanIp,
                    localPlayerId = assignedId,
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
                            val rules = msg.optJSONObject("houseRules")?.let { HouseRules.fromJson(it) } ?: HouseRules()
                            val active = msg.optBoolean("isMatchActive", false)
                            _connectionState.value = LanConnectionState.JoinedLobby(
                                roomName = msg.optString("roomName", roomName),
                                hostIp = cleanIp,
                                localPlayerId = assignedId,
                                players = players,
                                houseRules = rules,
                                isMatchActive = active
                            )
                        }
                        LanProtocol.TYPE_STATE_UPDATE -> {
                            val stateObj = msg.getJSONObject("state")
                            _gameState.value = GameState.fromJson(stateObj)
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
                    _connectionState.value = LanConnectionState.Error(
                        e.message ?: "Unable to connect to $cleanIp."
                    )
                }
            }
        }
    }

    // --- UNIFIED ACTION DISPATCH ---

    fun sendPlayCard(cardId: String, chosenShape: WhotShape? = null) {
        val pid = _localPlayerId.value ?: return
        if (isHostRole) {
            scope.launch {
                applyAuthoritativeMove { gs -> WhotEngine.playCard(gs, pid, cardId, chosenShape) }
            }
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
            scope.launch {
                applyAuthoritativeMove { gs -> WhotEngine.chooseWhotShape(gs, pid, shape) }
            }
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
            scope.launch {
                applyAuthoritativeMove { gs -> WhotEngine.drawFromMarket(gs, pid) }
            }
        } else {
            sendClientMessage(JSONObject().apply {
                put("type", LanProtocol.TYPE_DRAW_MARKET)
            })
        }
    }

    fun sendAnnouncement(type: AnnouncementType) {
        val pid = _localPlayerId.value ?: return
        if (isHostRole) {
            scope.launch {
                applyAuthoritativeMove { gs -> WhotEngine.makeAnnouncement(gs, pid, type) }
            }
        } else {
            sendClientMessage(JSONObject().apply {
                put("type", LanProtocol.TYPE_ANNOUNCE)
                put("announcement", type.name)
            })
        }
    }

    fun updateHostAiTurnIfNeeded(state: GameState) {
        if (!isHostRole || state.phase != GamePhase.PLAYING) return
        val current = state.currentPlayer
        if (!current.isAi) return
        scope.launch {
            delay(850L)
            stateMutex.withLock {
                val latest = _gameState.value ?: return@withLock
                if (latest.phase != GamePhase.PLAYING || !latest.currentPlayer.isAi) return@withLock
                val decision = com.example.game.WhotAi.chooseMove(latest, latest.currentPlayerIndex)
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

    private fun sendClientMessage(obj: JSONObject) {
        val writer = clientWriter ?: return
        scope.launch {
            sendLineSafe(writer, obj.toString())
        }
    }

    private fun sendLineSafe(writer: BufferedWriter, line: String) {
        try {
            synchronized(writer) {
                writer.write(line)
                writer.newLine()
                writer.flush()
            }
        } catch (_: Exception) {
        }
    }

    fun stopAll() {
        beaconJob?.cancel()
        acceptJob?.cancel()
        discoveryJob?.cancel()
        clientReadJob?.cancel()
        beaconJob = null
        acceptJob = null
        discoveryJob = null
        clientReadJob = null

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
        } catch (_: Exception) {
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        } catch (_: Exception) {
        }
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
                        // Prioritize hotspot/Wi-Fi ranges first.
                        if (ip.startsWith("192.168.43.") || ip.startsWith("192.168.") || ip.startsWith("10.")) {
                            result.add(0, ip)
                        } else {
                            result.add(ip)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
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
        } catch (_: Exception) {
        }
        return targets.distinct()
    }
}
