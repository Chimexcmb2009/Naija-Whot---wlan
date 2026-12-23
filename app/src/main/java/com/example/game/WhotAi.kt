package com.example.game

import kotlin.random.Random

data class AiDecision(
    val cardId: String?,        // null means draw from market
    val chosenShape: WhotShape? = null,
    val announcement: AnnouncementType? = null
)

/**
 * Multi-difficulty Whot AI with Easy, Normal, and strategic Hard play.
 */
object WhotAi {

    fun chooseMove(
        state: GameState,
        playerIndex: Int,
        random: Random = Random.Default
    ): AiDecision {
        val player = state.players.getOrNull(playerIndex) ?: return AiDecision(null)
        val playable = WhotEngine.playableCardsFor(player, state).filter { card ->
            !(player.hand.size == 1 && card.isSpecial && !state.houseRules.specialCardsCanFinish)
        }
        if (playable.isEmpty()) return AiDecision(null)

        val chosenCard = when (player.difficulty) {
            AiDifficulty.EASY -> {
                if (state.pendingPickCount > 0 && random.nextFloat() < 0.35f) {
                    return AiDecision(null)
                }
                playable.random(random)
            }
            AiDifficulty.NORMAL -> chooseNormalCard(playable, player, state)
            AiDifficulty.HARD -> chooseHardCard(playable, player, state)
        }

        val whotShape = if (chosenCard.effect == SpecialEffect.WHOT_WILD) {
            pickBestShapeForHand(player.hand.filter { it.id != chosenCard.id })
        } else {
            null
        }

        val announcement = when {
            player.hand.size == 1 && !player.announcedCheckUp -> AnnouncementType.CHECK_UP
            player.hand.size == 2 && !player.announcedLastCard -> AnnouncementType.LAST_CARD
            player.hand.size == 3 && !player.announcedSemiLast -> AnnouncementType.SEMI_LAST
            else -> null
        }

        return AiDecision(chosenCard.id, whotShape, announcement)
    }

    private fun chooseNormalCard(
        playable: List<WhotCard>,
        player: PlayerState,
        state: GameState
    ): WhotCard {
        val nonWhot = playable.filter { it.shape != WhotShape.WHOT }
        val pool = nonWhot.ifEmpty { playable }
        // Prioritize defending attacks, then matching high-frequency suits in hand.
        if (state.pendingPickCount > 0) {
            return pool.maxByOrNull { it.number } ?: playable.first()
        }
        return pool.maxByOrNull { card ->
            val suitCount = player.hand.count { it.shape == card.shape }
            var score = suitCount * 10 + card.pointValue
            if (card.effect == SpecialEffect.HOLD_ON || card.effect == SpecialEffect.GENERAL_MARKET) score += 18
            if (card.effect == SpecialEffect.PICK_TWO || card.effect == SpecialEffect.PICK_THREE) score += 12
            if (card.effect == SpecialEffect.WHOT_WILD) score -= 25
            score
        } ?: playable.first()
    }

