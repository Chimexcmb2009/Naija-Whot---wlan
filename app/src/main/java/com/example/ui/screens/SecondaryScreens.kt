package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AchievementEntity
import com.example.data.AppPreferences
import com.example.data.CardBackTheme
import com.example.data.MatchHistoryEntity
import com.example.data.PlayerProfileEntity
import com.example.data.TableTheme
import com.example.game.AiDifficulty
import com.example.game.HouseRules
import com.example.game.WhotShape
import com.example.ui.components.GoldLuxuryButton
import com.example.ui.components.PlayerAvatarView
import com.example.ui.components.WhotCardBackView
import com.example.ui.components.WhotSuitCanvas
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.MaroonDark
import com.example.ui.theme.ObsidianEmerald
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.RoyalMaroon
import com.example.ui.theme.SapphireTable
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.SurfaceEmerald
import com.example.ui.theme.WarmCream

@Composable
private fun ScreenShell(title: String, subtitle: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepEmerald, ObsidianEmerald)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("screen_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrightGold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(
                            text = title,
                            fontFamily = CinzelFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = BrightGold
                        )
                        Text(text = subtitle, color = WarmCream.copy(alpha = 0.72f), fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                content()
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
fun CustomGameScreen(
    initialRules: HouseRules,
    onRulesChanged: (HouseRules) -> Unit,
    onStartCustom: (opponents: Int, difficulty: AiDifficulty, rules: HouseRules) -> Unit,
    onBack: () -> Unit
) {
    var opponents by remember { mutableIntStateOf(2) }
    var difficulty by remember { mutableStateOf(AiDifficulty.NORMAL) }
    var rules by remember { mutableStateOf(initialRules) }

    ScreenShell("CUSTOM GAME", "Configure AI & Nigerian House Rules", onBack) {
        Surface(shape = RoundedCornerShape(18.dp), color = SurfaceEmerald, border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("AI Opponents", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { n ->
                        FilterChip(
                            selected = opponents == n,
                            onClick = { opponents = n },
                            label = { Text("${n + 1} Players") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AntiqueGold, selectedLabelColor = ObsidianEmerald)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("AI Difficulty", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiDifficulty.entries.forEach { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = { difficulty = d },
                            label = { Text(d.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AntiqueGold, selectedLabelColor = ObsidianEmerald)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        HouseRulesEditorCard(rules = rules, onUpdate = { rules = it; onRulesChanged(it) })
        Spacer(Modifier.height(16.dp))
        GoldLuxuryButton(
            text = "START CUSTOM MATCH",
            icon = Icons.Default.PlayArrow,
            testTag = "btn_start_custom_game",
            onClick = { onStartCustom(opponents, difficulty, rules) }
        )
    }
}

@Composable
fun HouseRulesEditorCard(rules: HouseRules, onUpdate: (HouseRules) -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceEmerald,
        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("House Rules", fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, color = BrightGold, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            RuleToggle("Pick Two defends Pick Two", "Stack +2 attacks onto the next player", rules.pickTwoDefendPickTwo) {
                onUpdate(rules.copy(pickTwoDefendPickTwo = it))
            }
            RuleToggle("Pick Three defends Pick Three", "Stack +3 attacks onto the next player", rules.pickThreeDefendPickThree) {
                onUpdate(rules.copy(pickThreeDefendPickThree = it))
            }
            RuleToggle("Cross-stack Pick 2 & Pick 3", "Defend +2 with +3 and vice versa", rules.allowStackingAcrossAttacks) {
                onUpdate(rules.copy(allowStackingAcrossAttacks = it))
            }
            RuleToggle("Special cards can finish game", "Allow winning on 1, 2, 5, 8, 14, or 20", rules.specialCardsCanFinish) {
                onUpdate(rules.copy(specialCardsCanFinish = it))
            }
            RuleToggle("Star 8 suspends 2 players", "Double skip in 4-player tables", rules.starEightSuspendsTwo) {
                onUpdate(rules.copy(starEightSuspendsTwo = it))
            }
            RuleToggle("Hold On (1) plays again", "Off = skips next player instead", rules.holdOnPlaysAgain) {
                onUpdate(rules.copy(holdOnPlaysAgain = it))
            }
            RuleToggle("Auto announcements", "Off = manual Last Card / Check Up penalties!", rules.autoAnnouncements) {
                onUpdate(rules.copy(autoAnnouncements = it))
            }
            Spacer(Modifier.height(8.dp))
            Text("Starting Hand Size: ${rules.initialHandSize} cards", color = WarmCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(4, 5, 6, 7).forEach { c ->
                    FilterChip(
                        selected = rules.initialHandSize == c,
                        onClick = { onUpdate(rules.copy(initialHandSize = c)) },
                        label = { Text("$c") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AntiqueGold, selectedLabelColor = ObsidianEmerald)
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleToggle(title: String, desc: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = WarmCream, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(desc, color = WarmCream.copy(alpha = 0.65f), fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianEmerald, checkedTrackColor = AntiqueGold)
        )
    }
}

@Composable
fun OnlineMultiplayerScreen(
    onlineStatus: String?,
    onCheckOnline: () -> Unit,
    onGoLocalMultiplayer: () -> Unit,
    onBack: () -> Unit
) {
    ScreenShell("ONLINE ARENA", "Internet Matchmaking Architecture", onBack) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfaceEmerald,
            border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Public, contentDescription = null, tint = BrightGold, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(10.dp))
                Text(
                    "Cloud Servers Not Connected",
                    fontFamily = CinzelFamily,
                    fontWeight = FontWeight.Bold,
                    color = BrightGold,
                    fontSize = 18.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "The online matchmaking interface is architected and ready for cloud backend deployment. In this offline-first build, we never simulate fake online players.",
                    color = WarmCream.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                if (onlineStatus != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(shape = RoundedCornerShape(12.dp), color = RoyalMaroon.copy(alpha = 0.8f)) {
                        Text(onlineStatus, color = WarmCream, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                GoldLuxuryButton(
                    text = "PLAY LOCAL WI-FI HOTSPOT",
                    icon = Icons.Default.Wifi,
                    testTag = "btn_online_to_local",
                    onClick = onGoLocalMultiplayer
                )
                Spacer(Modifier.height(10.dp))
                FilterChip(
                    selected = false,
                    onClick = onCheckOnline,
                    label = { Text("Check Server Status") }
                )
            }
        }
    }
}

@Composable
fun HowToPlayScreen(onBack: () -> Unit) {
    ScreenShell("HOW TO PLAY", "Traditional Nigerian Whot Guide", onBack) {
        Surface(shape = RoundedCornerShape(18.dp), color = SurfaceEmerald, border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("The 5 Classic Suits", fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, color = BrightGold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    WhotShape.selectableShapes.forEach { shape ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier.size(46.dp).clip(CircleShape).background(WarmCream).border(1.dp, AntiqueGold, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                WhotSuitCanvas(shape = shape, modifier = Modifier.size(30.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(shape.displayName, color = WarmCream, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Match the top card's shape or number. Can't play? Tap the Market deck to draw. Stars count double points at the end of a round!", color = WarmCream.copy(alpha = 0.85f), fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        val specials = listOf(
            "1 — Hold On" to "Play again immediately (or skip next player under house rules).",
            "2 — Pick Two" to "Next player draws 2 cards unless they defend with another 2!",
            "5 — Pick Three" to "Next player draws 3 cards unless they defend with another 5!",
            "8 — Suspension" to "Next player loses their turn (Star 8 can skip 2 players).",
            "14 — General Market" to "Every other player draws 1 card while you play again!",
            "20 — Whot! (Wild)" to "Play on any card and demand the next active shape."
        )
        specials.forEach { (title, desc) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DeepEmerald,
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(title, color = BrightGold, fontFamily = OutfitFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(desc, color = WarmCream.copy(alpha = 0.82f), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun CustomizeScreen(
    profile: PlayerProfileEntity,
    preferences: AppPreferences,
    onSelectCardBack: (CardBackTheme) -> Unit,
    onSelectTable: (TableTheme) -> Unit,
    onToggleCreamFace: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val ownedBacks = remember(profile.unlockedCardBacks) { profile.unlockedCardBacks.split(",").toSet() }
    val ownedTables = remember(profile.unlockedTables) { profile.unlockedTables.split(",").toSet() }

    ScreenShell("CUSTOMIZE", "Coins Balance: ${profile.coins}", onBack) {
        Text("Card Back Designs", fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, color = BrightGold, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CardBackTheme.entries.forEach { theme ->
                val owned = ownedBacks.contains(theme.code) || theme.cost == 0
                val selected = preferences.cardBackTheme == theme
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) SurfaceEmerald else Color.Transparent)
                        .border(if (selected) 2.dp else 1.dp, if (selected) BrightGold else AntiqueGold.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        .clickable { onSelectCardBack(theme) }
                        .padding(6.dp)
                ) {
                    WhotCardBackView(theme = theme, width = 54.dp, height = 78.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(theme.label.split(" ").first(), color = WarmCream, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (selected) "Active" else if (owned) "Owned" else "${theme.cost}c",
                        color = if (selected) SuccessJade else BrightGold,
                        fontSize = 10.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Table Appearance", fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, color = BrightGold, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        TableTheme.entries.forEach { table ->
            val owned = ownedTables.contains(table.code) || table.cost == 0
            val selected = preferences.tableTheme == table
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTable(table) },
                color = when (table) {
                    TableTheme.CLASSIC_EMERALD -> DeepEmerald
                    TableTheme.MIDNIGHT_ONYX -> Color(0xFF141C19)
                    TableTheme.ROYAL_CRIMSON -> MaroonDark
                    TableTheme.SAPPHIRE_LOUNGE -> SapphireTable
                },
                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) BrightGold else AntiqueGold.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(table.label, color = WarmCream, fontFamily = OutfitFamily, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!owned) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = BrightGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${table.cost} coins", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        } else if (selected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessJade, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Equipped", color = SuccessJade, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        } else {
                            Text("Select", color = AntiqueGold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(shape = RoundedCornerShape(16.dp), color = SurfaceEmerald, modifier = Modifier.fillMaxWidth()) {
            RuleToggle("Classic Cream Card Faces", "Off = crisp ivory white cardstock", preferences.cardFaceCream, onToggleCreamFace)
        }
    }
}

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    onUpdateAudio: (sfx: Boolean?, sfxVol: Float?, music: Boolean?, musicVol: Float?, haptics: Boolean?) -> Unit,
    onUpdateHouseRules: (HouseRules) -> Unit,
    onBack: () -> Unit
) {
    ScreenShell("SETTINGS", "Audio, Haptics & Default House Rules", onBack) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfaceEmerald,
            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Sound & Feedback", fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, color = BrightGold, fontSize = 15.sp)
                RuleToggle("Sound Effects", "Card snaps, chimes, and victory fanfare", preferences.sfxEnabled) {
                    onUpdateAudio(it, null, null, null, null)
                }
                Text("SFX Volume: ${(preferences.sfxVolume * 100).toInt()}%", color = WarmCream, fontSize = 12.sp)
                Slider(
                    value = preferences.sfxVolume,
                    onValueChange = { onUpdateAudio(null, it, null, null, null) },
                    colors = SliderDefaults.colors(thumbColor = BrightGold, activeTrackColor = AntiqueGold)
                )
                RuleToggle("Ambient Music", "Optional lounge soundtrack toggle", preferences.musicEnabled) {
                    onUpdateAudio(null, null, it, null, null)
                }
                RuleToggle("Vibration / Haptics", "Tactile feedback on plays and attacks", preferences.hapticsEnabled) {
                    onUpdateAudio(null, null, null, null, it)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        HouseRulesEditorCard(rules = preferences.houseRules, onUpdate = onUpdateHouseRules)
    }
}

@Composable
fun ProfileScreen(
    profile: PlayerProfileEntity,
    achievements: List<AchievementEntity>,
    recentMatches: List<MatchHistoryEntity>,
    onSaveProfile: (nickname: String, avatarIndex: Int) -> Unit,
    onBack: () -> Unit
) {
    var nickname by remember(profile.nickname) { mutableStateOf(profile.nickname) }
    var selectedAvatar by remember(profile.avatarIndex) { mutableIntStateOf(profile.avatarIndex) }

    ScreenShell("PLAYER PROFILE", "Stats, Level, Trophies & History", onBack) {
        // Banner
        Box(modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(18.dp))) {
            Image(
                painter = painterResource(id = R.drawable.img_tournament_banner),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianEmerald.copy(alpha = 0.55f))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerAvatarView(avatarIndex = selectedAvatar, size = 64.dp, isActiveTurn = true)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(profile.nickname, fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, color = BrightGold, fontSize = 18.sp)
                    Text("Level ${profile.level} • ${profile.coins} Coins", color = WarmCream, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { profile.xpInLevel / 250f },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = BrightGold,
                        trackColor = ObsidianEmerald
                    )
                    Text("${profile.xpInLevel}/250 XP to Level ${profile.level + 1}", color = WarmCream.copy(alpha = 0.75f), fontSize = 10.sp)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Edit Profile
        Surface(shape = RoundedCornerShape(18.dp), color = SurfaceEmerald, border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Edit Nickname & Avatar", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it.take(18) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_nickname"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrightGold,
                        unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                        focusedTextColor = WarmCream,
                        unfocusedTextColor = WarmCream
                    )
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    (0..3).forEach { idx ->
                        PlayerAvatarView(
                            avatarIndex = idx,
                            size = 52.dp,
                            isActiveTurn = selectedAvatar == idx,
                            modifier = Modifier.clickable { selectedAvatar = idx }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                GoldLuxuryButton(
                    text = "SAVE PROFILE",
                    height = 48.dp,
                    testTag = "btn_save_profile",
                    onClick = { onSaveProfile(nickname, selectedAvatar) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Stats Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("GAMES", "${profile.totalGames}", Modifier.weight(1f))
            StatCard("WINS", "${profile.wins}", Modifier.weight(1f))
            StatCard("WIN %", "${profile.winRatePercent}%", Modifier.weight(1f))
            StatCard("BEST STREAK", "${profile.bestStreak}", Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))

        Text("Achievements", fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, color = BrightGold, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        achievements.forEach { ach ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (ach.unlocked) SurfaceEmerald else DeepEmerald,
                border = BorderStroke(1.dp, if (ach.unlocked) SuccessJade else AntiqueGold.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (ach.unlocked) Icons.Default.EmojiEvents else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (ach.unlocked) BrightGold else WarmCream.copy(alpha = 0.4f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ach.title, color = WarmCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(ach.description, color = WarmCream.copy(alpha = 0.65f), fontSize = 11.sp)
                    }
                    Text(
                        if (ach.unlocked) "UNLOCKED" else "+${ach.rewardCoins}c",
                        color = if (ach.unlocked) SuccessJade else BrightGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }

        if (recentMatches.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Recent Matches", fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, color = BrightGold, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            recentMatches.take(8).forEach { m ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .background(DeepEmerald, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${m.mode} vs ${m.opponentSummary}", color = WarmCream, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("+${m.xpEarned} XP • +${m.coinsEarned} coins", color = AntiqueGold, fontSize = 10.sp)
                    }
                    Text(
                        if (m.won) "WIN" else "LOSS",
                        color = if (m.won) SuccessJade else AlertRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = SurfaceEmerald,
        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = BrightGold, fontFamily = OutfitFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(label, color = WarmCream.copy(alpha = 0.68f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}
