package com.example.game

import org.json.JSONArray
import org.json.JSONObject

enum class WhotShape(val displayName: String) {
    CIRCLE("Circle"),
    TRIANGLE("Triangle"),
    CROSS("Cross"),
    SQUARE("Square"),
    STAR("Star"),
    WHOT("Whot");

    companion object {
        val selectableShapes = listOf(CIRCLE, TRIANGLE, CROSS, SQUARE, STAR)

        fun fromName(name: String): WhotShape =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CIRCLE
    }
}

enum class SpecialEffect {
    NONE,
    HOLD_ON,        // 1
    PICK_TWO,       // 2
    PICK_THREE,     // 5
    SUSPENSION,     // 8
    GENERAL_MARKET, // 14
    WHOT_WILD       // 20
}

data class WhotCard(
    val id: String,
    val shape: WhotShape,
    val number: Int
) {
    val effect: SpecialEffect
        get() = when {
            shape == WhotShape.WHOT || number == 20 -> SpecialEffect.WHOT_WILD
            number == 1 -> SpecialEffect.HOLD_ON
            number == 2 -> SpecialEffect.PICK_TWO
            number == 5 -> SpecialEffect.PICK_THREE
            number == 8 -> SpecialEffect.SUSPENSION
            number == 14 -> SpecialEffect.GENERAL_MARKET
            else -> SpecialEffect.NONE
        }

    val isSpecial: Boolean get() = effect != SpecialEffect.NONE

    val pointValue: Int
        get() = if (shape == WhotShape.STAR) number * 2 else number

    val effectLabel: String
        get() = when (effect) {
            SpecialEffect.HOLD_ON -> "HOLD ON"
            SpecialEffect.PICK_TWO -> "PICK 2"
            SpecialEffect.PICK_THREE -> "PICK 3"
            SpecialEffect.SUSPENSION -> "SUSPENSION"
            SpecialEffect.GENERAL_MARKET -> "GEN. MARKET"
            SpecialEffect.WHOT_WILD -> "WHOT!"
            SpecialEffect.NONE -> ""
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("shape", shape.name)
        put("number", number)
    }

    companion object {
        fun fromJson(obj: JSONObject): WhotCard = WhotCard(
            id = obj.getString("id"),
            shape = WhotShape.fromName(obj.getString("shape")),
            number = obj.getInt("number")
        )
    }
}

enum class AiDifficulty(val label: String, val subtitle: String) {
    EASY("Easy", "Casual & friendly"),
    NORMAL("Normal", "Smart Nigerian classic"),
    HARD("Hard", "Championship tactician")
}

enum class GameMode(val label: String) {
    QUICK_PLAY("Quick Play"),
    LOCAL_MULTIPLAYER("Local Wi-Fi"),
    TOURNAMENT("Tournament"),
    PRACTICE("Practice"),
    CUSTOM("Custom Game")
}

enum class AnnouncementType(val label: String) {
    SEMI_LAST("Semi-Last Card!"),
    LAST_CARD("Last Card!"),
    CHECK_UP("Check Up!")
}

data class HouseRules(
    val pickTwoDefendPickTwo: Boolean = true,
    val pickThreeDefendPickThree: Boolean = true,
    val allowStackingAcrossAttacks: Boolean = false,
    val specialCardsCanFinish: Boolean = true,
    val starEightSuspendsTwo: Boolean = false,
    val holdOnPlaysAgain: Boolean = true,
    val autoAnnouncements: Boolean = true,
    val initialHandSize: Int = 5,
    val penaltyForMissedAnnouncement: Int = 2
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("pickTwoDefendPickTwo", pickTwoDefendPickTwo)
        put("pickThreeDefendPickThree", pickThreeDefendPickThree)
        put("allowStackingAcrossAttacks", allowStackingAcrossAttacks)
        put("specialCardsCanFinish", specialCardsCanFinish)
        put("starEightSuspendsTwo", starEightSuspendsTwo)
        put("holdOnPlaysAgain", holdOnPlaysAgain)
        put("autoAnnouncements", autoAnnouncements)
        put("initialHandSize", initialHandSize)
        put("penaltyForMissedAnnouncement", penaltyForMissedAnnouncement)
    }

    companion object {
        fun fromJson(obj: JSONObject): HouseRules = HouseRules(
            pickTwoDefendPickTwo = obj.optBoolean("pickTwoDefendPickTwo", true),
            pickThreeDefendPickThree = obj.optBoolean("pickThreeDefendPickThree", true),
            allowStackingAcrossAttacks = obj.optBoolean("allowStackingAcrossAttacks", false),
            specialCardsCanFinish = obj.optBoolean("specialCardsCanFinish", true),
            starEightSuspendsTwo = obj.optBoolean("starEightSuspendsTwo", false),
            holdOnPlaysAgain = obj.optBoolean("holdOnPlaysAgain", true),
            autoAnnouncements = obj.optBoolean("autoAnnouncements", true),
            initialHandSize = obj.optInt("initialHandSize", 5).coerceIn(4, 7),
            penaltyForMissedAnnouncement = obj.optInt("penaltyForMissedAnnouncement", 2).coerceIn(1, 3)
        )
    }
}

