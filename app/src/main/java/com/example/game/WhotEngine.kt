package com.example.game

import java.util.UUID
import kotlin.random.Random

/**
 * Pure, UI-independent Nigerian Whot rule engine.
 * Implements the authentic 54-card deck, configurable house rules,
 * defensive stacking, market recycling, and announcement penalties.
 */
object WhotEngine {

    private val circleNumbers = listOf(1, 2, 3, 4, 5, 7, 8, 10, 11, 12, 13, 14)
    private val triangleNumbers = listOf(1, 2, 3, 4, 5, 7, 8, 10, 11, 12, 13, 14)
    private val crossNumbers = listOf(1, 2, 3, 5, 7, 10, 11, 13, 14)
    private val squareNumbers = listOf(1, 2, 3, 5, 7, 10, 11, 13, 14)
    private val starNumbers = listOf(1, 2, 3, 4, 5, 7, 8)
    private const val WHOT_COUNT = 5

    fun createStandardDeck(): List<WhotCard> = buildList {
        circleNumbers.forEach { n -> add(WhotCard("circle_$n", WhotShape.CIRCLE, n)) }
        triangleNumbers.forEach { n -> add(WhotCard("triangle_$n", WhotShape.TRIANGLE, n)) }
        crossNumbers.forEach { n -> add(WhotCard("cross_$n", WhotShape.CROSS, n)) }
        squareNumbers.forEach { n -> add(WhotCard("square_$n", WhotShape.SQUARE, n)) }
        starNumbers.forEach { n -> add(WhotCard("star_$n", WhotShape.STAR, n)) }
        repeat(WHOT_COUNT) { idx ->
            add(WhotCard("whot_20_${idx + 1}", WhotShape.WHOT, 20))
        }
    }

    fun startNewGame(
        players: List<PlayerState>,
        mode: GameMode,
        houseRules: HouseRules,
        roundNumber: Int = 1,
        random: Random = Random.Default
    ): GameState {
        require(players.count { !it.isEliminated } >= 2) { "At least 2 active players required" }
        val activeIndices = players.indices.filter { !players[it].isEliminated }
        val deck = createStandardDeck().shuffled(random).toMutableList()
        val handSize = houseRules.initialHandSize.coerceIn(4, 7)

        val dealtPlayers = players.map { p ->
            if (p.isEliminated) {
                p.copy(hand = emptyList())
            } else {
                val hand = MutableList(handSize) { deck.removeAt(0) }
                p.copy(
                    hand = hand,
                    announcedSemiLast = false,
                    announcedLastCard = false,
                    announcedCheckUp = false
                )
            }
        }

        // Starter card should ideally be a non-special card for a clean opening.
        val starterIndex = deck.indexOfFirst { !it.isSpecial }.takeIf { it >= 0 } ?: 0
        val starterCard = deck.removeAt(starterIndex)
        val firstPlayerIdx = activeIndices.first()

        val gameId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()
        val initialState = GameState(
            gameId = gameId,
            mode = mode,
            phase = GamePhase.PLAYING,
            players = dealtPlayers,
            currentPlayerIndex = firstPlayerIdx,
            market = deck,
            discardPile = listOf(starterCard),
            activeShape = starterCard.shape.takeIf { it != WhotShape.WHOT } ?: WhotShape.CIRCLE,
            houseRules = houseRules,
            roundNumber = roundNumber,
            turnNumber = 1,
            lastActionBanner = GameEventBanner(
                id = 1L,
                title = "Round $roundNumber Begins",
                subtitle = "${dealtPlayers[firstPlayerIdx].name} leads on ${starterCard.shape.displayName} ${starterCard.number}",
                effect = SpecialEffect.NONE
            ),
            recentMoveLog = listOf("Started Round $roundNumber with ${starterCard.shape.displayName} ${starterCard.number}"),
            eventSequence = 1L,
            lastVoiceEvent = VoiceEvent(
                eventId = "${gameId}_1_GAME_STARTING",
                type = VoiceEventType.GAME_STARTING,
                phrase = "Game starting! Shuffle up!",
                actorName = dealtPlayers[firstPlayerIdx].name,
                timestampMs = nowMs
            ),
            matchStartTimeMs = nowMs,
            matchDurationMs = 0L,
            isDrawResult = false
        )
        return if (mode == GameMode.PRACTICE) {
            initialState.copy(practiceHint = WhotAi.computePracticeHint(initialState, firstPlayerIdx))
        } else {
            initialState
        }
    }

