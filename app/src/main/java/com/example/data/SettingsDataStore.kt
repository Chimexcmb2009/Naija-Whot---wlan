package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.VoiceStyle
import com.example.game.HouseRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.whotDataStore: DataStore<Preferences> by preferencesDataStore(name = "whot_settings")

enum class CardBackTheme(val code: String, val label: String, val cost: Int) {
    ROYAL_MAROON("ROYAL_MAROON", "Royal Maroon", 0),
    EMERALD_ADIRE("EMERALD_ADIRE", "Emerald Adire", 0),
    GOLD_SOVEREIGN("GOLD_SOVEREIGN", "Gold Sovereign", 250),
    LAGOS_NIGHT("LAGOS_NIGHT", "Lagos Night", 350)
}

enum class TableTheme(val code: String, val label: String, val cost: Int) {
    CLASSIC_EMERALD("CLASSIC_EMERALD", "Classic Emerald", 0),
    MIDNIGHT_ONYX("MIDNIGHT_ONYX", "Midnight Onyx", 0),
    ROYAL_CRIMSON("ROYAL_CRIMSON", "Royal Crimson", 300),
    SAPPHIRE_LOUNGE("SAPPHIRE_LOUNGE", "Sapphire Lounge", 400)
}

data class AppPreferences(
    val sfxEnabled: Boolean = true,
    val sfxVolume: Float = 0.85f,
    val musicEnabled: Boolean = false,
    val musicVolume: Float = 0.4f,
    val hapticsEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val voiceVolume: Float = 0.9f,
    val voiceStyle: VoiceStyle = VoiceStyle.NIGERIAN_CLASSIC,
    val cardBackTheme: CardBackTheme = CardBackTheme.ROYAL_MAROON,
    val tableTheme: TableTheme = TableTheme.CLASSIC_EMERALD,
    val cardFaceCream: Boolean = true,
    val houseRules: HouseRules = HouseRules()
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val VOICE_STYLE = stringPreferencesKey("voice_style")
        val CARD_BACK = stringPreferencesKey("card_back")
        val TABLE_THEME = stringPreferencesKey("table_theme")
        val CARD_FACE_CREAM = booleanPreferencesKey("card_face_cream")

        val RULE_DEFEND_PICK_2 = booleanPreferencesKey("rule_defend_pick_2")
        val RULE_DEFEND_PICK_3 = booleanPreferencesKey("rule_defend_pick_3")
        val RULE_STACK_CROSS = booleanPreferencesKey("rule_stack_cross")
        val RULE_PENALTY_MODE = stringPreferencesKey("rule_penalty_mode")
        val RULE_SPECIAL_FINISH = booleanPreferencesKey("rule_special_finish")
        val RULE_STAR_8_TWO = booleanPreferencesKey("rule_star_8_two")
        val RULE_HOLD_ON_PLAY_AGAIN = booleanPreferencesKey("rule_hold_on_play_again")
        val RULE_AUTO_ANNOUNCE = booleanPreferencesKey("rule_auto_announce")
        val RULE_HAND_SIZE = intPreferencesKey("rule_hand_size")
    }

    val preferences: Flow<AppPreferences> = context.whotDataStore.data.map { p ->
        AppPreferences(
            sfxEnabled = p[Keys.SFX_ENABLED] ?: true,
            sfxVolume = p[Keys.SFX_VOLUME] ?: 0.85f,
            musicEnabled = p[Keys.MUSIC_ENABLED] ?: false,
            musicVolume = p[Keys.MUSIC_VOLUME] ?: 0.4f,
            hapticsEnabled = p[Keys.HAPTICS_ENABLED] ?: true,
            voiceEnabled = p[Keys.VOICE_ENABLED] ?: true,
            voiceVolume = p[Keys.VOICE_VOLUME] ?: 0.9f,
            voiceStyle = VoiceStyle.entries.firstOrNull { it.code == p[Keys.VOICE_STYLE] }
                ?: VoiceStyle.NIGERIAN_CLASSIC,
            cardBackTheme = CardBackTheme.entries.firstOrNull { it.code == p[Keys.CARD_BACK] }
                ?: CardBackTheme.ROYAL_MAROON,
            tableTheme = TableTheme.entries.firstOrNull { it.code == p[Keys.TABLE_THEME] }
                ?: TableTheme.CLASSIC_EMERALD,
            cardFaceCream = p[Keys.CARD_FACE_CREAM] ?: true,
            houseRules = HouseRules(
                pickTwoDefendPickTwo = p[Keys.RULE_DEFEND_PICK_2] ?: true,
                pickThreeDefendPickThree = p[Keys.RULE_DEFEND_PICK_3] ?: true,
                allowStackingAcrossAttacks = p[Keys.RULE_STACK_CROSS] ?: false,
                penaltyRuleMode = com.example.game.PenaltyRuleMode.fromName(p[Keys.RULE_PENALTY_MODE]),
                specialCardsCanFinish = p[Keys.RULE_SPECIAL_FINISH] ?: true,
                starEightSuspendsTwo = p[Keys.RULE_STAR_8_TWO] ?: false,
                holdOnPlaysAgain = p[Keys.RULE_HOLD_ON_PLAY_AGAIN] ?: true,
                autoAnnouncements = p[Keys.RULE_AUTO_ANNOUNCE] ?: true,
                initialHandSize = (p[Keys.RULE_HAND_SIZE] ?: 5).coerceIn(4, 7)
            )
        )
    }

    suspend fun updateAudio(
        sfxEnabled: Boolean? = null,
        sfxVolume: Float? = null,
        musicEnabled: Boolean? = null,
        musicVolume: Float? = null,
        hapticsEnabled: Boolean? = null,
        voiceEnabled: Boolean? = null,
        voiceVolume: Float? = null,
        voiceStyle: VoiceStyle? = null
    ) {
        context.whotDataStore.edit { p ->
            sfxEnabled?.let { p[Keys.SFX_ENABLED] = it }
            sfxVolume?.let { p[Keys.SFX_VOLUME] = it.coerceIn(0f, 1f) }
            musicEnabled?.let { p[Keys.MUSIC_ENABLED] = it }
            musicVolume?.let { p[Keys.MUSIC_VOLUME] = it.coerceIn(0f, 1f) }
            hapticsEnabled?.let { p[Keys.HAPTICS_ENABLED] = it }
            voiceEnabled?.let { p[Keys.VOICE_ENABLED] = it }
            voiceVolume?.let { p[Keys.VOICE_VOLUME] = it.coerceIn(0f, 1f) }
            voiceStyle?.let { p[Keys.VOICE_STYLE] = it.code }
        }
    }

    suspend fun updateCardBack(theme: CardBackTheme) {
        context.whotDataStore.edit { it[Keys.CARD_BACK] = theme.code }
    }

    suspend fun updateTableTheme(theme: TableTheme) {
        context.whotDataStore.edit { it[Keys.TABLE_THEME] = theme.code }
    }

    suspend fun updateCardFaceCream(isCream: Boolean) {
        context.whotDataStore.edit { it[Keys.CARD_FACE_CREAM] = isCream }
    }

    suspend fun updateHouseRules(rules: HouseRules) {
        context.whotDataStore.edit { p ->
            p[Keys.RULE_DEFEND_PICK_2] = rules.pickTwoDefendPickTwo
            p[Keys.RULE_DEFEND_PICK_3] = rules.pickThreeDefendPickThree
            p[Keys.RULE_STACK_CROSS] = rules.allowStackingAcrossAttacks
            p[Keys.RULE_PENALTY_MODE] = rules.penaltyRuleMode.name
            p[Keys.RULE_SPECIAL_FINISH] = rules.specialCardsCanFinish
            p[Keys.RULE_STAR_8_TWO] = rules.starEightSuspendsTwo
            p[Keys.RULE_HOLD_ON_PLAY_AGAIN] = rules.holdOnPlaysAgain
            p[Keys.RULE_AUTO_ANNOUNCE] = rules.autoAnnouncements
            p[Keys.RULE_HAND_SIZE] = rules.initialHandSize.coerceIn(4, 7)
        }
    }
}