data class PlayerState(
    val id: String,
    val name: String,
    val avatarIndex: Int = 0,
    val isAi: Boolean = false,
    val difficulty: AiDifficulty = AiDifficulty.NORMAL,
    val hand: List<WhotCard> = emptyList(),
    val isConnected: Boolean = true,
    val isEliminated: Boolean = false,
    val cumulativeScore: Int = 0,
    val announcedSemiLast: Boolean = false,
    val announcedLastCard: Boolean = false,
    val announcedCheckUp: Boolean = false,
    val isHost: Boolean = false
) {
    val cardCount: Int get() = hand.size
    val handPoints: Int get() = hand.sumOf { it.pointValue }

    fun toJson(includeHand: Boolean): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("avatarIndex", avatarIndex)
        put("isAi", isAi)
        put("difficulty", difficulty.name)
        put("isConnected", isConnected)
        put("isEliminated", isEliminated)
        put("cumulativeScore", cumulativeScore)
        put("announcedSemiLast", announcedSemiLast)
        put("announcedLastCard", announcedLastCard)
        put("announcedCheckUp", announcedCheckUp)
        put("isHost", isHost)
        put("cardCount", hand.size)
        val handArray = JSONArray()
        if (includeHand) {
            hand.forEach { handArray.put(it.toJson()) }
        }
        put("hand", handArray)
    }

    companion object {
        fun fromJson(obj: JSONObject): PlayerState {
            val handArr = obj.optJSONArray("hand") ?: JSONArray()
            val hand = buildList {
                for (i in 0 until handArr.length()) {
                    add(WhotCard.fromJson(handArr.getJSONObject(i)))
                }
            }
            return PlayerState(
                id = obj.getString("id"),
                name = obj.getString("name"),
                avatarIndex = obj.optInt("avatarIndex", 0),
                isAi = obj.optBoolean("isAi", false),
                difficulty = AiDifficulty.entries.firstOrNull {
                    it.name == obj.optString("difficulty")
                } ?: AiDifficulty.NORMAL,
                hand = hand,
                isConnected = obj.optBoolean("isConnected", true),
                isEliminated = obj.optBoolean("isEliminated", false),
                cumulativeScore = obj.optInt("cumulativeScore", 0),
                announcedSemiLast = obj.optBoolean("announcedSemiLast", false),
                announcedLastCard = obj.optBoolean("announcedLastCard", false),
                announcedCheckUp = obj.optBoolean("announcedCheckUp", false),
                isHost = obj.optBoolean("isHost", false)
            )
        }
    }
}

enum class GamePhase {
    WAITING,
    PLAYING,
    AWAITING_WHOT_SHAPE,
    ROUND_OVER
}

data class GameEventBanner(
    val id: Long,
    val title: String,
    val subtitle: String = "",
    val effect: SpecialEffect = SpecialEffect.NONE,
    val isAlert: Boolean = false
)