    fun isCardPlayable(card: WhotCard, state: GameState): Boolean {
        if (state.phase != GamePhase.PLAYING) return false
        val topCard = state.topCard ?: return true
        val rules = state.houseRules

        // Handle active Pick 2 / Pick 3 attack defense!
        if (state.pendingPickCount > 0) {
            return when (state.pendingAttackType) {
                SpecialEffect.PICK_TWO -> {
                    (rules.pickTwoDefendPickTwo && card.effect == SpecialEffect.PICK_TWO) ||
                        (rules.allowStackingAcrossAttacks && card.effect == SpecialEffect.PICK_THREE)
                }
                SpecialEffect.PICK_THREE -> {
                    (rules.pickThreeDefendPickThree && card.effect == SpecialEffect.PICK_THREE) ||
                        (rules.allowStackingAcrossAttacks && card.effect == SpecialEffect.PICK_TWO)
                }
                else -> false
            }
        }

        if (card.shape == WhotShape.WHOT) return true
        return card.shape == state.activeShape || card.number == topCard.number
    }

    fun playableCardsFor(player: PlayerState, state: GameState): List<WhotCard> =
        player.hand.filter { isCardPlayable(it, state) }

    fun playCard(
        state: GameState,
        playerId: String,
        cardId: String,
        chosenShape: WhotShape? = null,
        random: Random = Random.Default
    ): MoveResult {
        if (state.phase == GamePhase.ROUND_OVER) {
            return MoveResult.Invalid("This round has already ended.")
        }
        val playerIndex = state.players.indexOfFirst { it.id == playerId }
        if (playerIndex == -1) return MoveResult.Invalid("Player not found in match.")
        if (playerIndex != state.currentPlayerIndex) {
            return MoveResult.Invalid("Wait for your turn to play.")
        }
        if (state.phase == GamePhase.AWAITING_WHOT_SHAPE) {
            return MoveResult.Invalid("Choose the next active shape first.")
        }

        val player = state.players[playerIndex]
        val card = player.hand.firstOrNull { it.id == cardId }
            ?: return MoveResult.Invalid("Card is not in your hand.")

        if (!isCardPlayable(card, state)) {
            return if (state.pendingPickCount > 0) {
                val expected = if (state.pendingAttackType == SpecialEffect.PICK_TWO) "Pick Two (2)" else "Pick Three (5)"
                MoveResult.Invalid("Defend with $expected or draw ${state.pendingPickCount} from Market.")
            } else {
                MoveResult.Invalid("Match ${state.activeShape.displayName} or ${state.topCard?.number ?: ""}.")
            }
        }

        // Prevent finishing with a special card if house rule forbids it.
        if (player.hand.size == 1 && card.isSpecial && !state.houseRules.specialCardsCanFinish) {
            return MoveResult.Invalid("House rule: You cannot finish on a special card!")
        }

        val rules = state.houseRules
        val updatedPlayers = state.players.toMutableList()
        val updatedMarket = state.market.toMutableList()
        val updatedDiscard = state.discardPile.toMutableList()
        val logs = state.recentMoveLog.toMutableList()
        var seq = state.eventSequence + 1L

        val newHand = player.hand.toMutableList().apply { removeAll { it.id == card.id } }

        // Check manual announcement penalty if player forgot Semi-Last / Last Card / Check Up.
        var penaltyApplied = 0
        var penaltyNote = ""
        if (!rules.autoAnnouncements && newHand.isNotEmpty()) {
            when {
                newHand.size == 2 && !player.announcedSemiLast -> {
                    val drawn = drawFromMarketInternal(updatedMarket, updatedDiscard, rules.penaltyForMissedAnnouncement, random)
                    newHand.addAll(drawn)
                    penaltyApplied = drawn.size
                    penaltyNote = " (${player.name} forgot Semi-Last: +${drawn.size}!)"
                }
                newHand.size == 1 && !player.announcedLastCard -> {
                    val drawn = drawFromMarketInternal(updatedMarket, updatedDiscard, rules.penaltyForMissedAnnouncement, random)
                    newHand.addAll(drawn)
                    penaltyApplied = drawn.size
                    penaltyNote = " (${player.name} forgot Last Card: +${drawn.size}!)"
                }
            }
        }

        // Reset announcement flags appropriately.
        val updatedPlayer = player.copy(
            hand = newHand,
            announcedSemiLast = if (newHand.size > 2) false else player.announcedSemiLast,
            announcedLastCard = if (newHand.size > 1) false else player.announcedLastCard,
            announcedCheckUp = if (newHand.isNotEmpty()) false else player.announcedCheckUp
        )
        updatedPlayers[playerIndex] = updatedPlayer
        updatedDiscard.add(card)

        // Check Check Up / winning condition!
        if (newHand.isEmpty()) {
            if (!rules.autoAnnouncements && !player.announcedCheckUp) {
                val drawn = drawFromMarketInternal(updatedMarket, updatedDiscard, rules.penaltyForMissedAnnouncement, random)
                updatedPlayers[playerIndex] = updatedPlayer.copy(hand = drawn, announcedCheckUp = false)
                logs.add("${player.name} played ${cardLabel(card)} but forgot Check Up (+${drawn.size})")
                val nextIdx = nextActiveIndex(updatedPlayers, playerIndex, state.direction, steps = 1)
                val nextState = state.copy(
                    players = updatedPlayers,
                    market = updatedMarket,
                    discardPile = updatedDiscard,
                    activeShape = card.shape.takeIf { it != WhotShape.WHOT } ?: (chosenShape ?: state.activeShape),
                    currentPlayerIndex = nextIdx,
                    pendingPickCount = 0,
                    pendingAttackType = SpecialEffect.NONE,
                    turnNumber = state.turnNumber + 1,
                    eventSequence = seq,
                    lastActionBanner = GameEventBanner(
                        id = seq,
                        title = "Penalty! Forgot Check Up",
                        subtitle = "${player.name} picks ${drawn.size} cards",
                        effect = SpecialEffect.NONE,
                        isAlert = true
                    ),
                    recentMoveLog = logs.takeLast(10),
                    lastMoveEvent = CardPlayEvent(seq, player.id, card)
                )
                return MoveResult.Success(nextState, SpecialEffect.NONE, drawn.size, SoundHint.PENALTY)
            }

            // Round won! Add hand points as cumulative score (lower is better in Whot).
            val scoredPlayers = updatedPlayers.map { p ->
                p.copy(cumulativeScore = p.cumulativeScore + p.handPoints)
            }
            val nowMs = System.currentTimeMillis()
            val durationMs = (nowMs - state.matchStartTimeMs).coerceAtLeast(1000L)
            logs.add("${player.name} played ${cardLabel(card)} — CHECK UP! WINNER!")
            val wonState = state.copy(
                phase = GamePhase.ROUND_OVER,
                players = scoredPlayers,
                market = updatedMarket,
                discardPile = updatedDiscard,
                activeShape = card.shape.takeIf { it != WhotShape.WHOT } ?: (chosenShape ?: state.activeShape),
                pendingPickCount = 0,
                pendingAttackType = SpecialEffect.NONE,
                pendingWhotPlayerId = null,
                winnerId = player.id,
                turnNumber = state.turnNumber + 1,
                eventSequence = seq,
                lastActionBanner = GameEventBanner(
                    id = seq,
                    title = "CHECK UP!",
                    subtitle = "${player.name} wins Round ${state.roundNumber}!",
                    effect = card.effect
                ),
                lastMoveEvent = CardPlayEvent(seq, player.id, card, isDraw = false, drawCount = 1, effect = card.effect),
                lastVoiceEvent = VoiceEvent(
                    eventId = "${state.gameId}_${seq}_GAME_OVER",
                    type = VoiceEventType.GAME_OVER,
                    phrase = "Game over! ${player.name} wins!",
                    actorName = player.name,
                    detail = cardLabel(card),
                    timestampMs = nowMs
                ),
                recentMoveLog = logs.takeLast(10),
                practiceHint = null,
                matchDurationMs = durationMs,
                isDrawResult = false
            )
            return MoveResult.Success(wonState, card.effect, 0, SoundHint.VICTORY)
        }

        // If Whot 20 was played without a chosenShape, pause and ask the player to pick a shape.
        if (card.effect == SpecialEffect.WHOT_WILD && chosenShape == null) {
            val nowMs = System.currentTimeMillis()
            logs.add("${player.name} played WHOT 20$penaltyNote — choosing shape...")
            val waitingState = state.copy(
                phase = GamePhase.AWAITING_WHOT_SHAPE,
                players = updatedPlayers,
                market = updatedMarket,
                discardPile = updatedDiscard,
                pendingPickCount = 0,
                pendingAttackType = SpecialEffect.NONE,
                pendingWhotPlayerId = player.id,
                eventSequence = seq,
                lastActionBanner = GameEventBanner(
                    id = seq,
                    title = "WHOT 20!",
                    subtitle = "${player.name} is calling a shape",
                    effect = SpecialEffect.WHOT_WILD
                ),
                lastMoveEvent = CardPlayEvent(seq, player.id, card, isDraw = false, drawCount = 1, effect = SpecialEffect.WHOT_WILD),
                lastVoiceEvent = VoiceEvent(
                    eventId = "${state.gameId}_${seq}_WHOT_WILD",
                    type = VoiceEventType.SPECIAL_CARD,
                    phrase = "Whot! Choose your shape!",
                    actorName = player.name,
                    timestampMs = nowMs
                ),
                recentMoveLog = logs.takeLast(10)
            )
            return MoveResult.Success(waitingState, SpecialEffect.WHOT_WILD, penaltyApplied, SoundHint.WHOT_CALL)
        }

        // Apply card special effect.
        val newActiveShape = if (card.effect == SpecialEffect.WHOT_WILD) {
            chosenShape?.takeIf { it != WhotShape.WHOT } ?: WhotShape.CIRCLE
        } else {
            card.shape
        }

        var nextPendingCount = state.pendingPickCount
        var nextAttackType = state.pendingAttackType
        var stepsToAdvance = 1
        var bannerTitle = cardLabel(card)
        var bannerSubtitle = "${player.name} played ${cardLabel(card)}$penaltyNote"
        var soundHint = SoundHint.CARD_PLAY
        var wasPenaltyCancelled = false
        var voiceEvent: VoiceEvent? = null
        val nowMs = System.currentTimeMillis()
        val isDefendingPenalty = state.pendingPickCount > 0 &&
            (card.effect == SpecialEffect.PICK_TWO || card.effect == SpecialEffect.PICK_THREE)
        val cancelOnDefense = rules.penaltyRuleMode == PenaltyRuleMode.CANCEL_ON_DEFENSE

        when (card.effect) {
            SpecialEffect.HOLD_ON -> {
                if (rules.holdOnPlaysAgain) {
                    stepsToAdvance = 0
                    bannerTitle = "HOLD ON!"
                    bannerSubtitle = "${player.name} plays again!$penaltyNote"
                } else {
                    stepsToAdvance = 2
                    bannerTitle = "HOLD ON!"
                    bannerSubtitle = "Next player skipped!$penaltyNote"
                }
                soundHint = SoundHint.HOLD_ON
                voiceEvent = VoiceEvent(
                    eventId = "${state.gameId}_${seq}_HOLD_ON",
                    type = VoiceEventType.SPECIAL_CARD,
                    phrase = "Hold on!",
                    actorName = player.name,
                    timestampMs = nowMs
                )
            }
            SpecialEffect.PICK_TWO -> {
                if (isDefendingPenalty && cancelOnDefense) {
                    nextPendingCount = 0
                    nextAttackType = SpecialEffect.NONE
                    wasPenaltyCancelled = true
                    bannerTitle = "DEFENDED! CANCELLED!"
                    bannerSubtitle = "${player.name} cancelled the penalty! Play continues normally.$penaltyNote"
                    soundHint = SoundHint.DEFENSE_CANCEL
                    voiceEvent = VoiceEvent(
                        eventId = "${state.gameId}_${seq}_PENALTY_CANCELLED",
                        type = VoiceEventType.PENALTY_CANCELLED,
                        phrase = "Penalty cancelled!",
                        actorName = player.name,
                        detail = "Pick Two defended",
                        timestampMs = nowMs
                    )
                } else if (isDefendingPenalty) {
                    nextPendingCount += 2
                    nextAttackType = SpecialEffect.PICK_TWO
                    bannerTitle = "DEFENDED! PICK $nextPendingCount!"
                    bannerSubtitle = "${player.name} stacked +2 (Total: $nextPendingCount)$penaltyNote"
                    soundHint = SoundHint.ATTACK
                    voiceEvent = VoiceEvent(
                        eventId = "${state.gameId}_${seq}_PICK_TWO_STACK",
                        type = VoiceEventType.SPECIAL_CARD,
                        phrase = "Pick $nextPendingCount!",
                        actorName = player.name,
                        timestampMs = nowMs
                    )
                } else {
                    nextPendingCount = 2
                    nextAttackType = SpecialEffect.PICK_TWO
                    bannerTitle = "PICK TWO!"
                    bannerSubtitle = "${player.name} attacks with Pick Two!$penaltyNote"
                    soundHint = SoundHint.ATTACK
                    voiceEvent = VoiceEvent(
                        eventId = "${state.gameId}_${seq}_PICK_TWO",
                        type = VoiceEventType.SPECIAL_CARD,
                        phrase = "Pick two!",
                        actorName = player.name,
                        timestampMs = nowMs
                    )
                }
            }
            SpecialEffect.PICK_THREE -> {
                if (isDefendingPenalty && cancelOnDefense) {
                    nextPendingCount = 0
                    nextAttackType = SpecialEffect.NONE
                    wasPenaltyCancelled = true
                    bannerTitle = "DEFENDED! CANCELLED!"
                    bannerSubtitle = "${player.name} cancelled the penalty! Play continues normally.$penaltyNote"
                    soundHint = SoundHint.DEFENSE_CANCEL
                    voiceEvent = VoiceEvent(
                        eventId = "${state.gameId}_${seq}_PENALTY_CANCELLED",
                        type = VoiceEventType.PENALTY_CANCELLED,
                        phrase = "Penalty cancelled!",
                        actorName = player.name,
                        detail = "Pick Three defended",
                        timestampMs = nowMs
                    )
                } else if (isDefendingPenalty) {
                    nextPendingCount += 3
                    nextAttackType = SpecialEffect.PICK_THREE
                    bannerTitle = "DEFENDED! PICK $nextPendingCount!"
                    bannerSubtitle = "${player.name} stacked +3 (Total: $nextPendingCount)$penaltyNote"
                    soundHint = SoundHint.ATTACK
                    voiceEvent = VoiceEvent(
                        eventId = "${state.gameId}_${seq}_PICK_THREE_STACK",
                        type = VoiceEventType.SPECIAL_CARD,
                        phrase = "Pick $nextPendingCount!",
                        actorName = player.name,
                        timestampMs = nowMs
                    )
                } else {
                    nextPendingCount = 3
                    nextAttackType = SpecialEffect.PICK_THREE
                    bannerTitle = "PICK THREE!"
                    bannerSubtitle = "${player.name} attacks with Pick Three!$penaltyNote"
                    soundHint = SoundHint.ATTACK
                    voiceEvent = VoiceEvent(
                        eventId = "${state.gameId}_${seq}_PICK_THREE",
                        type = VoiceEventType.SPECIAL_CARD,
                        phrase = "Pick three!",
                        actorName = player.name,
                        timestampMs = nowMs
                    )
                }
            }
            SpecialEffect.SUSPENSION -> {
                val activeCount = updatedPlayers.count { !it.isEliminated }
                val skipCount = if (card.shape == WhotShape.STAR && rules.starEightSuspendsTwo && activeCount >= 4) 2 else 1
                stepsToAdvance = 1 + skipCount
                bannerTitle = "SUSPENSION!"
                bannerSubtitle = if (skipCount == 2) "Two players suspended!$penaltyNote" else "Next player suspended!$penaltyNote"
                soundHint = SoundHint.SUSPENSION
                voiceEvent = VoiceEvent(
                    eventId = "${state.gameId}_${seq}_SUSPENSION",
                    type = VoiceEventType.SPECIAL_CARD,
                    phrase = "Suspension!",
                    actorName = player.name,
                    timestampMs = nowMs
                )
            }
            SpecialEffect.GENERAL_MARKET -> {
                for (i in updatedPlayers.indices) {
                    if (i != playerIndex && !updatedPlayers[i].isEliminated) {
                        val drawn = drawFromMarketInternal(updatedMarket, updatedDiscard, 1, random)
                        updatedPlayers[i] = updatedPlayers[i].copy(
                            hand = updatedPlayers[i].hand + drawn,
                            announcedLastCard = false,
                            announcedSemiLast = false
                        )
                    }
                }
                // In classic Nigerian Whot, player who played General Market plays again!
                stepsToAdvance = 0
                bannerTitle = "GENERAL MARKET!"
                bannerSubtitle = "Everyone picks 1 • ${player.name} plays again!$penaltyNote"
                soundHint = SoundHint.GENERAL_MARKET
                voiceEvent = VoiceEvent(
                    eventId = "${state.gameId}_${seq}_GENERAL_MARKET",
                    type = VoiceEventType.SPECIAL_CARD,
                    phrase = "General market!",
                    actorName = player.name,
                    timestampMs = nowMs
                )
            }
            SpecialEffect.WHOT_WILD -> {
                nextPendingCount = 0
                nextAttackType = SpecialEffect.NONE
                bannerTitle = "WHOT! ${newActiveShape.displayName.uppercase()}"
                bannerSubtitle = "${player.name} demands ${newActiveShape.displayName}$penaltyNote"
                soundHint = SoundHint.WHOT_CALL
                voiceEvent = VoiceEvent(
                    eventId = "${state.gameId}_${seq}_WHOT_SHAPE",
                    type = VoiceEventType.WHOT_SHAPE_CHOSEN,
                    phrase = "Whot! I need ${newActiveShape.displayName}!",
                    actorName = player.name,
                    detail = newActiveShape.displayName,
                    timestampMs = nowMs
                )
            }
            SpecialEffect.NONE -> {
                nextPendingCount = 0
                nextAttackType = SpecialEffect.NONE
            }
        }

        val nextIdx = nextActiveIndex(updatedPlayers, playerIndex, state.direction, stepsToAdvance)
        val suffix = when {
            wasPenaltyCancelled -> " — CANCELLED PENALTY!"
            card.effect == SpecialEffect.WHOT_WILD -> " → ${newActiveShape.displayName}"
            else -> ""
        }
        logs.add("${player.name} played ${cardLabel(card)}$suffix$penaltyNote")

        var newState = state.copy(
            phase = GamePhase.PLAYING,
            players = updatedPlayers,
            currentPlayerIndex = nextIdx,
            market = updatedMarket,
            discardPile = updatedDiscard,
            activeShape = newActiveShape,
            pendingPickCount = nextPendingCount,
            pendingAttackType = nextAttackType,
            pendingWhotPlayerId = null,
            turnNumber = state.turnNumber + 1,
            eventSequence = seq,
            lastActionBanner = GameEventBanner(
                id = seq,
                title = bannerTitle,
                subtitle = bannerSubtitle,
                effect = if (wasPenaltyCancelled) SpecialEffect.NONE else card.effect,
                isAlert = penaltyApplied > 0
            ),
            lastMoveEvent = CardPlayEvent(
                sequence = seq,
                playerId = player.id,
                card = card,
                isDraw = false,
                drawCount = 1,
                effect = if (wasPenaltyCancelled) SpecialEffect.NONE else card.effect
            ),
            lastVoiceEvent = voiceEvent ?: state.lastVoiceEvent,
            recentMoveLog = logs.takeLast(10)
        )
        if (newState.mode == GameMode.PRACTICE) {
            newState = newState.copy(practiceHint = WhotAi.computePracticeHint(newState, nextIdx))
        }
        return MoveResult.Success(
            state = newState,
            effectTriggered = if (wasPenaltyCancelled) SpecialEffect.NONE else card.effect,
            cardsDrawnCount = penaltyApplied,
            soundHint = soundHint,
            wasPenaltyCancelled = wasPenaltyCancelled
        )
    }

