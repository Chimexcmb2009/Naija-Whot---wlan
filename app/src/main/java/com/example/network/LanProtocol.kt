package com.example.network

import com.example.game.AiDifficulty
import com.example.game.HouseRules
import com.example.game.RankTier
import com.example.game.RankingSystem
import org.json.JSONArray
import org.json.JSONObject

object LanConstants {
    const val TCP_PORT = 45455
    const val UDP_DISCOVERY_PORT = 45456
    const val NSD_SERVICE_TYPE = "_naijawhot._tcp."
    const val DISCOVERY_MAGIC = "NAIJA_WHOT_UNLEASHED_V2"
    const val MAX_MESSAGE_BYTES = 131072 // Allows lightweight compressed profile photos
    const val BEACON_INTERVAL_MS = 1200L
    const val ROOM_STALE_MS = 5000L
}

data class DiscoveredRoom(
    val roomId: String,
    val roomName: String,
    val hostUserId: String = "",
    val hostUsername: String = "Host",
    val hostName: String = hostUsername,
    val hostIp: String,
    val port: Int,
    val playerCount: Int,
    val maxPlayers: Int,
    val modeLabel: String,
    val requiresPassword: Boolean = false,
    val lastSeenMs: Long = System.currentTimeMillis()
)

data class LobbyPlayer(
    val id: String,
    val name: String,
    val avatarIndex: Int,
    val photoBase64: String? = null,
    val eloRating: Int = 1000,
    val isHost: Boolean,
    val isConnected: Boolean = true,
    val isAi: Boolean = false
) {
    val rankTier: RankTier get() = RankingSystem.tierForElo(eloRating)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("avatarIndex", avatarIndex)
        put("photoBase64", photoBase64 ?: JSONObject.NULL)
        put("eloRating", eloRating)
        put("isHost", isHost)
        put("isConnected", isConnected)
        put("isAi", isAi)
    }

    companion object {
        fun fromJson(obj: JSONObject): LobbyPlayer = LobbyPlayer(
            id = obj.getString("id"),
            name = obj.getString("name"),
            avatarIndex = obj.optInt("avatarIndex", 0),
            photoBase64 = obj.optString("photoBase64").takeIf { it.isNotEmpty() && it != "null" },
            eloRating = obj.optInt("eloRating", 1000),
            isHost = obj.optBoolean("isHost", false),
            isConnected = obj.optBoolean("isConnected", true),
            isAi = obj.optBoolean("isAi", false)
        )
    }
}

data class LobbyNotification(
    val id: Long,
    val message: String,
    val voiceType: LobbyVoiceType = LobbyVoiceType.NONE,
    val subjectName: String = "",
    val remainingSlots: Int = 0
)

enum class LobbyVoiceType {
    NONE,
    PLAYER_JOINED,
    PLAYER_LEFT,
    WAITING,
    ROOM_FULL,
    GAME_STARTING
}

sealed interface LanConnectionState {
    data object Idle : LanConnectionState
    data class Hosting(
        val roomId: String,
        val roomName: String,
        val hostUserId: String = "",
        val hostUsername: String = "Host",
        val hostIp: String,
        val maxPlayers: Int,
        val isPublic: Boolean,
        val requiresPassword: Boolean,
        val aiDifficulty: AiDifficulty,
        val players: List<LobbyPlayer>,
        val houseRules: HouseRules,
        val isMatchActive: Boolean = false
    ) : LanConnectionState {
        val remainingSlots: Int get() = (maxPlayers - players.size).coerceAtLeast(0)
        val isFull: Boolean get() = players.size >= maxPlayers
    }

    data class Discovering(val rooms: List<DiscoveredRoom>) : LanConnectionState
    data class Connecting(val hostIp: String) : LanConnectionState
    data class JoinedLobby(
        val roomId: String = "",
        val roomName: String,
        val hostUserId: String = "",
        val hostUsername: String = "Host",
        val hostIp: String,
        val localPlayerId: String,
        val maxPlayers: Int,
        val players: List<LobbyPlayer>,
        val houseRules: HouseRules,
        val isMatchActive: Boolean = false
    ) : LanConnectionState {
        val remainingSlots: Int get() = (maxPlayers - players.size).coerceAtLeast(0)
    }