data class GameState(
    val gameId: String,
    val mode: GameMode = GameMode.QUICK_PLAY,
    val phase: GamePhase = GamePhase.PLAYING,
    val players: List<PlayerState>,
    val currentPlayerIndex: Int = 0,
    val direction: Int = 1,
    val market: List<WhotCard> = emptyList(),
    val discardPile: List<WhotCard> = emptyList(),
    val activeShape: WhotShape,
    val pendingPickCount: Int = 0,
    val pendingAttackType: SpecialEffect = SpecialEffect.NONE,
    val pendingWhotPlayerId: String? = null,
    val houseRules: HouseRules = HouseRules(),
    val winnerId: String? = null,
    val roundNumber: Int = 1,
    val turnNumber: Int = 1,
    val lastActionBanner: GameEventBanner? = null,
    val recentMoveLog: List<String> = emptyList(),
    val practiceHint: String? = null,
    val isTournamentElimination: Boolean = false,
    val eliminatedPlayerName: String? = null,
    val tournamentChampionId: String? = null,
    val eventSequence: Long = 0L
) {
    val currentPlayer: PlayerState get() = players[currentPlayerIndex.coerceIn(0, players.lastIndex)]
    val topCard: WhotCard? get() = discardPile.lastOrNull()
    val marketCount: Int get() = market.size
    val winner: PlayerState? get() = players.firstOrNull { it.id == winnerId }

    fun toRedactedJsonForPlayer(targetPlayerId: String?): JSONObject = JSONObject().apply {
        put("gameId", gameId)
        put("mode", mode.name)
        put("phase", phase.name)
        put("currentPlayerIndex", currentPlayerIndex)
        put("direction", direction)
        put("marketCount", market.size)
        val topArr = JSONArray()
        discardPile.takeLast(6).forEach { topArr.put(it.toJson()) }
        put("discardPile", topArr)
        put("activeShape", activeShape.name)
        put("pendingPickCount", pendingPickCount)
        put("pendingAttackType", pendingAttackType.name)
        put("pendingWhotPlayerId", pendingWhotPlayerId ?: JSONObject.NULL)
        put("houseRules", houseRules.toJson())
        put("winnerId", winnerId ?: JSONObject.NULL)
        put("roundNumber", roundNumber)
        put("turnNumber", turnNumber)
        put("eventSequence", eventSequence)
        val banner = lastActionBanner
        if (banner != null) {
            put("banner", JSONObject().apply {
                put("id", banner.id)
                put("title", banner.title)
                put("subtitle", banner.subtitle)
                put("effect", banner.effect.name)
                put("isAlert", banner.isAlert)
            })
        }
        val playersArr = JSONArray()
        players.forEach { p ->
            // Anti-cheat: only send hand cards to their owning player (or all at ROUND_OVER).
            val reveal = phase == GamePhase.ROUND_OVER || targetPlayerId == null || p.id == targetPlayerId
            playersArr.put(p.toJson(includeHand = reveal))
        }
        put("players", playersArr)
        val logArr = JSONArray()
        recentMoveLog.takeLast(8).forEach { logArr.put(it) }
        put("recentMoveLog", logArr)
    }

    companion object {
        fun fromJson(obj: JSONObject): GameState {
            val playersArr = obj.getJSONArray("players")
            val players = buildList {
                for (i in 0 until playersArr.length()) {
                    add(PlayerState.fromJson(playersArr.getJSONObject(i)))
                }
            }
            val discardArr = obj.optJSONArray("discardPile") ?: JSONArray()
            val discard = buildList {
                for (i in 0 until discardArr.length()) {
                    add(WhotCard.fromJson(discardArr.getJSONObject(i)))
                }
            }
            val marketCount = obj.optInt("marketCount", 0)
            // Placeholder cards represent exact market stack depth for client UI.
            val marketPlaceholders = List(marketCount) { idx ->
                WhotCard("m_$idx", WhotShape.CIRCLE, 0)
            }
            val bannerObj = obj.optJSONObject("banner")
            val banner = bannerObj?.let {
                GameEventBanner(
                    id = it.getLong("id"),
                    title = it.getString("title"),
                    subtitle = it.optString("subtitle", ""),
                    effect = SpecialEffect.entries.firstOrNull { e ->
                        e.name == it.optString("effect")
                    } ?: SpecialEffect.NONE,
                    isAlert = it.optBoolean("isAlert", false)
                )
            }
            val logArr = obj.optJSONArray("recentMoveLog") ?: JSONArray()
            val logs = buildList {
                for (i in 0 until logArr.length()) add(logArr.getString(i))
            }
            return GameState(
                gameId = obj.getString("gameId"),
                mode = GameMode.entries.firstOrNull { it.name == obj.optString("mode") } ?: GameMode.LOCAL_MULTIPLAYER,
                phase = GamePhase.entries.firstOrNull { it.name == obj.optString("phase") } ?: GamePhase.PLAYING,
                players = players,
                currentPlayerIndex = obj.getInt("currentPlayerIndex"),
                direction = obj.optInt("direction", 1),
                market = marketPlaceholders,
                discardPile = discard,
                activeShape = WhotShape.fromName(obj.getString("activeShape")),
                pendingPickCount = obj.optInt("pendingPickCount", 0),
                pendingAttackType = SpecialEffect.entries.firstOrNull {
                    it.name == obj.optString("pendingAttackType")
                } ?: SpecialEffect.NONE,
                pendingWhotPlayerId = obj.optString("pendingWhotPlayerId").takeIf { it.isNotEmpty() && it != "null" },
                houseRules = obj.optJSONObject("houseRules")?.let { HouseRules.fromJson(it) } ?: HouseRules(),
                winnerId = obj.optString("winnerId").takeIf { it.isNotEmpty() && it != "null" },
                roundNumber = obj.optInt("roundNumber", 1),
                turnNumber = obj.optInt("turnNumber", 1),
                lastActionBanner = banner,
                recentMoveLog = logs,
                eventSequence = obj.optLong("eventSequence", 0L)
            )
        }
    }
}

sealed interface MoveResult {
    data class Success(
        val state: GameState,
        val effectTriggered: SpecialEffect = SpecialEffect.NONE,
        val cardsDrawnCount: Int = 0,
        val soundHint: SoundHint = SoundHint.CARD_PLAY
    ) : MoveResult

    data class Invalid(val reason: String) : MoveResult
}

enum class SoundHint {
    CARD_DEAL,
    CARD_PLAY,
    CARD_DRAW,
    HOLD_ON,
    ATTACK,
    SUSPENSION,
    GENERAL_MARKET,
    WHOT_CALL,
    ANNOUNCEMENT,
    PENALTY,
    VICTORY,
    DEFEAT
}