    fun chooseWhotShape(state: GameState, playerId: String, shape: WhotShape): MoveResult {
        if (state.phase != GamePhase.AWAITING_WHOT_SHAPE) {
            return MoveResult.Invalid("No Whot shape selection pending.")
        }
        if (state.pendingWhotPlayerId != playerId) {
            return MoveResult.Invalid("Only the player who played Whot can choose the shape.")
        }
        if (shape == WhotShape.WHOT) {
            return MoveResult.Invalid("Select Circle, Triangle, Cross, Square, or Star.")
        }
        val playerIndex = state.players.indexOfFirst { it.id == playerId }
        val playerName = state.players.getOrNull(playerIndex)?.name ?: "Player"
        val nextIdx = nextActiveIndex(state.players, playerIndex, state.direction, steps = 1)
        val seq = state.eventSequence + 1L
        val logs = (state.recentMoveLog + "$playerName called ${shape.displayName}").takeLast(10)

        val nowMs = System.currentTimeMillis()
        var newState = state.copy(
            phase = GamePhase.PLAYING,
            activeShape = shape,
            currentPlayerIndex = nextIdx,
            pendingWhotPlayerId = null,
            turnNumber = state.turnNumber + 1,
            eventSequence = seq,
            lastActionBanner = GameEventBanner(
                id = seq,
                title = "WHOT! ${shape.displayName.uppercase()}",
                subtitle = "$playerName demands ${shape.displayName}",
                effect = SpecialEffect.WHOT_WILD
            ),
            lastVoiceEvent = VoiceEvent(
                eventId = "${state.gameId}_${seq}_WHOT_SHAPE",
                type = VoiceEventType.WHOT_SHAPE_CHOSEN,
                phrase = "I need ${shape.displayName}!",
                actorName = playerName,
                detail = shape.displayName,
                timestampMs = nowMs
            ),
            recentMoveLog = logs
        )
        if (newState.mode == GameMode.PRACTICE) {
            newState = newState.copy(practiceHint = WhotAi.computePracticeHint(newState, nextIdx))
        }
        return MoveResult.Success(newState, SpecialEffect.WHOT_WILD, 0, SoundHint.WHOT_CALL)
    }

