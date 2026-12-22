package com.example.game

import androidx.compose.ui.graphics.Color
import java.security.MessageDigest
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 10-tier competitive Naija Whot ranking ladder with Elo rating calculation.
 */
enum class RankTier(
    val level: Int,
    val title: String,
    val minElo: Int,
    val colorHex: Long,
    val accentHex: Long
) {
    ROOKIE(1, "Rookie", 0, 0xFF7D8C85, 0xFFB2C0B9),
    BEGINNER(2, "Beginner", 900, 0xFF5D9E7A, 0xFFA2DAB9),
    BRONZE(3, "Bronze", 1050, 0xFFCD7F32, 0xFFF0B473),
    SILVER(4, "Silver", 1200, 0xFFAEB9C4, 0xFFE6EEF5),
    GOLD(5, "Gold", 1350, 0xFFD4AF37, 0xFFFFE694),
    PLATINUM(6, "Platinum", 1500, 0xFF4ECDC4, 0xFFB2F5EE),
    DIAMOND(7, "Diamond", 1650, 0xFF5B9EFF, 0xFFC0DBFF),
    MASTER(8, "Master", 1800, 0xFFB56BFF, 0xFFE3C2FF),
    GRANDMASTER(9, "Grandmaster", 2000, 0xFFFF5E78, 0xFFFFB3C0),
    NAIJA_LEGEND(10, "Naija Legend", 2200, 0xFFF6DC8A, 0xFF6B1224);

    val primaryColor: Color get() = Color(colorHex)
    val accentColor: Color get() = Color(accentHex)
}

object RankingSystem {

    fun tierForElo(elo: Int): RankTier =
        RankTier.entries.lastOrNull { elo >= it.minElo } ?: RankTier.ROOKIE

    /**
     * Computes updated Elo rating for a competitive match result.
     * Invalid or disconnected matches pass `isValidCompetitiveMatch = false` and gain 0 points.
     */
    fun calculateEloDelta(
        playerElo: Int,
        averageOpponentElo: Int,
        won: Boolean,
        isValidCompetitiveMatch: Boolean = true,
        isTournament: Boolean = false
    ): Int {
        if (!isValidCompetitiveMatch) return 0
        val kFactor = if (isTournament) 40.0 else 32.0
        val expected = 1.0 / (1.0 + 10.0.pow((averageOpponentElo - playerElo) / 400.0))
        val score = if (won) 1.0 else 0.0
        return (kFactor * (score - expected)).roundToInt().coerceIn(-35, 45)
    }

    fun aiEloForDifficulty(difficulty: AiDifficulty): Int = when (difficulty) {
        AiDifficulty.EASY -> 880
        AiDifficulty.NORMAL -> 1180
        AiDifficulty.HARD -> 1580
    }

    fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
