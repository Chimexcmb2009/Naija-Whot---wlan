package com.example.ui.screens

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppPreferences
import com.example.data.CardBackTheme
import com.example.data.TableTheme
import com.example.game.AnnouncementType
import com.example.game.CardPlayEvent
import com.example.game.GameMode
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.PlayerState
import com.example.game.SpecialEffect
import com.example.game.WhotEngine
import com.example.game.WhotShape
import com.example.ui.components.GoldLuxuryButton
import com.example.ui.components.LockOrientationEffect
import com.example.ui.components.MiniatureCardBackFan
import com.example.ui.components.PlayerAvatarView
import com.example.ui.components.RankBadgeView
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
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SeatAnchor(
    val xFraction: Float, // 0f..1f
    val yFraction: Float, // 0f..1f
    val alignFansRight: Boolean = true
)

/**
 * Computes realistic multiplayer card-table seating around the edges/corners
 * for 2, 3, 4, or 5 players (always placing the local player at bottom center).
 */
private fun opponentSeatAnchors(opponentCount: Int): List<SeatAnchor> = when (opponentCount) {
    1 -> listOf(SeatAnchor(0.50f, 0.13f, alignFansRight = true))
    2 -> listOf(
        SeatAnchor(0.24f, 0.15f, alignFansRight = true),
        SeatAnchor(0.76f, 0.15f, alignFansRight = false)
    )
    3 -> listOf(
        SeatAnchor(0.13f, 0.44f, alignFansRight = true),   // Left side
        SeatAnchor(0.50f, 0.13f, alignFansRight = true),   // Top center
        SeatAnchor(0.87f, 0.44f, alignFansRight = false)   // Right side
    )
    else -> listOf(
        SeatAnchor(0.13f, 0.60f, alignFansRight = true),   // Bottom-left
        SeatAnchor(0.17f, 0.15f, alignFansRight = true),   // Top-left
        SeatAnchor(0.83f, 0.15f, alignFansRight = false),  // Top-right
        SeatAnchor(0.87f, 0.60f, alignFansRight = false)   // Bottom-right
    )
}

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
    LockOrientationEffect(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)

    var showExitConfirm by remember { mutableStateOf(false) }
    BackHandler { showExitConfirm = true }

    val localPlayer = state.players.firstOrNull { it.id == localPlayerId } ?: state.players.first()
    val opponents = state.players.filter { it.id != localPlayer.id }
    val anchors = remember(opponents.size) { opponentSeatAnchors(opponents.size) }
    val isMyTurn = state.phase == GamePhase.PLAYING && state.currentPlayer.id == localPlayer.id
    val needsWhotShape = state.phase == GamePhase.AWAITING_WHOT_SHAPE && state.pendingWhotPlayerId == localPlayer.id

    // --- Flying card animation state (350-650ms realistic arc) ---
    val flightProgress = remember { Animatable(1f) }
    var activeFlight by remember { mutableStateOf<CardPlayEvent?>(null) }
    var lastAnimSeq by remember { mutableLongStateOf(-1L) }

    LaunchedEffect(state.lastMoveEvent?.sequence) {
        val ev = state.lastMoveEvent ?: return@LaunchedEffect
        if (ev.sequence != lastAnimSeq && ev.sequence > 0L) {
            lastAnimSeq = ev.sequence
            activeFlight = ev
            flightProgress.snapTo(0f)
            flightProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
            activeFlight = null
        }
    }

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

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val tableW = constraints.maxWidth.toFloat()
            val tableH = constraints.maxHeight.toFloat()

            // --- TOP-LEFT CONTROLS ---
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = { showExitConfirm = true },
                    modifier = Modifier
                        .testTag("game_exit_btn")
                        .background(ObsidianEmerald.copy(alpha = 0.72f), CircleShape)
                        .border(1.dp, AntiqueGold.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Leave match",
                        tint = BrightGold
                    )
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .testTag("game_mute_btn")
                        .background(ObsidianEmerald.copy(alpha = 0.72f), CircleShape)
                        .border(1.dp, AntiqueGold.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        if (preferences.sfxEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Toggle sound",
                        tint = WarmCream
                    )
                }
            }

            // --- TOP-RIGHT ROUND & MODE PILL ---
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = ObsidianEmerald.copy(alpha = 0.76f),
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f))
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

            // --- DYNAMIC OPPONENT SEATS (NO CARD COUNT NUMBERS — ACTUAL MINIATURE CARD BACKS!) ---
            opponents.forEachIndexed { idx, opp ->
                val anchor = anchors[idx.coerceAtMost(anchors.lastIndex)]
                val isTurn = state.currentPlayer.id == opp.id && state.phase == GamePhase.PLAYING
                val seatModifier = Modifier.offset {
                    IntOffset(
                        x = (tableW * anchor.xFraction).roundToInt() - 190,
                        y = (tableH * anchor.yFraction).roundToInt() - 70
                    )
                }
                OpponentTableSeat(
                    player = opp,
                    cardBackTheme = preferences.cardBackTheme,
                    isCurrentTurn = isTurn,
                    fanOnRight = anchor.alignFansRight,
                    modifier = seatModifier
                )
            }

            // --- CENTER PLAYING ARENA (MARKET + DISCARD + ACTIVE SHAPE) ---
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-24).dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Event Banner floating cleanly above center pile
                    state.lastActionBanner?.let { banner ->
                        Surface(
                            modifier = Modifier.padding(bottom = 8.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = if (banner.isAlert || banner.effect == SpecialEffect.PICK_TWO || banner.effect == SpecialEffect.PICK_THREE) {
                                RoyalMaroon.copy(alpha = 0.94f)
                            } else {
                                ObsidianEmerald.copy(alpha = 0.88f)
                            },
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.78f))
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
                                    fontSize = 11.sp
                                )
                                if (banner.subtitle.isNotEmpty()) {
                                    Text(
                                        text = banner.subtitle,
                                        color = WarmCream,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // MARKET DECK
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(contentAlignment = Alignment.Center) {
                                if (state.marketCount > 2) {
                                    WhotCardBackView(
                                        theme = preferences.cardBackTheme,
                                        width = 66.dp,
                                        height = 96.dp,
                                        modifier = Modifier.offset(x = (-4).dp, y = 4.dp)
                                    )
                                }
                                if (state.marketCount > 1) {
                                    WhotCardBackView(
                                        theme = preferences.cardBackTheme,
                                        width = 66.dp,
                                        height = 96.dp,
                                        modifier = Modifier.offset(x = (-2).dp, y = 2.dp)
                                    )
                                }
                                WhotCardBackView(
                                    theme = preferences.cardBackTheme,
                                    width = 66.dp,
                                    height = 96.dp,
                                    badgeText = state.marketCount.toString(),
                                    modifier = Modifier
                                        .testTag("market_deck_button")
                                        .then(
                                            if (isMyTurn) Modifier.border(
                                                2.dp,
                                                if (state.pendingPickCount > 0) AlertRed else BrightGold.copy(alpha = 0.8f),
                                                RoundedCornerShape(10.dp)
                                            ) else Modifier
                                        ),
                                    onClick = { if (isMyTurn) onDrawMarket() }
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (state.pendingPickCount > 0 && isMyTurn) AlertRed else ObsidianEmerald.copy(alpha = 0.78f)
                            ) {
                                Text(
                                    text = if (state.pendingPickCount > 0 && isMyTurn) "PICK +${state.pendingPickCount}" else "MARKET",
                                    color = PureIvory,
                                    fontFamily = OutfitFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // DISCARD PILE
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp, 112.dp)) {
                            val stack = state.discardPile.takeLast(3)
                            stack.forEachIndexed { idx, card ->
                                val rot = when (idx) {
                                    0 -> if (stack.size > 1) -7f else 0f
                                    1 -> if (stack.size > 2) 5f else -2f
                                    else -> 0f
                                }
                                WhotCardView(
                                    card = card,
                                    width = 74.dp,
                                    height = 108.dp,
                                    useCreamFace = preferences.cardFaceCream,
                                    modifier = Modifier.rotate(rot)
                                )
                            }
                        }

                        // ACTIVE SHAPE INDICATOR
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianEmerald.copy(alpha = 0.8f),
                            border = BorderStroke(
                                1.5.dp,
                                if (isMyTurn) BrightGold else AntiqueGold.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.width(118.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    color = AntiqueGold,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Spacer(Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(WarmCream)
                                        .border(1.5.dp, AntiqueGold, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    WhotSuitCanvas(
                                        shape = state.activeShape,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = state.activeShape.displayName.uppercase(),
                                    color = WarmCream,
                                    fontFamily = OutfitFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (isMyTurn) "YOUR TURN!" else state.currentPlayer.name,
                                    color = if (isMyTurn) SuccessJade else WarmCream.copy(alpha = 0.7f),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Practice Coach Hint
                    if (state.mode == GameMode.PRACTICE && !state.practiceHint.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0A2E42).copy(alpha = 0.92f),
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
            }

            // --- BOTTOM CENTER: LOCAL PLAYER PROFILE + HAND ---
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .height(118.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Local Player Info Pill
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(104.dp).padding(bottom = 4.dp)
                ) {
                    Box {
                        PlayerAvatarView(
                            avatarIndex = localPlayer.avatarIndex,
                            photoBase64 = localPlayer.photoBase64,
                            photoUrl = localPlayer.photoUrl,
                            size = 42.dp,
                            isActiveTurn = isMyTurn
                        )
                        RankBadgeView(
                            tier = localPlayer.rankTier,
                            badgeSize = 18.dp,
                            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = localPlayer.name,
                        color = WarmCream,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${localPlayer.cardCount} cards",
                        color = BrightGold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    val annType = when {
                        localPlayer.cardCount == 1 && !localPlayer.announcedCheckUp -> AnnouncementType.CHECK_UP
                        localPlayer.cardCount == 2 && !localPlayer.announcedLastCard -> AnnouncementType.LAST_CARD
                        localPlayer.cardCount == 3 && !localPlayer.announcedSemiLast -> AnnouncementType.SEMI_LAST
                        else -> null
                    }
                    if (annType != null) {
                        Spacer(Modifier.height(2.dp))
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
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = BrightGold, modifier = Modifier.size(13.dp))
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

                // Local Player Hand
                LazyRow(
                    modifier = Modifier.weight(1f).height(114.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy((-8).dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom
                ) {
                    items(localPlayer.hand, key = { it.id }) { card ->
                        val playable = isMyTurn && WhotEngine.isCardPlayable(card, state)
                        WhotCardView(
                            card = card,
                            width = 68.dp,
                            height = 100.dp,
                            isPlayable = playable,
                            useCreamFace = preferences.cardFaceCream,
                            onClick = { onPlayCard(card.id) }
                        )
                    }
                }
            }

            // --- REALISTIC FLYING CARD MOVEMENT OVERLAY (ARC + ROTATION + BOUNCE) ---
            val flight = activeFlight
            if (flight != null && flightProgress.value < 1f) {
                val p = flightProgress.value
                val seatNorm: Pair<Float, Float> = if (flight.playerId == localPlayer.id) {
                    0.50f to 0.85f
                } else {
                    val oppIdx = opponents.indexOfFirst { it.id == flight.playerId }
                    if (oppIdx in anchors.indices) {
                        anchors[oppIdx].xFraction to anchors[oppIdx].yFraction
                    } else 0.50f to 0.14f
                }
                val startX = if (flight.isDraw) 0.40f else seatNorm.first
                val startY = if (flight.isDraw) 0.44f else seatNorm.second
                val endX = if (flight.isDraw) seatNorm.first else 0.50f
                val endY = if (flight.isDraw) seatNorm.second else 0.44f

                val curX = startX + (endX - startX) * p
                val arcLift = sin(p * Math.PI).toFloat() * 0.08f
                val curY = startY + (endY - startY) * p - arcLift
                val rotDeg = (1f - p) * -22f
                val scale = if (p > 0.82f) 1f + sin(((p - 0.82f) / 0.18f) * Math.PI).toFloat() * 0.14f else 0.92f + 0.12f * p

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (tableW * curX).roundToInt() - 60,
                                y = (tableH * curY).roundToInt() - 88
                            )
                        }
                        .graphicsLayer {
                            rotationZ = rotDeg
                            scaleX = scale
                            scaleY = scale
                            shadowElevation = 18f
                        }
                ) {
                    if (flight.isDraw) {
                        WhotCardBackView(
                            theme = preferences.cardBackTheme,
                            width = 62.dp,
                            height = 90.dp
                        )
                    } else {
                        WhotCardView(
                            card = flight.card,
                            width = 66.dp,
                            height = 96.dp,
                            useCreamFace = preferences.cardFaceCream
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
                    .background(ObsidianEmerald.copy(alpha = 0.80f)),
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
                    .background(ObsidianEmerald.copy(alpha = 0.86f)),
                contentAlignment = Alignment.Center
            ) {
                if (humanWon) VictoryConfettiOverlay()
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = DeepEmerald,
                    border = BorderStroke(2.dp, if (humanWon) BrightGold else AntiqueGold),
                    modifier = Modifier.width(430.dp).shadow(20.dp, RoundedCornerShape(24.dp))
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RankBadgeView(tier = p.rankTier, badgeSize = 16.dp)
                                    Text(
                                        text = "${p.name}${if (p.isEliminated) " (Out)" else ""}",
                                        color = if (p.id == state.winnerId) BrightGold else WarmCream,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                                Text(
                                    text = if (p.id == state.winnerId) "Winner!" else "${p.handPoints} pts",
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

/**
 * Opponent table seat featuring profile photo/avatar, rank badge, connection dot,
 * turn pulse animation, and ACTUAL MINIATURE CARD BACKS (zero card count numbers!).
 */
@Composable
private fun OpponentTableSeat(
    player: PlayerState,
    cardBackTheme: CardBackTheme,
    isCurrentTurn: Boolean,
    fanOnRight: Boolean,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "turn_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isCurrentTurn) 1.05f else 1f,
        animationSpec = infiniteRepeatable(tween(720, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse_scale"
    )

    Row(
        modifier = modifier.scale(pulseScale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!fanOnRight) {
            MiniatureCardBackFan(
                cardCount = player.cardCount,
                theme = cardBackTheme,
                compact = true
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isCurrentTurn) RoyalMaroon.copy(alpha = 0.90f) else ObsidianEmerald.copy(alpha = 0.78f),
            border = BorderStroke(
                width = if (isCurrentTurn) 2.dp else 1.dp,
                color = if (isCurrentTurn) BrightGold else AntiqueGold.copy(alpha = 0.45f)
            ),
            shadowElevation = if (isCurrentTurn) 10.dp else 3.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    PlayerAvatarView(
                        avatarIndex = player.avatarIndex,
                        photoBase64 = player.photoBase64,
                        photoUrl = player.photoUrl,
                        size = 34.dp,
                        isActiveTurn = isCurrentTurn
                    )
                    // Online connection status indicator
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (player.isConnected) SuccessJade else AlertRed)
                            .border(1.dp, ObsidianEmerald, CircleShape)
                    )
                    // Competitive rank badge
                    RankBadgeView(
                        tier = player.rankTier,
                        badgeSize = 15.dp,
                        modifier = Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 2.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.width(68.dp)) {
                    Text(
                        text = player.name,
                        color = WarmCream,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            player.cardCount == 1 -> "LAST!"
                            isCurrentTurn -> "Playing..."
                            !player.isConnected -> "Offline"
                            else -> player.rankTier.title
                        },
                        color = when {
                            player.cardCount == 1 -> AlertRed
                            isCurrentTurn -> BrightGold
                            !player.isConnected -> AlertRed
                            else -> player.rankTier.primaryColor
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (fanOnRight) {
            MiniatureCardBackFan(
                cardCount = player.cardCount,
                theme = cardBackTheme,
                compact = true
            )
        }
    }
}