    fun drawFromMarket(
        state: GameState,
        playerId: String,
        random: Random = Random.Default
    ): MoveResult {
        if (state.phase != GamePhase.PLAYING) {
            return MoveResult.Invalid("Cannot draw right now.")
        }
        val playerIndex = state.players.indexOfFirst { it.id == playerId }
        if (playerIndex == -1 || playerIndex != state.currentPlayerIndex) {
            return MoveResult.Invalid("Wait for your turn to draw.")
        }

        val updatedPlayers = state.players.toMutableList()
        val updatedMarket = state.market.toMutableList()
        val updatedDiscard = state.discardPile.toMutableList()
        val drawCount = if (state.pendingPickCount > 0) state.pendingPickCount else 1
        val drawn = drawFromMarketInternal(updatedMarket, updatedDiscard, drawCount, random)
        val player = updatedPlayers[playerIndex]

        updatedPlayers[playerIndex] = player.copy(
            hand = player.hand + drawn,
            announcedSemiLast = false,
            announcedLastCard = false,
            announcedCheckUp = false
        )

        val nextIdx = nextActiveIndex(updatedPlayers, playerIndex, state.direction, steps = 1)
        val seq = state.eventSequence + 1L
        val msg = if (state.pendingPickCount > 0) {
            "${player.name} took the hit: +${drawn.size} cards"
        } else {
            "${player.name} went to Market (+${drawn.size})"
        }
        val logs = (state.recentMoveLog + msg).takeLast(10)

        var newState = state.copy(
            players = updatedPlayers,
            market = updatedMarket,
            discardPile = updatedDiscard,
            currentPlayerIndex = nextIdx,
            pendingPickCount = 0,
            pendingAttackType = SpecialEffect.NONE,
            turnNumber = state.turnNumber + 1,
            eventSequence = seq,
            lastActionBanner = GameEventBanner(
                id = seq,
                title = if (drawCount > 1) "PICK ${drawn.size}!" else "MARKET",
                subtitle = msg,
                effect = if (drawCount > 1) state.pendingAttackType else SpecialEffect.NONE
            ),
            lastMoveEvent = CardPlayEvent(
                sequence = seq,
                playerId = player.id,
                card = drawn.firstOrNull() ?: WhotCard("draw_$seq", WhotShape.CIRCLE, 0),
                isDraw = true,
                drawCount = drawn.size.coerceAtLeast(1)
            ),
            recentMoveLog = logs
        )
        if (newState.mode == GameMode.PRACTICE) {
            newState = newState.copy(practiceHint = WhotAi.computePracticeHint(newState, nextIdx))
        }
        return MoveResult.Success(newState, SpecialEffect.NONE, drawn.size, SoundHint.CARD_DRAW)
    }

