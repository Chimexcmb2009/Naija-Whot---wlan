package com.example.online

import androidx.annotation.Keep
import com.example.game.RankTier
import com.example.game.RankingSystem
import com.example.game.WhotCard
import com.example.game.WhotShape
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@Keep
@IgnoreExtraProperties
data class OnlineProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nickname: String = "Naija Champ",
    val avatarIndex: Int = 0,
    val photoBase64: String? = null,
    val photoUrl: String? = null,
    val region: String = "NG",
    val eloRating: Int = 1000,
    val wins: Int = 0,
    val losses: Int = 0,
    val tournamentsWon: Int = 0,
    val level: Int = 1,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val totalGames: Int get() = wins + losses
    val winRatePercent: Int get() = if (totalGames == 0) 0 else ((wins * 100f) / totalGames).toInt()
    val rankTier: RankTier get() = RankingSystem.tierForElo(eloRating)

    companion object {
        fun fromMap(docId: String, data: Map<String, Any?>): OnlineProfile {
            return OnlineProfile(
                id = docId,
                userId = data["userId"] as? String ?: docId,
                nickname = data["nickname"] as? String ?: "Naija Champ",
                avatarIndex = (data["avatarIndex"] as? Number)?.toInt() ?: 0,
                photoBase64 = (data["photoBase64"] as? String)?.takeIf { it.isNotEmpty() },
                photoUrl = (data["photoUrl"] as? String)?.takeIf { it.isNotEmpty() },
                region = data["region"] as? String ?: "NG",
                eloRating = (data["eloRating"] as? Number)?.toInt() ?: 1000,
                wins = (data["wins"] as? Number)?.toInt() ?: 0,
                losses = (data["losses"] as? Number)?.toInt() ?: 0,
                tournamentsWon = (data["tournamentsWon"] as? Number)?.toInt() ?: 0,
                level = (data["level"] as? Number)?.toInt() ?: 1,
                createdAt = data["createdAt"] as? Timestamp,
                updatedAt = data["updatedAt"] as? Timestamp
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class OnlinePlayerSummary(
    val uid: String = "",
    val name: String = "Player",
    val avatarIndex: Int = 0,
    val photoBase64: String? = null,
    val photoUrl: String? = null,
    val eloRating: Int = 1000,
    val cardCount: Int = 0,
    val isHost: Boolean = false,
    val isAi: Boolean = false,
    val isConnected: Boolean = true,
    val announcedLastCard: Boolean = false
) {
    val rankTier: RankTier get() = RankingSystem.tierForElo(eloRating)

    fun toMap(): Map<String, Any?> = mapOf(
        "uid" to uid,
        "name" to name.take(24),
        "avatarIndex" to avatarIndex.coerceIn(0, 3),
        "photoBase64" to photoBase64?.take(42000),
        "photoUrl" to photoUrl?.take(512),
        "eloRating" to eloRating.coerceIn(100, 4000),
        "cardCount" to cardCount.coerceIn(0, 54),
        "isHost" to isHost,
        "isAi" to isAi,
        "isConnected" to isConnected,
        "announcedLastCard" to announcedLastCard
    ).filterValues { it != null }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromAny(raw: Any?): OnlinePlayerSummary? {
            val map = raw as? Map<String, Any?> ?: return null
            return OnlinePlayerSummary(
                uid = map["uid"] as? String ?: return null,
                name = map["name"] as? String ?: "Player",
                avatarIndex = (map["avatarIndex"] as? Number)?.toInt() ?: 0,
                photoBase64 = (map["photoBase64"] as? String)?.takeIf { it.isNotEmpty() },
                photoUrl = (map["photoUrl"] as? String)?.takeIf { it.isNotEmpty() },
                eloRating = (map["eloRating"] as? Number)?.toInt() ?: 1000,
                cardCount = (map["cardCount"] as? Number)?.toInt() ?: 0,
                isHost = map["isHost"] as? Boolean ?: false,
                isAi = map["isAi"] as? Boolean ?: false,
                isConnected = map["isConnected"] as? Boolean ?: true,
                announcedLastCard = map["announcedLastCard"] as? Boolean ?: false
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class OnlineRoom(
    @DocumentId val id: String = "",
    val roomName: String = "Online Whot Room",
    val roomCode: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val hostUserId: String = hostId,
    val hostUsername: String = hostName,
    val status: String = "WAITING", // WAITING, PLAYING, ROUND_OVER, CLOSED
    @get:PropertyName("isPublic") @PropertyName("isPublic") val isPublic: Boolean = true,
    @get:PropertyName("isRanked") @PropertyName("isRanked") val isRanked: Boolean = true,
    val passwordHash: String? = null,
    val maxPlayers: Int = 4,
    val memberUids: List<String> = emptyList(),
    val playersData: List<OnlinePlayerSummary> = emptyList(),
    val activeShape: String = WhotShape.CIRCLE.name,
    val topCardShape: String = WhotShape.CIRCLE.name,
    val topCardNumber: Int = 1,
    val currentPlayerIndex: Int = 0,
    val marketCount: Int = 54,
    val pendingPickCount: Int = 0,
    val pendingAttackType: String = "NONE",
    val penaltyRuleMode: String = "CANCEL_ON_DEFENSE",
    val winnerId: String? = null,
    val roundNumber: Int = 1,
    val eventSequence: Long = 0L,
    val bannerTitle: String = "",
    val bannerSubtitle: String = "",
    val bannerEffect: String = "NONE",
    val lastMoverId: String? = null,
    val lastMovedCardShape: String? = null,
    val lastMovedCardNumber: Int? = null,
    val lastMoveIsDraw: Boolean = false,
    val lastMoveDrawCount: Int = 1,
    val voiceEventId: String? = null,
    val voiceEventType: String? = null,
    val voiceEventPhrase: String? = null,
    val voiceEventActor: String? = null,
    val voiceEventDetail: String? = null,
    val voiceEventTimeMs: Long = 0L,
    val matchStartTimeMs: Long = 0L,
    val matchDurationMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val requiresPassword: Boolean get() = !passwordHash.isNullOrEmpty()
    val remainingSlots: Int get() = (maxPlayers - playersData.size).coerceAtLeast(0)
    val isFull: Boolean get() = playersData.size >= maxPlayers
    val resolvedHostUsername: String get() = hostUsername.ifBlank { hostName.ifBlank { "Host" } }
    val resolvedHostUserId: String get() = hostUserId.ifBlank { hostId }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(docId: String, data: Map<String, Any?>): OnlineRoom {
            val rawMembers = data["memberUids"] as? List<*> ?: emptyList<Any>()
            val members = rawMembers.mapNotNull { it as? String }
            val rawPlayers = data["playersData"] as? List<*> ?: emptyList<Any>()
            val players = rawPlayers.mapNotNull { OnlinePlayerSummary.fromAny(it) }
            val hostId = (data["hostUserId"] as? String)?.takeIf { it.isNotBlank() }
                ?: data["hostId"] as? String ?: ""
            val hostName = (data["hostUsername"] as? String)?.takeIf { it.isNotBlank() }
                ?: data["hostName"] as? String ?: "Host"
            return OnlineRoom(
                id = docId,
                roomName = (data["roomName"] as? String)?.takeIf { it.isNotBlank() } ?: "Online Whot Room",
                roomCode = data["roomCode"] as? String ?: "",
                hostId = hostId,
                hostName = hostName,
                hostUserId = hostId,
                hostUsername = hostName,
                status = data["status"] as? String ?: "WAITING",
                isPublic = data["isPublic"] as? Boolean ?: true,
                isRanked = data["isRanked"] as? Boolean ?: true,
                passwordHash = (data["passwordHash"] as? String)?.takeIf { it.isNotEmpty() },
                maxPlayers = (data["maxPlayers"] as? Number)?.toInt() ?: 4,
                memberUids = members,
                playersData = players,
                activeShape = data["activeShape"] as? String ?: WhotShape.CIRCLE.name,
                topCardShape = data["topCardShape"] as? String ?: WhotShape.CIRCLE.name,
                topCardNumber = (data["topCardNumber"] as? Number)?.toInt() ?: 1,
                currentPlayerIndex = (data["currentPlayerIndex"] as? Number)?.toInt() ?: 0,
                marketCount = (data["marketCount"] as? Number)?.toInt() ?: 0,
                pendingPickCount = (data["pendingPickCount"] as? Number)?.toInt() ?: 0,
                pendingAttackType = data["pendingAttackType"] as? String ?: "NONE",
                penaltyRuleMode = data["penaltyRuleMode"] as? String ?: "CANCEL_ON_DEFENSE",
                winnerId = (data["winnerId"] as? String)?.takeIf { it.isNotEmpty() },
                roundNumber = (data["roundNumber"] as? Number)?.toInt() ?: 1,
                eventSequence = (data["eventSequence"] as? Number)?.toLong() ?: 0L,
                bannerTitle = data["bannerTitle"] as? String ?: "",
                bannerSubtitle = data["bannerSubtitle"] as? String ?: "",
                bannerEffect = data["bannerEffect"] as? String ?: "NONE",
                lastMoverId = (data["lastMoverId"] as? String)?.takeIf { it.isNotEmpty() },
                lastMovedCardShape = (data["lastMovedCardShape"] as? String)?.takeIf { it.isNotEmpty() },
                lastMovedCardNumber = (data["lastMovedCardNumber"] as? Number)?.toInt(),
                lastMoveIsDraw = data["lastMoveIsDraw"] as? Boolean ?: false,
                lastMoveDrawCount = (data["lastMoveDrawCount"] as? Number)?.toInt() ?: 1,
                voiceEventId = (data["voiceEventId"] as? String)?.takeIf { it.isNotEmpty() },
                voiceEventType = (data["voiceEventType"] as? String)?.takeIf { it.isNotEmpty() },
                voiceEventPhrase = (data["voiceEventPhrase"] as? String)?.takeIf { it.isNotEmpty() },
                voiceEventActor = (data["voiceEventActor"] as? String)?.takeIf { it.isNotEmpty() },
                voiceEventDetail = (data["voiceEventDetail"] as? String)?.takeIf { it.isNotEmpty() },
                voiceEventTimeMs = (data["voiceEventTimeMs"] as? Number)?.toLong() ?: 0L,
                matchStartTimeMs = (data["matchStartTimeMs"] as? Number)?.toLong() ?: 0L,
                matchDurationMs = (data["matchDurationMs"] as? Number)?.toLong() ?: 0L,
                createdAt = data["createdAt"] as? Timestamp,
                updatedAt = data["updatedAt"] as? Timestamp
            )
        }
    }
}

fun cardToFirestoreMap(card: WhotCard): Map<String, Any> = mapOf(
    "id" to card.id,
    "shape" to card.shape.name,
    "number" to card.number
)

@Suppress("UNCHECKED_CAST")
fun cardFromFirestoreMap(raw: Any?): WhotCard? {
    val map = raw as? Map<String, Any?> ?: return null
    val id = map["id"] as? String ?: return null
    val shape = WhotShape.fromName(map["shape"] as? String ?: "CIRCLE")
    val num = (map["number"] as? Number)?.toInt() ?: return null
    return WhotCard(id = id, shape = shape, number = num)
}
