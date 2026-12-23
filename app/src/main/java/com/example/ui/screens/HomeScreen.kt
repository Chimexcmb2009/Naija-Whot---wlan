package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PlayerProfileEntity
import com.example.game.WhotShape
import com.example.network.NetworkStatus
import com.example.ui.components.CopyrightWatermark
import com.example.ui.components.EmeraldMenuTile
import com.example.ui.components.GoldLuxuryButton
import com.example.ui.components.NetworkQualityPill
import com.example.ui.components.PlayerAvatarView
import com.example.ui.components.RankBadgeView
import com.example.ui.components.WhotSuitCanvas
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.ObsidianEmerald
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.RoyalMaroon
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.WarmCream

@Composable
fun HomeScreen(
    profile: PlayerProfileEntity,
    networkStatus: NetworkStatus,
    onPlayNow: () -> Unit,
    onLocalMultiplayer: () -> Unit,
    onOnlineMultiplayer: () -> Unit,
    onTournament: () -> Unit,
    onPractice: () -> Unit,
    onCustomGame: () -> Unit,
    onHowToPlay: () -> Unit,
    onCustomize: () -> Unit,
    onSettings: () -> Unit,
    onProfile: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "logo_pulse")
    val glowScale by pulse.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow_scale"
    )

    Box(modifier = Modifier.fillMaxSize().background(ObsidianEmerald)) {
        Image(
            painter = painterResource(id = R.drawable.img_home_bg),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianEmerald.copy(alpha = 0.55f),
                            ObsidianEmerald.copy(alpha = 0.25f),
                            ObsidianEmerald.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Player Bar + Network Quality Indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        modifier = Modifier
                            .testTag("home_profile_chip")
                            .clip(RoundedCornerShape(28.dp))
                            .clickable(onClick = onProfile),
                        shape = RoundedCornerShape(28.dp),
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f)),
                        color = DeepEmerald.copy(alpha = 0.90f)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerAvatarView(
                                avatarIndex = profile.avatarIndex,
                                photoBase64 = profile.customPhotoBase64,
                                photoUrl = profile.customPhotoUrl,
                                size = 38.dp
                            )
                            Spacer(Modifier.width(9.dp))
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = profile.nickname,
                                        color = WarmCream,
                                        fontFamily = OutfitFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    RankBadgeView(tier = profile.rankTier, badgeSize = 15.dp)
                                }
                                Text(
                                    text = "${profile.rankTier.title} • ${profile.eloRating} Elo",
                                    color = BrightGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NetworkQualityPill(status = networkStatus)
                        IconButton(
                            onClick = onSettings,
                            modifier = Modifier
                                .testTag("home_settings_icon")
                                .background(DeepEmerald.copy(alpha = 0.82f), CircleShape)
                                .border(1.dp, AntiqueGold.copy(alpha = 0.4f), CircleShape)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = BrightGold)
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Original Emblem & Title Crest
                Box(
                    modifier = Modifier
                        .scale(glowScale)
                        .size(80.dp)
                        .shadow(16.dp, CircleShape, ambientColor = AntiqueGold, spotColor = AntiqueGold)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(RoyalMaroon, DeepEmerald)))
                        .border(2.5.dp, BrightGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    WhotSuitCanvas(shape = WhotShape.WHOT, modifier = Modifier.size(62.dp))
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "NAIJA WHOT",
                    fontFamily = CinzelFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    letterSpacing = 3.sp,
                    color = BrightGold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "— UNLEASHED —",
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 6.sp,
                    color = WarmCream,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "THE CLASSIC GAME. THE ULTIMATE EXPERIENCE.",
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    color = AntiqueGold.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))

                // Primary Hero CTA
                GoldLuxuryButton(
                    text = "PLAY NOW",
                    subtitle = "Quick Match vs Smart AI (Up to 5 Players)",
                    icon = Icons.Default.PlayArrow,
                    height = 60.dp,
                    testTag = "btn_play_now",
                    onClick = onPlayNow
                )

                Spacer(Modifier.height(12.dp))

                // Both Coexisting Multiplayer Options Featured Clearly
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EmeraldMenuTile(
                        title = "LOCAL MULTIPLAYER",
                        subtitle = "Wi-Fi Hotspot • 2–5",
                        icon = Icons.Default.Wifi,
                        accentColor = SuccessJade,
                        testTag = "btn_local_multiplayer",
                        onClick = onLocalMultiplayer,
                        modifier = Modifier.weight(1f)
                    )
                    EmeraldMenuTile(
                        title = "ONLINE MULTIPLAYER",
                        subtitle = if (networkStatus.isOnline) "Ranked & Private" else "Internet Needed",
                        icon = Icons.Default.Public,
                        accentColor = Color(0xFF90CAF9),
                        testTag = "btn_online_multiplayer",
                        onClick = onOnlineMultiplayer,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                // 2-Column Mode Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EmeraldMenuTile(
                        title = "TOURNAMENT",
                        subtitle = "4-Player Cup",
                        icon = Icons.Default.EmojiEvents,
                        accentColor = BrightGold,
                        testTag = "btn_tournament",
                        onClick = onTournament,
                        modifier = Modifier.weight(1f)
                    )
                    EmeraldMenuTile(
                        title = "PRACTICE",
                        subtitle = "Coach Hints",
                        icon = Icons.Default.School,
                        accentColor = Color(0xFF69D2E7),
                        testTag = "btn_practice",
                        onClick = onPractice,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EmeraldMenuTile(
                        title = "CUSTOM GAME",
                        subtitle = "2–5 Players & Rules",
                        icon = Icons.Default.Tune,
                        accentColor = AntiqueGold,
                        testTag = "btn_custom_game",
                        onClick = onCustomGame,
                        modifier = Modifier.weight(1f)
                    )
                    EmeraldMenuTile(
                        title = "CUSTOMIZE",
                        subtitle = "Cards & Tables",
                        icon = Icons.Default.Palette,
                        accentColor = Color(0xFFF48FB1),
                        testTag = "btn_customize",
                        onClick = onCustomize,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EmeraldMenuTile(
                        title = "PROFILE & RANK",
                        subtitle = "${profile.coins} Coins • Stats",
                        icon = Icons.Default.Person,
                        accentColor = BrightGold,
                        testTag = "btn_profile",
                        onClick = onProfile,
                        modifier = Modifier.weight(1f)
                    )
                    EmeraldMenuTile(
                        title = "HOW TO PLAY",
                        subtitle = "Rules & Cards",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        accentColor = WarmCream,
                        testTag = "btn_how_to_play",
                        onClick = onHowToPlay,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(14.dp))
                CopyrightWatermark()
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