    fun makeAnnouncement(
        state: GameState,
        playerId: String,
        type: AnnouncementType
    ): MoveResult {
        val playerIndex = state.players.indexOfFirst { it.id == playerId }
        if (playerIndex == -1) return MoveResult.Invalid("Player not found.")
        val player = state.players[playerIndex]
        val updated = when (type) {
            AnnouncementType.SEMI_LAST -> player.copy(announcedSemiLast = true)
            AnnouncementType.LAST_CARD -> player.copy(announcedLastCard = true)
            AnnouncementType.CHECK_UP -> player.copy(announcedCheckUp = true)
        }
        val players = state.players.toMutableList().apply { set(playerIndex, updated) }
        val seq = state.eventSequence + 1L
        val voiceType = when (type) {
            AnnouncementType.SEMI_LAST -> VoiceEventType.SEMI_LAST
            AnnouncementType.LAST_CARD -> VoiceEventType.LAST_CARD
            AnnouncementType.CHECK_UP -> VoiceEventType.CHECK_UP
        }
        val newState = state.copy(
            players = players,
            eventSequence = seq,
            lastActionBanner = GameEventBanner(
                id = seq,
                title = type.label.uppercase(),
                subtitle = "${player.name} declares ${type.label}",
                effect = SpecialEffect.NONE
            ),
            lastVoiceEvent = VoiceEvent(
                eventId = "${state.gameId}_${seq}_${voiceType.name}",
                type = voiceType,
                phrase = type.label,
                actorName = player.name,
                timestampMs = System.currentTimeMillis()
            ),
            recentMoveLog = (state.recentMoveLog + "${player.name}: ${type.label}").takeLast(10)
        )
        return MoveResult.Success(newState, SpecialEffect.NONE, 0, SoundHint.ANNOUNCEMENT)
    }