    private fun chooseHardCard(
        playable: List<WhotCard>,
        player: PlayerState,
        state: GameState
    ): WhotCard {
        val nextOpponent = state.players[WhotEngine.nextActiveIndex(state.players, state.currentPlayerIndex, state.direction, 1)]
        val dangerMode = nextOpponent.cardCount <= 2
        val minOpponentCards = state.players.filter { it.id != player.id && !it.isEliminated }.minOfOrNull { it.cardCount } ?: 5
        val remainingHand = player.hand

        return playable.maxByOrNull { card ->
            val afterHand = remainingHand.filter { it.id != card.id }
            val suitCount = afterHand.count { it.shape == card.shape && it.shape != WhotShape.WHOT }
            val canChainAfterHoldOn = afterHand.any {
                it.shape == card.shape || it.number == card.number || it.shape == WhotShape.WHOT
            }
            var score = 0

            // Always shed winning card immediately.
            if (afterHand.isEmpty()) score += 1000

            // Shed heavy point cards (especially Stars which count double!).
            score += card.pointValue * 2

            // Suit continuity keeps us from getting stranded in the market.
            score += suitCount * 14

            // Tactical special card evaluation.
            when (card.effect) {
                SpecialEffect.HOLD_ON -> {
                    score += if (canChainAfterHoldOn) 45 else 10
                    if (player.hand.size <= 3 && canChainAfterHoldOn) score += 35
                }
                SpecialEffect.GENERAL_MARKET -> {
                    score += if (minOpponentCards <= 2) 55 else 35
                    if (canChainAfterHoldOn) score += 20
                }
                SpecialEffect.PICK_TWO -> {
                    score += if (state.pendingPickCount > 0) 90 else if (dangerMode) 75 else 24
                }
                SpecialEffect.PICK_THREE -> {
                    score += if (state.pendingPickCount > 0) 95 else if (dangerMode) 85 else 28
                }
                SpecialEffect.SUSPENSION -> {
                    score += if (dangerMode) 65 else 22
                }
                SpecialEffect.WHOT_WILD -> {
                    // Save Whot 20 for emergencies or winning setups!
                    score -= 40
                    if (playable.size == 1) score += 60
                    if (afterHand.size == 1) score += 150
                    if (dangerMode && afterHand.count { it.shape == pickBestShapeForHand(afterHand) } >= 2) {
                        score += 20
                    }
                }
                SpecialEffect.NONE -> Unit
            }

            // Avoid giving away a shape we have zero backup cards in unless necessary.
            if (suitCount == 0 && card.shape != WhotShape.WHOT && afterHand.isNotEmpty()) {
                score -= 10
            }

            score
        } ?: playable.first()
    }

    fun pickBestShapeForHand(hand: List<WhotCard>): WhotShape {
        val grouped = hand.filter { it.shape != WhotShape.WHOT }.groupBy { it.shape }
        return grouped.maxByOrNull { (_, cards) ->
            cards.size * 100 + cards.sumOf { it.pointValue }
        }?.key ?: WhotShape.CIRCLE
    }

    fun computePracticeHint(state: GameState, playerIndex: Int): String {
        val player = state.players.getOrNull(playerIndex) ?: return ""
        if (player.isAi) return ""
        val playable = WhotEngine.playableCardsFor(player, state)
        if (playable.isEmpty()) {
            return if (state.pendingPickCount > 0) {
                "Tip: You have no defense card. Tap the Market deck to pick ${state.pendingPickCount} cards."
            } else {
                "Tip: No card matches ${state.activeShape.displayName} or ${state.topCard?.number}. Tap Market to draw 1."
            }
        }
        val best = chooseHardCard(playable, player, state)
        val isDefending = state.pendingPickCount > 0
        val cancelMode = state.houseRules.penaltyRuleMode == PenaltyRuleMode.CANCEL_ON_DEFENSE
        val reason = when (best.effect) {
            SpecialEffect.PICK_TWO -> when {
                isDefending && cancelMode -> "to cancel the pending penalty completely"
                isDefending -> "to defend and stack +2 onto the next player"
                else -> "to force the next player to defend or pick 2"
            }
            SpecialEffect.PICK_THREE -> when {
                isDefending && cancelMode -> "to cancel the pending penalty completely"
                isDefending -> "to defend and stack +3 onto the next player"
                else -> "to force the next player to defend or pick 3"
            }
            SpecialEffect.HOLD_ON -> "to keep your turn and chain another card"
            SpecialEffect.GENERAL_MARKET -> "to make everyone pick 1 while you play again"
            SpecialEffect.SUSPENSION -> "to skip the next player's turn"
            SpecialEffect.WHOT_WILD -> "to call your strongest shape"
            SpecialEffect.NONE -> "to reduce your hand points and keep control of ${best.shape.displayName}"
        }
        return "Coach Hint: Try playing ${WhotEngine.cardLabel(best)} $reason."
    }
}
