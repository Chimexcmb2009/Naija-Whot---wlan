package com.example.ui.screens

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppPreferences
import com.example.data.TableTheme
import com.example.game.AnnouncementType
import com.example.game.GameMode
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.PlayerState
import com.example.game.SpecialEffect
import com.example.game.WhotEngine
import com.example.game.WhotShape
import com.example.ui.components.GoldLuxuryButton
import com.example.ui.components.LockOrientationEffect
import com.example.ui.components.PlayerAvatarView
import com.example.ui.components.VictoryConfettiOverlay
import com.example.ui.components.WhotCardBackView
import com.example.ui.components.WhotCardView
import com.example.ui.components.WhotSuitCanvas
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.MaroonDark
import com.example.ui.theme.ObsidianEmerald
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PureIvory
import com.example.ui.theme.RoyalMaroon
import com.example.ui.theme.SapphireTable
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.WarmCream

@Composable
fun GameTableScreen(
    state: GameState,
    localPlayerId: String,
    preferences: AppPreferences,
    onPlayCard: (String) -> Unit,
    onChooseWhotShape: (WhotShape) -> Unit,
    onDrawMarket: () -> Unit,
    onAnnounce: (AnnouncementType) -> Unit,
    onToggleMute: () -> Unit,
    onRematch: () -> Unit,
    onExit: () -> Unit
) {
    // Automatically rotate to landscape when entering the game table!
    LockOrientationEffect(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)

    var showExitConfirm by remember { mutableStateOf(false) }
    BackHandler { showExitConfirm = true }

    val localPlayer = state.players.firstOrNull { it.id == localPlayerId } ?: state.players.first()
    val opponents = state.players.filter { it.id != localPlayer.id }
    val isMyTurn = state.phase == GamePhase.PLAYING && state.currentPlayer.id == localPlayer.id
    val needsWhotShape = state.phase == GamePhase.AWAITING_WHOT_SHAPE && state.pendingWhotPlayerId == localPlayer.id

    Box(modifier = Modifier.fillMaxSize().background(ObsidianEmerald)) {
        // Luxury Table Felt Background
        when (preferences.tableTheme) {
            TableTheme.CLASSIC_EMERALD -> {
                Image(
                    painter = painterResource(id = R.drawable.img_table_felt),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            TableTheme.MIDNIGHT_ONYX -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.radialGradient(listOf(Color(0xFF1F2A26), Color(0xFF060B09))))
                        .border(8.dp, AntiqueGold.copy(alpha = 0.45f))
                )
            }
            TableTheme.ROYAL_CRIMSON -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.radialGradient(listOf(RoyalMaroon, MaroonDark, Color(0xFF1A0409))))
                        .border(8.dp, AntiqueGold.copy(alpha = 0.6f))
                )
            }
            TableTheme.SAPPHIRE_LOUNGE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.radialGradient(listOf(Color(0xFF14426B), SapphireTable, Color(0xFF050F1A))))
                        .border(8.dp, AntiqueGold.copy(alpha = 0.55f))
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // --- TOP BAR: Controls + Opponents ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showExitConfirm = true },
                        modifier = Modifier
                            .testTag("game_exit_btn")
                            .background(ObsidianEmerald.copy(alpha = 0.65f), CircleShape)
                            .border(1.dp, AntiqueGold.copy(alpha = 0.4f), CircleShape)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Leave match",
                            tint = BrightGold
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .testTag("game_mute_btn")
                            .background(ObsidianEmerald.copy(alpha = 0.65f), CircleShape)
                            .border(1.dp, AntiqueGold.copy(alpha = 0.4f), CircleShape)
                    ) {
                        Icon(
                            if (preferences.sfxEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Toggle sound",
                            tint = WarmCream
                        )
                    }
                }

                // Opponent Seats
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                ) {
                    Spacer(Modifier.weight(1f))
                    opponents.forEach { opp ->
                        OpponentBadge(
                            player = opp,
                            isCurrentTurn = state.currentPlayer.id == opp.id && state.phase == GamePhase.PLAYING
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }

                // Round & Mode Pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianEmerald.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.mode.label.uppercase(),
                            color = BrightGold,
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Round ${state.roundNumber}",
                            color = WarmCream,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // --- CENTER: Gaming Table (Market + Active Card + Shape Call + Banner) ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    // MARKET DECK
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.marketCount > 2) {
                                WhotCardBackView(
                                    theme = preferences.cardBackTheme,
                                    width = 74.dp,
                                    height = 108.dp,
                                    modifier = Modifier.offset(x = (-4).dp, y = 4.dp)
                                )
                            }
                            if (state.marketCount > 1) {
                                WhotCardBackView(
                                    theme = preferences.cardBackTheme,
                                    width = 74.dp,
                                    height = 108.dp,
                                    modifier = Modifier.offset(x = (-2).dp, y = 2.dp)
                                )
                            }
                            WhotCardBackView(
                                theme = preferences.cardBackTheme,
                                width = 74.dp,
                                height = 108.dp,
                                badgeText = state.marketCount.toString(),
                                modifier = Modifier
                                    .testTag("market_deck_button")
                                    .then(
                                        if (isMyTurn) Modifier.border(
                                            2.dp,
                                            if (state.pendingPickCount > 0) AlertRed else BrightGold.copy(alpha = 0.7f),
                                            RoundedCornerShape(10.dp)
                                        ) else Modifier
                                    ),
                                onClick = { if (isMyTurn) onDrawMarket() }
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (state.pendingPickCount > 0 && isMyTurn) AlertRed else ObsidianEmerald.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = if (state.pendingPickCount > 0 && isMyTurn) "PICK +${state.pendingPickCount}" else "MARKET",
                                color = PureIvory,
                                fontFamily = OutfitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // DISCARD / PLAYED PILE
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(102.dp, 122.dp)) {
                            val stack = state.discardPile.takeLast(3)
                            stack.forEachIndexed { idx, card ->
                                val rot = when (idx) {
                                    0 -> if (stack.size > 1) -7f else 0f
                                    1 -> if (stack.size > 2) 5f else -2f
                                    else -> 0f
                                }
                                WhotCardView(
                                    card = card,
                                    width = 82.dp,
                                    height = 118.dp,
                                    useCreamFace = preferences.cardFaceCream,
                                    modifier = Modifier.rotate(rot)
                                )
                            }
                        }
                    }

                    // ACTIVE SHAPE & TURN STATUS PANEL
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianEmerald.copy(alpha = 0.78f),
                        border = BorderStroke(
                            1.5.dp,
                            if (isMyTurn) BrightGold else AntiqueGold.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.width(142.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "ACTIVE SHAPE",
                                color = AntiqueGold,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(WarmCream)
                                    .border(1.5.dp, AntiqueGold, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                WhotSuitCanvas(
                                    shape = state.activeShape,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = state.activeShape.displayName.uppercase(),
                                color = WarmCream,
                                fontFamily = OutfitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isMyTurn) "YOUR TURN!" else "${state.currentPlayer.name}'s turn",
                                color = if (isMyTurn) SuccessJade else WarmCream.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Event Banner (top-center of table)
                state.lastActionBanner?.let { banner ->
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 2.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (banner.isAlert || banner.effect == SpecialEffect.PICK_TWO || banner.effect == SpecialEffect.PICK_THREE) {
                            RoyalMaroon.copy(alpha = 0.92f)
                        } else {
                            ObsidianEmerald.copy(alpha = 0.86f)
                        },
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.75f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = banner.title,
                                color = BrightGold,
                                fontFamily = OutfitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            if (banner.subtitle.isNotEmpty()) {
                                Text(
                                    text = banner.subtitle,
                                    color = WarmCream,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Practice Mode Coach Hint
                if (state.mode == GameMode.PRACTICE && !state.practiceHint.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0A2E42).copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, Color(0xFF69D2E7).copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = BrightGold, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = state.practiceHint,
                                color = PureIvory,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // --- BOTTOM: Local Player Avatar + Hand + Action Chips ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Local Player Card Info
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(106.dp)
                        .padding(bottom = 4.dp)
                ) {
                    PlayerAvatarView(
                        avatarIndex = localPlayer.avatarIndex,
                        size = 44.dp,
                        isActiveTurn = isMyTurn
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = localPlayer.name,
                        color = WarmCream,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${localPlayer.cardCount} cards",
                        color = BrightGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))

                    // Announcement button when applicable (always visible for manual mode or 1-3 cards)
                    val annType = when {
                        localPlayer.cardCount == 1 && !localPlayer.announcedCheckUp -> AnnouncementType.CHECK_UP
                        localPlayer.cardCount == 2 && !localPlayer.announcedLastCard -> AnnouncementType.LAST_CARD
                        localPlayer.cardCount == 3 && !localPlayer.announcedSemiLast -> AnnouncementType.SEMI_LAST
                        else -> null
                    }
                    if (annType != null) {
                        Surface(
                            modifier = Modifier
                                .testTag("btn_announce")
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onAnnounce(annType) },
                            shape = RoundedCornerShape(10.dp),
                            color = RoyalMaroon,
                            border = BorderStroke(1.dp, BrightGold)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = BrightGold, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = when (annType) {
                                        AnnouncementType.SEMI_LAST -> "Semi!"
                                        AnnouncementType.LAST_CARD -> "Last!"
                                        AnnouncementType.CHECK_UP -> "Check!"
                                    },
                                    color = PureIvory,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Horizontally Scrollable Player Hand
                LazyRow(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy((-8).dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom
                ) {
                    items(localPlayer.hand, key = { it.id }) { card ->
                        val playable = isMyTurn && WhotEngine.isCardPlayable(card, state)
                        WhotCardView(
                            card = card,
                            width = 72.dp,
                            height = 106.dp,
                            isPlayable = playable,
                            useCreamFace = preferences.cardFaceCream,
                            onClick = { onPlayCard(card.id) }
                        )
                    }
                }
            }
        }

        // --- WHOT 20 SHAPE PICKER OVERLAY ---
        AnimatedVisibility(
            visible = needsWhotShape,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianEmerald.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = DeepEmerald,
                    border = BorderStroke(2.dp, BrightGold),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "CHOOSE NEXT SHAPE",
                            fontFamily = CinzelFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = BrightGold
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            WhotShape.selectableShapes.forEach { shape ->
                                Surface(
                                    modifier = Modifier
                                        .testTag("whot_pick_${shape.name.lowercase()}")
                                        .size(72.dp, 82.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onChooseWhotShape(shape) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = WarmCream,
                                    border = BorderStroke(2.dp, AntiqueGold)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        WhotSuitCanvas(shape = shape, modifier = Modifier.size(40.dp))
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = shape.displayName,
                                            color = RoyalMaroon,
                                            fontFamily = OutfitFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- ROUND OVER / VICTORY CELEBRATION ---
        AnimatedVisibility(
            visible = state.phase == GamePhase.ROUND_OVER,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut()
        ) {
            val humanWon = state.winnerId == localPlayer.id
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianEmerald.copy(alpha = 0.84f)),
                contentAlignment = Alignment.Center
            ) {
                if (humanWon) {
                    VictoryConfettiOverlay()
                }
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = DeepEmerald,
                    border = BorderStroke(2.dp, if (humanWon) BrightGold else AntiqueGold),
                    modifier = Modifier.width(420.dp).shadow(20.dp, RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = if (humanWon) BrightGold else WarmCream.copy(alpha = 0.6f),
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when {
                                state.tournamentChampionId == localPlayer.id -> "TOURNAMENT CHAMPION!"
                                humanWon -> "CHECK UP! YOU WIN!"
                                else -> "${state.winner?.name ?: "Opponent"} Wins!"
                            },
                            fontFamily = CinzelFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = BrightGold,
                            textAlign = TextAlign.Center
                        )
                        if (state.isTournamentElimination && state.eliminatedPlayerName != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${state.eliminatedPlayerName} eliminated from tournament",
                                color = AlertRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        state.players.sortedBy { it.handPoints }.forEach { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .background(ObsidianEmerald.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${p.name}${if (p.isEliminated) " (Out)" else ""}",
                                    color = if (p.id == state.winnerId) BrightGold else WarmCream,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "${p.cardCount} cards • ${p.handPoints} pts",
                                    color = WarmCream.copy(alpha = 0.8f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onExit,
                                colors = ButtonDefaults.buttonColors(containerColor = MaroonDark),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("HOME", color = WarmCream, fontWeight = FontWeight.Bold)
                            }
                            GoldLuxuryButton(
                                text = if (state.mode == GameMode.TOURNAMENT && state.tournamentChampionId == null) "NEXT ROUND" else "PLAY AGAIN",
                                icon = Icons.Default.Refresh,
                                height = 48.dp,
                                testTag = "btn_rematch",
                                onClick = onRematch,
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = DeepEmerald,
            title = { Text("Leave Match?", color = BrightGold, fontFamily = CinzelFamily) },
            text = { Text("Your current round progress will be lost.", color = WarmCream) },
            confirmButton = {
                TextButton(onClick = { showExitConfirm = false; onExit() }) {
                    Text("LEAVE", color = AlertRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("STAY", color = BrightGold)
                }
            }
        )
    }
}

@Composable
private fun OpponentBadge(player: PlayerState, isCurrentTurn: Boolean) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrentTurn) RoyalMaroon.copy(alpha = 0.88f) else ObsidianEmerald.copy(alpha = 0.72f),
        border = BorderStroke(
            width = if (isCurrentTurn) 2.dp else 1.dp,
            color = if (isCurrentTurn) BrightGold else AntiqueGold.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                PlayerAvatarView(
                    avatarIndex = player.avatarIndex,
                    size = 34.dp,
                    isActiveTurn = isCurrentTurn
                )
                // Connection status dot
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (player.isConnected) SuccessJade else AlertRed)
                        .border(1.dp, ObsidianEmerald, CircleShape)
                )
            }
            Spacer(Modifier.width(6.dp))
            Column {
                Text(
                    text = player.name,
                    color = WarmCream,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (player.cardCount == 1) "LAST CARD!" else "${player.cardCount} cards",
                    color = if (player.cardCount == 1) AlertRed else BrightGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