    data class Error(val message: String) : LanConnectionState
}

object LanProtocol {
    const val TYPE_JOIN = "JOIN"
    const val TYPE_JOIN_ACK = "JOIN_ACK"
    const val TYPE_LOBBY_UPDATE = "LOBBY_UPDATE"
    const val TYPE_STATE_UPDATE = "STATE_UPDATE"
    const val TYPE_VOICE_EVENT = "VOICE_EVENT"
    const val TYPE_PLAY_CARD = "PLAY_CARD"
    const val TYPE_CHOOSE_WHOT_SHAPE = "CHOOSE_WHOT_SHAPE"
    const val TYPE_DRAW_MARKET = "DRAW_MARKET"
    const val TYPE_ANNOUNCE = "ANNOUNCE"
    const val TYPE_ERROR = "ERROR"
    const val TYPE_PING = "PING"
    const val TYPE_PONG = "PONG"
    const val TYPE_LEAVE = "LEAVE"

    fun encodeDiscoveryBeacon(
        roomId: String,
        roomName: String,
        hostUserId: String = "",
        hostUsername: String,
        port: Int,
        playerCount: Int,
        maxPlayers: Int,
        modeLabel: String,
        requiresPassword: Boolean
    ): String = JSONObject().apply {
        put("magic", LanConstants.DISCOVERY_MAGIC)
        put("roomId", roomId)
        put("roomName", roomName)
        put("hostUserId", hostUserId)
        put("hostUsername", hostUsername)
        put("hostName", hostUsername)
        put("port", port)
        put("playerCount", playerCount)
        put("maxPlayers", maxPlayers)
        put("modeLabel", modeLabel)
        put("requiresPassword", requiresPassword)
    }.toString()

    fun decodeDiscoveryBeacon(raw: String, senderIp: String): DiscoveredRoom? = try {
        val obj = JSONObject(raw)
        if (obj.optString("magic") != LanConstants.DISCOVERY_MAGIC) return null
        val hostUser = obj.optString("hostUsername").ifBlank { obj.optString("hostName", "Host") }
        DiscoveredRoom(
            roomId = obj.getString("roomId"),
            roomName = obj.optString("roomName", "Whot Table").ifBlank { "Whot Table" },
            hostUserId = obj.optString("hostUserId", ""),
            hostUsername = hostUser,
            hostName = hostUser,
            hostIp = senderIp,
            port = obj.optInt("port", LanConstants.TCP_PORT),
            playerCount = obj.optInt("playerCount", 1),
            maxPlayers = obj.optInt("maxPlayers", 4),
            modeLabel = obj.optString("modeLabel", "Local Match"),
            requiresPassword = obj.optBoolean("requiresPassword", false)
        )
    } catch (_: Exception) {
        null
    }

    fun encodeLobbyUpdate(
        roomId: String = "",
        roomName: String,
        hostUserId: String = "",
        hostUsername: String = "Host",
        maxPlayers: Int,
        players: List<LobbyPlayer>,
        houseRules: HouseRules,
        isMatchActive: Boolean,
        eventMessage: String? = null
    ): String = JSONObject().apply {
        put("type", TYPE_LOBBY_UPDATE)
        put("roomId", roomId)
        put("roomName", roomName)
        put("hostUserId", hostUserId)
        put("hostUsername", hostUsername)
        put("maxPlayers", maxPlayers)
        put("isMatchActive", isMatchActive)
        put("houseRules", houseRules.toJson())
        if (eventMessage != null) put("eventMessage", eventMessage)
        val arr = JSONArray()
        players.forEach { arr.put(it.toJson()) }
        put("players", arr)
    }.toString()

    fun encodeVoiceEvent(event: com.example.game.VoiceEvent): String = JSONObject().apply {
        put("type", TYPE_VOICE_EVENT)
        put("voiceEvent", event.toJson())
    }.toString()

    fun decodeLobbyPlayers(obj: JSONObject): List<LobbyPlayer> {
        val arr = obj.optJSONArray("players") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                add(LobbyPlayer.fromJson(arr.getJSONObject(i)))
            }
        }
    }
}
