package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.game.RankTier
import com.example.game.RankingSystem
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val nickname: String = "Naija Champ",
    val avatarIndex: Int = 0,
    val customPhotoBase64: String? = null,
    val customPhotoUrl: String? = null,
    val photoSyncPending: Boolean = false,
    val regionCode: String = "NG",
    val eloRating: Int = 1000,
    val totalGames: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val tournamentsWon: Int = 0,
    val xp: Int = 0,
    val coins: Int = 500,
    val unlockedCardBacks: String = "ROYAL_MAROON,EMERALD_ADIRE",
    val unlockedTables: String = "CLASSIC_EMERALD,MIDNIGHT_ONYX"
) {
    val level: Int get() = (xp / 250) + 1
    val xpInLevel: Int get() = xp % 250
    val winRatePercent: Int get() = if (totalGames == 0) 0 else ((wins * 100f) / totalGames).toInt()
    val rankTier: RankTier get() = RankingSystem.tierForElo(eloRating)
}

@Entity(tableName = "match_history")
data class MatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val mode: String,
    val opponentSummary: String,
    val won: Boolean,
    val remainingCards: Int,
    val xpEarned: Int,
    val coinsEarned: Int,
    val eloDelta: Int = 0,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val code: String,
    val title: String,
    val description: String,
    val rewardCoins: Int,
    val unlocked: Boolean = false,
    val unlockedAtMs: Long = 0L
)

@Dao
interface ProfileDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM match_history ORDER BY timestampMs DESC LIMIT 25")
    fun observeRecentMatches(): Flow<List<MatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatch(match: MatchHistoryEntity)

    @Query("SELECT * FROM achievements ORDER BY unlocked DESC, rewardCoins ASC")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievements(items: List<AchievementEntity>)

    @Query("UPDATE achievements SET unlocked = 1, unlockedAtMs = :timestamp WHERE code = :code AND unlocked = 0")
    suspend fun unlockAchievement(code: String, timestamp: Long = System.currentTimeMillis())
}

@Database(
    entities = [PlayerProfileEntity::class, MatchHistoryEntity::class, AchievementEntity::class],
    version = 3,
    exportSchema = false
)
abstract class WhotDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    companion object {
        @Volatile
        private var INSTANCE: WhotDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN customPhotoUrl TEXT")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN photoSyncPending INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): WhotDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WhotDatabase::class.java,
                    "naija_whot_unleashed.db"
                ).addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build().also { INSTANCE = it }
            }
    }
}

class WhotRepository(private val dao: ProfileDao) {
    val profile: Flow<PlayerProfileEntity?> = dao.observeProfile()
    val recentMatches: Flow<List<MatchHistoryEntity>> = dao.observeRecentMatches()
    val achievements: Flow<List<AchievementEntity>> = dao.observeAchievements()

    suspend fun ensureSeeded() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(PlayerProfileEntity())
        }
        dao.insertAchievements(defaultAchievements())
    }

    suspend fun updateProfile(nickname: String, avatarIndex: Int, regionCode: String? = null) {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            current.copy(
                nickname = nickname.trim().take(18).ifEmpty { "Naija Champ" },
                avatarIndex = avatarIndex.coerceIn(0, 3),
                regionCode = regionCode ?: current.regionCode
            )
        )
    }

    suspend fun updateProfilePhoto(photoBase64: String?) {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            current.copy(
                customPhotoBase64 = photoBase64,
                customPhotoUrl = if (photoBase64 == null) null else current.customPhotoUrl,
                photoSyncPending = photoBase64 != null
            )
        )
    }

    suspend fun markProfilePhotoUploaded(photoUrl: String) {
        val current = dao.getProfileOnce() ?: return
        dao.upsertProfile(
            current.copy(
                customPhotoUrl = photoUrl,
                photoSyncPending = false
            )
        )
    }

    suspend fun clearProfilePhoto() {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            current.copy(
                customPhotoBase64 = null,
                customPhotoUrl = null,
                photoSyncPending = false
            )
        )
    }

    suspend fun recordMatchResult(
        mode: String,
        opponentSummary: String,
        won: Boolean,
        remainingCards: Int,
        eloDelta: Int = 0,
        isTournamentChampion: Boolean = false
    ) {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        val xpGain = if (won) (if (isTournamentChampion) 220 else 95) else 25
        val coinGain = if (won) (if (isTournamentChampion) 300 else 100) else 20
        val newStreak = if (won) current.currentStreak + 1 else 0
        val updated = current.copy(
            totalGames = current.totalGames + 1,
            wins = current.wins + if (won) 1 else 0,
            losses = current.losses + if (won) 0 else 1,
            currentStreak = newStreak,
            bestStreak = maxOf(current.bestStreak, newStreak),
            tournamentsWon = current.tournamentsWon + if (isTournamentChampion) 1 else 0,
            eloRating = (current.eloRating + eloDelta).coerceIn(100, 4000),
            xp = current.xp + xpGain,
            coins = current.coins + coinGain
        )
        dao.upsertProfile(updated)
        dao.insertMatch(
            MatchHistoryEntity(
                mode = mode,
                opponentSummary = opponentSummary,
                won = won,
                remainingCards = remainingCards,
                xpEarned = xpGain,
                coinsEarned = coinGain,
                eloDelta = eloDelta
            )
        )
        if (updated.wins >= 1) dao.unlockAchievement("FIRST_WIN")
        if (updated.bestStreak >= 3) dao.unlockAchievement("STREAK_3")
        if (updated.totalGames >= 10) dao.unlockAchievement("VETERAN_10")
        if (isTournamentChampion) dao.unlockAchievement("TOURNEY_KING")
        if (mode.contains("Local", ignoreCase = true) && won) dao.unlockAchievement("HOTSPOT_HOST")
        if (updated.eloRating >= 1350) dao.unlockAchievement("GOLD_RANK")
    }

    suspend fun unlockCardBack(code: String, cost: Int): Boolean {
        val current = dao.getProfileOnce() ?: return false
        val owned = current.unlockedCardBacks.split(",").filter { it.isNotBlank() }.toMutableSet()
        if (owned.contains(code)) return true
        if (current.coins < cost) return false
        owned.add(code)
        dao.upsertProfile(
            current.copy(coins = current.coins - cost, unlockedCardBacks = owned.joinToString(","))
        )
        return true
    }

    suspend fun unlockTable(code: String, cost: Int): Boolean {
        val current = dao.getProfileOnce() ?: return false
        val owned = current.unlockedTables.split(",").filter { it.isNotBlank() }.toMutableSet()
        if (owned.contains(code)) return true
        if (current.coins < cost) return false
        owned.add(code)
        dao.upsertProfile(
            current.copy(coins = current.coins - cost, unlockedTables = owned.joinToString(","))
        )
        return true
    }

    private fun defaultAchievements(): List<AchievementEntity> = listOf(
        AchievementEntity("FIRST_WIN", "First Check Up!", "Win your first match of Naija Whot.", 100),
        AchievementEntity("STREAK_3", "Unstoppable!", "Win 3 games in a row.", 200),
        AchievementEntity("VETERAN_10", "Table Regular", "Complete 10 total matches.", 250),
        AchievementEntity("TOURNEY_KING", "Lagos Champion", "Win a 4-player Tournament.", 500),
        AchievementEntity("HOTSPOT_HOST", "Area Boss", "Win a Local Wi-Fi Hotspot match.", 300),
        AchievementEntity("GOLD_RANK", "Golden Card", "Reach Gold competitive rank (1350 Elo).", 400)
    )
}
