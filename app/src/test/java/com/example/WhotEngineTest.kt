package com.example

import com.example.game.AiDifficulty
import com.example.game.AnnouncementType
import com.example.game.GameMode
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.HouseRules
import com.example.game.MoveResult
import com.example.game.PlayerState
import com.example.game.SpecialEffect
import com.example.game.TournamentManager
import com.example.game.WhotCard
import com.example.game.WhotEngine
import com.example.game.WhotShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WhotEngineTest {

    @Test
    fun standardDeck_hasAuthentic54Cards() {
        val deck = WhotEngine.createStandardDeck()
        assertEquals(54, deck.size)
        assertEquals(12, deck.count { it.shape == WhotShape.CIRCLE })
        assertEquals(12, deck.count { it.shape == WhotShape.TRIANGLE })
        assertEquals(9, deck.count { it.shape == WhotShape.CROSS })
        assertEquals(9, deck.count { it.shape == WhotShape.SQUARE })
        assertEquals(7, deck.count { it.shape == WhotShape.STAR })
        assertEquals(5, deck.count { it.shape == WhotShape.WHOT && it.number == 20 })
    }

    @Test
    fun pickTwoDefense_defaultCancelsPenaltyAndNeverAccumulates() {
        val p1 = PlayerState("p1", "Ada", hand = listOf(WhotCard("c2", WhotShape.CIRCLE, 2), WhotCard("c10", WhotShape.CIRCLE, 10)))
        val p2 = PlayerState("p2", "Emeka", hand = listOf(WhotCard("t2", WhotShape.TRIANGLE, 2), WhotCard("t10", WhotShape.TRIANGLE, 10)))
        val p3 = PlayerState("p3", "Zainab", hand = listOf(WhotCard("s4", WhotShape.SQUARE, 4), WhotCard("s9", WhotShape.SQUARE, 9)))
        val state = GameState(
            gameId = "g1",
            players = listOf(p1, p2, p3),
            currentPlayerIndex = 0,
            market = listOf(
                WhotCard("m1", WhotShape.CROSS, 7),
                WhotCard("m2", WhotShape.SQUARE, 3),
                WhotCard("m3", WhotShape.CIRCLE, 4),
                WhotCard("m4", WhotShape.TRIANGLE, 7)
            ),
            discardPile = listOf(WhotCard("c4", WhotShape.CIRCLE, 4)),
            activeShape = WhotShape.CIRCLE
        )
        assertEquals(com.example.game.PenaltyRuleMode.CANCEL_ON_DEFENSE, state.houseRules.penaltyRuleMode)

        val r1 = WhotEngine.playCard(state, "p1", "c2") as MoveResult.Success
        assertEquals(2, r1.state.pendingPickCount)
        assertEquals(1, r1.state.currentPlayerIndex)
        // Non-defense card must still be rejected while Pick 2 is active
        assertTrue(WhotEngine.playCard(r1.state, "p2", "t10") is MoveResult.Invalid)
        // Defending with Triangle 2 CANCELS the penalty completely (never becomes Pick 4!)
        val r2 = WhotEngine.playCard(r1.state, "p2", "t2") as MoveResult.Success
        assertTrue(r2.wasPenaltyCancelled)
        assertEquals(0, r2.state.pendingPickCount)
        assertEquals(SpecialEffect.NONE, r2.state.pendingAttackType)
        assertEquals(2, r2.state.currentPlayerIndex)
        assertEquals(1, r2.state.players[1].cardCount) // p2 didn't draw any penalty cards (only spent 1 card -> 1 left)
        assertEquals(2, r2.state.players[2].cardCount) // p3 picks ZERO penalty cards
        assertEquals(com.example.game.VoiceEventType.PENALTY_CANCELLED, r2.state.lastVoiceEvent?.type)
        // Player C can now draw normally (only 1 card, NOT 2 or 4!)
        val r3 = WhotEngine.drawFromMarket(r2.state, "p3") as MoveResult.Success
        assertEquals(3, r3.state.players[2].cardCount) // 2 + 1 normal draw
    }

    @Test
    fun pickThreeDefense_defaultCancelsPenaltyCompletely() {
        val p1 = PlayerState("p1", "Ada", hand = listOf(WhotCard("c5", WhotShape.CIRCLE, 5), WhotCard("c10", WhotShape.CIRCLE, 10)))
        val p2 = PlayerState("p2", "Emeka", hand = listOf(WhotCard("s5", WhotShape.STAR, 5), WhotCard("s7", WhotShape.STAR, 7)))
        val p3 = PlayerState("p3", "Bola", hand = listOf(WhotCard("t3", WhotShape.TRIANGLE, 3)))
        val state = GameState(
            gameId = "g_p3",
            players = listOf(p1, p2, p3),
            currentPlayerIndex = 0,
            market = listOf(WhotCard("m1", WhotShape.CROSS, 7), WhotCard("m2", WhotShape.SQUARE, 3), WhotCard("m3", WhotShape.CIRCLE, 4)),
            discardPile = listOf(WhotCard("c4", WhotShape.CIRCLE, 4)),
            activeShape = WhotShape.CIRCLE
        )
        val r1 = WhotEngine.playCard(state, "p1", "c5") as MoveResult.Success
        assertEquals(3, r1.state.pendingPickCount)
        val r2 = WhotEngine.playCard(r1.state, "p2", "s5") as MoveResult.Success
        assertTrue(r2.wasPenaltyCancelled)
        assertEquals(0, r2.state.pendingPickCount)
        assertEquals(2, r2.state.currentPlayerIndex)
    }

    @Test
    fun pickTwoDefense_stacksOnlyWhenStackRuleExplicitlySelected() {
        val p1 = PlayerState("p1", "Ada", hand = listOf(WhotCard("c2", WhotShape.CIRCLE, 2), WhotCard("c10", WhotShape.CIRCLE, 10)))
        val p2 = PlayerState("p2", "Emeka", hand = listOf(WhotCard("t2", WhotShape.TRIANGLE, 2), WhotCard("t10", WhotShape.TRIANGLE, 10)))
        val state = GameState(
            gameId = "g_stack",
            players = listOf(p1, p2),
            currentPlayerIndex = 0,
            market = listOf(
                WhotCard("m1", WhotShape.CROSS, 7),
                WhotCard("m2", WhotShape.SQUARE, 3),
                WhotCard("m3", WhotShape.CIRCLE, 4),
                WhotCard("m4", WhotShape.TRIANGLE, 7)
            ),
            discardPile = listOf(WhotCard("c4", WhotShape.CIRCLE, 4)),
            activeShape = WhotShape.CIRCLE,
            houseRules = HouseRules(
                pickTwoDefendPickTwo = true,
                penaltyRuleMode = com.example.game.PenaltyRuleMode.STACK_PENALTIES
            )
        )
        val r1 = WhotEngine.playCard(state, "p1", "c2") as MoveResult.Success
        assertEquals(2, r1.state.pendingPickCount)
        val r2 = WhotEngine.playCard(r1.state, "p2", "t2") as MoveResult.Success
        assertFalse(r2.wasPenaltyCancelled)
        assertEquals(4, r2.state.pendingPickCount)
        assertEquals(0, r2.state.currentPlayerIndex)
    }

    @Test
    fun crossDefenseRule_allowsPickThreeToCancelPickTwo() {
        val p1 = PlayerState("p1", "Ada", hand = listOf(WhotCard("c2", WhotShape.CIRCLE, 2), WhotCard("c10", WhotShape.CIRCLE, 10)))
        val p2 = PlayerState("p2", "Emeka", hand = listOf(WhotCard("t5", WhotShape.TRIANGLE, 5), WhotCard("t10", WhotShape.TRIANGLE, 10)))
        val state = GameState(
            gameId = "g_cross",
            players = listOf(p1, p2),
            discardPile = listOf(WhotCard("c4", WhotShape.CIRCLE, 4)),
            activeShape = WhotShape.CIRCLE,
            houseRules = HouseRules(
                allowStackingAcrossAttacks = true,
                penaltyRuleMode = com.example.game.PenaltyRuleMode.CANCEL_ON_DEFENSE
            )
        )
        val r1 = WhotEngine.playCard(state, "p1", "c2") as MoveResult.Success
        val r2 = WhotEngine.playCard(r1.state, "p2", "t5") as MoveResult.Success
        assertTrue(r2.wasPenaltyCancelled)
        assertEquals(0, r2.state.pendingPickCount)
    }

    @Test
    fun aiHintAndDefense_workUnderCancelModeAndRecordDurationOnWin() {
        val p1 = PlayerState("p1", "Ada", hand = listOf(WhotCard("c10", WhotShape.CIRCLE, 10)))
        val p2 = PlayerState("p2", "AI", isAi = true, hand = listOf(WhotCard("t2", WhotShape.TRIANGLE, 2), WhotCard("t7", WhotShape.TRIANGLE, 7)))
        val state = GameState(
            gameId = "g_ai_cancel",
            players = listOf(p1, p2),
            currentPlayerIndex = 0,
            discardPile = listOf(WhotCard("c4", WhotShape.CIRCLE, 4)),
            activeShape = WhotShape.CIRCLE,
            pendingPickCount = 2,
            pendingAttackType = SpecialEffect.PICK_TWO,
            matchStartTimeMs = System.currentTimeMillis() - 4200L
        )
        val hint = com.example.game.WhotAi.computePracticeHint(
            state.copy(players = listOf(p2.copy(isAi = false), p1), currentPlayerIndex = 0),
            playerIndex = 0
        )
        assertTrue(hint.contains("cancel", ignoreCase = true))

        val winState = state.copy(pendingPickCount = 0, pendingAttackType = SpecialEffect.NONE)
        val winRes = WhotEngine.playCard(winState, "p1", "c10") as MoveResult.Success
        assertEquals(GamePhase.ROUND_OVER, winRes.state.phase)
        assertEquals("p1", winRes.state.winnerId)
        assertTrue(winRes.state.matchDurationMs >= 4000L)
        assertEquals(com.example.game.VoiceEventType.GAME_OVER, winRes.state.lastVoiceEvent?.type)

        val decoded = GameState.fromJson(winRes.state.toRedactedJsonForPlayer("p1"))
        assertEquals(com.example.game.PenaltyRuleMode.CANCEL_ON_DEFENSE, decoded.houseRules.penaltyRuleMode)
        assertEquals(winRes.state.lastVoiceEvent?.eventId, decoded.lastVoiceEvent?.eventId)
    }

    @Test
    fun generalMarket_makesOthersDrawOneAndCasterPlaysAgain() {
        val p1 = PlayerState("p1", "A", hand = listOf(WhotCard("c14", WhotShape.CIRCLE, 14), WhotCard("c7", WhotShape.CIRCLE, 7)))
        val p2 = PlayerState("p2", "B", hand = listOf(WhotCard("t7", WhotShape.TRIANGLE, 7)))
        val p3 = PlayerState("p3", "C", hand = listOf(WhotCard("s7", WhotShape.SQUARE, 7)))
        val state = GameState(
            gameId = "g2",
            players = listOf(p1, p2, p3),
            market = listOf(WhotCard("m1", WhotShape.CROSS, 10), WhotCard("m2", WhotShape.STAR, 4)),
            discardPile = listOf(WhotCard("c3", WhotShape.CIRCLE, 3)),
            activeShape = WhotShape.CIRCLE
        )
        val res = WhotEngine.playCard(state, "p1", "c14") as MoveResult.Success
        assertEquals(0, res.state.currentPlayerIndex) // Caster plays again
        assertEquals(2, res.state.players[1].cardCount)
        assertEquals(2, res.state.players[2].cardCount)
        assertEquals(0, res.state.marketCount)
    }

    @Test
    fun whotWild_requiresShapeSelectionBeforeTurnAdvances() {
        val p1 = PlayerState("p1", "A", hand = listOf(WhotCard("w1", WhotShape.WHOT, 20), WhotCard("c7", WhotShape.CIRCLE, 7)))
        val p2 = PlayerState("p2", "B", hand = listOf(WhotCard("s7", WhotShape.STAR, 7)))
        val state = GameState(
            gameId = "g3",
            players = listOf(p1, p2),
            discardPile = listOf(WhotCard("c3", WhotShape.CIRCLE, 3)),
            activeShape = WhotShape.CIRCLE
        )
        val r1 = WhotEngine.playCard(state, "p1", "w1") as MoveResult.Success
        assertEquals(GamePhase.AWAITING_WHOT_SHAPE, r1.state.phase)
        val r2 = WhotEngine.chooseWhotShape(r1.state, "p1", WhotShape.STAR) as MoveResult.Success
        assertEquals(GamePhase.PLAYING, r2.state.phase)
        assertEquals(WhotShape.STAR, r2.state.activeShape)
        assertEquals(1, r2.state.currentPlayerIndex)
    }

    @Test
    fun specialCannotFinishRule_blocksWinningOnSpecialCard() {
        val p1 = PlayerState("p1", "A", hand = listOf(WhotCard("c2", WhotShape.CIRCLE, 2)))
        val p2 = PlayerState("p2", "B", hand = listOf(WhotCard("c7", WhotShape.CIRCLE, 7)))
        val state = GameState(
            gameId = "g4",
            players = listOf(p1, p2),
            discardPile = listOf(WhotCard("c4", WhotShape.CIRCLE, 4)),
            activeShape = WhotShape.CIRCLE,
            houseRules = HouseRules(specialCardsCanFinish = false)
        )
        val res = WhotEngine.playCard(state, "p1", "c2")
        assertTrue(res is MoveResult.Invalid)
    }

    @Test
    fun marketRecycling_reshufflesDiscardKeepingTopCard() {
        val market = mutableListOf<WhotCard>()
        val discard = mutableListOf(
            WhotCard("a", WhotShape.CIRCLE, 3),
            WhotCard("b", WhotShape.TRIANGLE, 7),
            WhotCard("top", WhotShape.SQUARE, 10)
        )
        WhotEngine.recycleDiscardIntoMarket(market, discard)
        assertEquals(2, market.size)
        assertEquals(1, discard.size)
        assertEquals("top", discard.last().id)
    }

    @Test
    fun antiCheatRedaction_hidesOtherPlayersHands() {
        val players = listOf(
            PlayerState("p1", "Host", isHost = true),
            PlayerState("p2", "Guest", isAi = false)
        )
        val state = WhotEngine.startNewGame(players, GameMode.LOCAL_MULTIPLAYER, HouseRules())
        val jsonForP2 = state.toRedactedJsonForPlayer("p2")
        val decoded = GameState.fromJson(jsonForP2)
        assertTrue(decoded.players[0].hand.isEmpty())
        assertEquals(5, decoded.players[1].hand.size)
    }

    @Test
    fun tournamentManager_eliminatesHighestScorePlayer() {
        val players = listOf(
            PlayerState("p1", "Ada", cumulativeScore = 0),
            PlayerState("p2", "Emeka", cumulativeScore = 40),
            PlayerState("p3", "Zainab", cumulativeScore = 15)
        )
        val state = GameState(
            gameId = "t1",
            mode = GameMode.TOURNAMENT,
            phase = GamePhase.ROUND_OVER,
            players = players,
            winnerId = "p1",
            activeShape = WhotShape.CIRCLE
        )
        val after = TournamentManager.processRoundResult(state)
        assertTrue(after.isTournamentElimination)
        assertEquals("Emeka", after.eliminatedPlayerName)
        assertTrue(after.players[1].isEliminated)
        assertFalse(after.players[0].isEliminated)
    }

    @Test
    fun fivePlayerMatch_dealsCardsCorrectlyAndLeavesMarket() {
        val players = (1..5).map { PlayerState("p$it", "Player $it") }
        val state = WhotEngine.startNewGame(players, GameMode.CUSTOM, HouseRules(initialHandSize = 5))
        assertEquals(5, state.players.size)
        state.players.forEach { assertEquals(5, it.hand.size) }
        // 54 total - 25 dealt - 1 starter = 28 left in market
        assertEquals(28, state.marketCount)
    }

    @Test
    fun redactedJson_preservesHiddenCardCountForMiniatureBacks() {
        val players = (1..4).map { PlayerState("p$it", "Player $it") }
        val state = WhotEngine.startNewGame(players, GameMode.LOCAL_MULTIPLAYER, HouseRules(initialHandSize = 5))
        val decoded = GameState.fromJson(state.toRedactedJsonForPlayer("p1"))
        // Opponents' hands are hidden for anti-cheat, yet exact cardCount is preserved for miniature card backs!
        assertEquals(5, decoded.players[0].hand.size)
        assertTrue(decoded.players[1].hand.isEmpty())
        assertEquals(5, decoded.players[1].cardCount)
        assertEquals(5, decoded.players[2].cardCount)
        assertEquals(5, decoded.players[3].cardCount)
    }

    @Test
    fun playCard_emitsSynchronizedCardPlayEvent() {
        val p1 = PlayerState("p1", "Ada", hand = listOf(WhotCard("c7", WhotShape.CIRCLE, 7), WhotCard("c10", WhotShape.CIRCLE, 10)))
        val p2 = PlayerState("p2", "Emeka", hand = listOf(WhotCard("t7", WhotShape.TRIANGLE, 7)))
        val state = GameState(
            gameId = "g_anim",
            players = listOf(p1, p2),
            discardPile = listOf(WhotCard("c4", WhotShape.CIRCLE, 4)),
            activeShape = WhotShape.CIRCLE
        )
        val res = WhotEngine.playCard(state, "p1", "c7") as MoveResult.Success
        val ev = res.state.lastMoveEvent
        assertTrue(ev != null)
        assertEquals("p1", ev!!.playerId)
        assertEquals("c7", ev.card.id)
        assertFalse(ev.isDraw)
    }

    @Test
    fun rankingSystem_maps10TiersAndZeroesInvalidMatches() {
        assertEquals(10, com.example.game.RankTier.entries.size)
        assertEquals(com.example.game.RankTier.ROOKIE, com.example.game.RankingSystem.tierForElo(500))
        assertEquals(com.example.game.RankTier.GOLD, com.example.game.RankingSystem.tierForElo(1350))
        assertEquals(com.example.game.RankTier.NAIJA_LEGEND, com.example.game.RankingSystem.tierForElo(2300))

        val winDelta = com.example.game.RankingSystem.calculateEloDelta(1200, 1200, won = true, isValidCompetitiveMatch = true)
        assertTrue(winDelta > 0)
        val invalidDelta = com.example.game.RankingSystem.calculateEloDelta(1200, 1200, won = true, isValidCompetitiveMatch = false)
        assertEquals(0, invalidDelta)
    }
}