    fun nextActiveIndex(
        players: List<PlayerState>,
        fromIndex: Int,
        direction: Int,
        steps: Int
    ): Int {
        if (players.isEmpty()) return 0
        if (steps == 0) return fromIndex
        var idx = fromIndex
        var remaining = steps
        var safety = 0
        while (remaining > 0 && safety < players.size * 4) {
            idx = ((idx + direction) % players.size + players.size) % players.size
            if (!players[idx].isEliminated) {
                remaining--
            }
            safety++
        }
        return idx
    }

    private fun drawFromMarketInternal(
        market: MutableList<WhotCard>,
        discardPile: MutableList<WhotCard>,
        count: Int,
        random: Random
    ): List<WhotCard> {
        val drawn = mutableListOf<WhotCard>()
        repeat(count) {
            if (market.isEmpty()) {
                recycleDiscardIntoMarket(market, discardPile, random)
            }
            if (market.isNotEmpty()) {
                drawn.add(market.removeAt(0))
            }
        }
        return drawn
    }

    fun recycleDiscardIntoMarket(
        market: MutableList<WhotCard>,
        discardPile: MutableList<WhotCard>,
        random: Random = Random.Default
    ) {
        if (discardPile.size <= 1) return
        val topCard = discardPile.removeAt(discardPile.lastIndex)
        val recycled = discardPile.shuffled(random)
        discardPile.clear()
        discardPile.add(topCard)
        market.addAll(recycled)
    }

    fun cardLabel(card: WhotCard): String =
        if (card.shape == WhotShape.WHOT) "Whot 20" else "${card.shape.displayName} ${card.number}"
}
