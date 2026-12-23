package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerProfileEntity
import com.example.network.NetworkStatus
import com.example.online.GoogleSignInButton
import com.example.online.OnlineProfile
import com.example.online.OnlineRoom
import com.example.ui.components.CopyrightWatermark
import com.example.ui.components.GoldLuxuryButton
import com.example.ui.components.NetworkQualityPill
import com.example.ui.components.PlayerAvatarView
import com.example.ui.components.RankBadgeView
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.ObsidianEmerald
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.RoyalMaroon
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.SurfaceEmerald
import com.example.ui.theme.WarmCream
import com.google.firebase.auth.FirebaseUser

@Composable
fun OnlineMultiplayerScreen(
    profile: PlayerProfileEntity,
    networkStatus: NetworkStatus,
    firebaseUser: FirebaseUser?,
    isBusy: Boolean,
    errorMessage: String?,
    openRooms: List<OnlineRoom>,
    activeRoom: OnlineRoom?,
    leaderboard: List<OnlineProfile>,
    leaderboardRegion: String,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onQuickMatch: (isRanked: Boolean) -> Unit,
    onCreateRoom: (name: String, maxPlayers: Int, isPublic: Boolean, isRanked: Boolean, password: String) -> Unit,
    onJoinByCode: (code: String, password: String) -> Unit,
    onJoinRoom: (room: OnlineRoom, password: String) -> Unit,
    onStartMatch: (fillWithAi: Boolean) -> Unit,
    onLeaveRoom: () -> Unit,
    onLeaderboardRegionChange: (String) -> Unit,
    onOpenLocalMultiplayer: () -> Unit,
    onAttachListeners: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0=Play, 1=Create, 2=Leaderboard
    var isRanked by remember { mutableStateOf(true) }
    var isPublic by remember { mutableStateOf(true) }
    var maxPlayers by remember { mutableIntStateOf(4) }
    var roomName by remember { mutableStateOf("") }
    var roomNameError by remember { mutableStateOf(false) }
    var roomPassword by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var joinPassword by remember { mutableStateOf("") }

    LaunchedEffect(firebaseUser?.uid, networkStatus.isOnline) {
        if (firebaseUser != null && networkStatus.isOnline) {
            onAttachListeners()
        }
    }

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
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("online_back_btn")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrightGold)
                        }
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "ONLINE ARENA",
                                fontFamily = CinzelFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = BrightGold
                            )
                            Text(
                                text = "Cloud Matchmaking & Leaderboards",
                                color = Color(0xFF90CAF9),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        NetworkQualityPill(status = networkStatus)
                        if (firebaseUser != null) {
                            IconButton(onClick = onSignOut) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = WarmCream.copy(alpha = 0.75f))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RoyalMaroon.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, AlertRed),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    ) {
                        Text(errorMessage, color = WarmCream, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                    }
                }

                // 1) OFFLINE GUARD
                if (!networkStatus.isOnline) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceEmerald.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.WifiOff, contentDescription = null, tint = AntiqueGold, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "You're Currently Offline",
                                fontFamily = CinzelFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = BrightGold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Connect to Wi-Fi or mobile data for Online Arena. All offline modes and Local Wi-Fi Hotspot remain ready anytime.",
                                color = WarmCream.copy(alpha = 0.8f),
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(16.dp))
                            GoldLuxuryButton(
                                text = "PLAY LOCAL MULTIPLAYER",
                                onClick = onOpenLocalMultiplayer,
                                testTag = "btn_offline_fallback_local"
                            )
                        }
                    }
                }
                // 2) GOOGLE SIGN-IN GATE
                else if (firebaseUser == null) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SurfaceEmerald.copy(alpha = 0.92f),
                        border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = Color(0xFF90CAF9), modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "SIGN IN TO PLAY ONLINE",
                                fontFamily = CinzelFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = BrightGold
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Sign in with Google to save your Elo rank, join global quick matches, create private rooms with friends, and climb the Nigeria leaderboard.",
                                color = WarmCream.copy(alpha = 0.82f),
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                            Spacer(Modifier.height(18.dp))
                            GoogleSignInButton(
                                isLoading = isBusy,
                                enabled = networkStatus.isOnline,
                                onClick = onSignIn,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                // 3) ACTIVE WAITING ROOM LOBBY
                else if (activeRoom != null && activeRoom.status == "WAITING") {
                    val isHost = activeRoom.hostId == firebaseUser.uid
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = DeepEmerald,
                        border = BorderStroke(1.5.dp, BrightGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(activeRoom.roomName, fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = BrightGold)
                                    Text(
                                        text = "Host: ${activeRoom.resolvedHostUsername}",
                                        color = WarmCream.copy(alpha = 0.8f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${if (activeRoom.isRanked) "Ranked" else "Casual"} • Code: ${activeRoom.roomCode}",
                                        color = SuccessJade,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val shareText = "Join my Naija Whot Unleashed table! Room Code: ${activeRoom.roomCode}"
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(send, "Share Room Code"))
                                    },
                                    modifier = Modifier.testTag("btn_share_room_code")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share room code", tint = BrightGold)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            activeRoom.playersData.forEach { p ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .background(SurfaceEmerald, RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PlayerAvatarView(
                                        avatarIndex = p.avatarIndex,
                                        photoBase64 = p.photoBase64,
                                        photoUrl = p.photoUrl,
                                        size = 38.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${p.name}${if (p.uid == firebaseUser.uid) " (You)" else ""}${if (p.isHost) " • Host" else ""}",
                                            color = WarmCream,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        RankBadgeView(tier = p.rankTier, badgeSize = 14.dp, showLabel = true)
                                    }
                                    Text("${p.eloRating} Elo", color = BrightGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (!activeRoom.isFull) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Waiting for ${activeRoom.remainingSlots} more player(s)...",
                                    color = WarmCream.copy(alpha = 0.7f),
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            if (isHost) {
                                GoldLuxuryButton(
                                    text = if (activeRoom.isFull) "START MATCH" else "START WITH AI",
                                    icon = if (activeRoom.isFull) Icons.Default.PlayArrow else Icons.Default.SmartToy,
                                    testTag = "btn_online_start_match",
                                    enabled = !isBusy,
                                    onClick = { onStartMatch(!activeRoom.isFull) }
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = BrightGold)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Waiting for host to start...", color = BrightGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onLeaveRoom,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.7f))
                            ) {
                                Text("Leave Room", color = AlertRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                // 4) MAIN ONLINE HUB (Quick Match, Create Room, Open Rooms, Leaderboard)
                else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OnlineTabChip("PLAY", tab == 0, { tab = 0 }, Modifier.weight(1f).testTag("online_tab_play"))
                        OnlineTabChip("CREATE", tab == 1, { tab = 1 }, Modifier.weight(1f).testTag("online_tab_create"))
                        OnlineTabChip("RANKS", tab == 2, { tab = 2 }, Modifier.weight(1f).testTag("online_tab_ranks"))
                    }
                    Spacer(Modifier.height(14.dp))

                    when (tab) {
                        0 -> {
                            // Quick Match + Join by Code + Open Rooms
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = SurfaceEmerald.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Bolt, contentDescription = null, tint = BrightGold)
                                            Text("Quick Match", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(if (isRanked) "Ranked" else "Casual", color = WarmCream, fontSize = 12.sp)
                                            Switch(
                                                checked = isRanked,
                                                onCheckedChange = { isRanked = it },
                                                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianEmerald, checkedTrackColor = AntiqueGold)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    GoldLuxuryButton(
                                        text = if (isBusy) "SEARCHING..." else "FIND MATCH",
                                        subtitle = if (isRanked) "Compete for Elo rating" else "Friendly unranked table",
                                        enabled = !isBusy,
                                        testTag = "btn_online_quick_match",
                                        onClick = { onQuickMatch(isRanked) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = SurfaceEmerald.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Join by Room Code", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = joinCode,
                                            onValueChange = { joinCode = it.uppercase().take(8) },
                                            singleLine = true,
                                            placeholder = { Text("CODE") },
                                            modifier = Modifier.weight(1f).testTag("input_online_code"),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = BrightGold,
                                                unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                                                focusedTextColor = WarmCream,
                                                unfocusedTextColor = WarmCream
                                            )
                                        )
                                        OutlinedTextField(
                                            value = joinPassword,
                                            onValueChange = { joinPassword = it },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            placeholder = { Text("Pass") },
                                            modifier = Modifier.weight(1f),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = BrightGold,
                                                unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                                                focusedTextColor = WarmCream,
                                                unfocusedTextColor = WarmCream
                                            )
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = { onJoinByCode(joinCode, joinPassword) },
                                        enabled = !isBusy && joinCode.length >= 4,
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianEmerald)
                                    ) {
                                        Text("JOIN CODE", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))

                            Text("Open Public Rooms (${openRooms.size})", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Spacer(Modifier.height(6.dp))
                            if (openRooms.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ObsidianEmerald.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "No open rooms yet. Tap Find Match or Create your own table!",
                                        color = WarmCream.copy(alpha = 0.7f),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                openRooms.forEach { room ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onJoinRoom(room, "") },
                                        color = DeepEmerald,
                                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    Text(room.roomName, color = WarmCream, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                    if (room.requiresPassword) {
                                                        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = BrightGold, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                                Text(
                                                    "Host: ${room.resolvedHostUsername} • ${if (room.isRanked) "Ranked" else "Casual"} • Code ${room.roomCode}",
                                                    color = SuccessJade,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Text("${room.playersData.size}/${room.maxPlayers}", color = BrightGold, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = SurfaceEmerald.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Room Name", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = roomName,
                                        onValueChange = {
                                            roomName = it.take(36)
                                            roomNameError = false
                                        },
                                        singleLine = true,
                                        isError = roomNameError,
                                        placeholder = { Text("e.g. Lagos Champions Room", color = WarmCream.copy(alpha = 0.45f)) },
                                        supportingText = if (roomNameError) {
                                            { Text("Please enter a room name", color = AlertRed, fontSize = 11.sp) }
                                        } else null,
                                        modifier = Modifier.fillMaxWidth().testTag("input_online_room_name"),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BrightGold,
                                            unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                                            focusedTextColor = WarmCream,
                                            unfocusedTextColor = WarmCream
                                        )
                                    )
                                    Text(
                                        text = "Host: ${profile.nickname}",
                                        color = WarmCream.copy(alpha = 0.65f),
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text("Max Players (2–5)", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(2, 3, 4, 5).forEach { count ->
                                            FilterChip(
                                                selected = maxPlayers == count,
                                                onClick = { maxPlayers = count },
                                                label = { Text("$count") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = AntiqueGold,
                                                    selectedLabelColor = ObsidianEmerald
                                                )
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Public Room", color = WarmCream, fontSize = 13.sp)
                                        Switch(
                                            checked = isPublic,
                                            onCheckedChange = { isPublic = it },
                                            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianEmerald, checkedTrackColor = AntiqueGold)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Ranked (Affects Elo)", color = WarmCream, fontSize = 13.sp)
                                        Switch(
                                            checked = isRanked,
                                            onCheckedChange = { isRanked = it },
                                            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianEmerald, checkedTrackColor = AntiqueGold)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = roomPassword,
                                        onValueChange = { roomPassword = it.take(18) },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        placeholder = { Text("Optional password") },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BrightGold,
                                            unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                                            focusedTextColor = WarmCream,
                                            unfocusedTextColor = WarmCream
                                        )
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    GoldLuxuryButton(
                                        text = "CREATE ONLINE ROOM",
                                        icon = Icons.Default.AddCircle,
                                        enabled = !isBusy,
                                        testTag = "btn_create_online_room",
                                        onClick = {
                                            val cleanName = roomName.trim()
                                            if (cleanName.isEmpty()) {
                                                roomNameError = true
                                            } else {
                                                onCreateRoom(cleanName, maxPlayers, isPublic, isRanked, roomPassword)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = leaderboardRegion == "GLOBAL",
                                    onClick = { onLeaderboardRegionChange("GLOBAL") },
                                    label = { Text("Global") },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AntiqueGold, selectedLabelColor = ObsidianEmerald)
                                )
                                FilterChip(
                                    selected = leaderboardRegion == "NG",
                                    onClick = { onLeaderboardRegionChange("NG") },
                                    label = { Text("Nigeria (NG)") },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AntiqueGold, selectedLabelColor = ObsidianEmerald)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            if (leaderboard.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ObsidianEmerald.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.Leaderboard, contentDescription = null, tint = AntiqueGold)
                                        Text("No ranked players recorded for this region yet.", color = WarmCream.copy(alpha = 0.75f), fontSize = 12.sp)
                                    }
                                }
                            } else {
                                leaderboard.forEachIndexed { idx, entry ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (entry.userId == firebaseUser.uid) RoyalMaroon.copy(alpha = 0.85f) else DeepEmerald,
                                        border = BorderStroke(1.dp, if (idx < 3) BrightGold else AntiqueGold.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "#${idx + 1}",
                                                color = BrightGold,
                                                fontFamily = CinzelFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                modifier = Modifier.width(34.dp)
                                            )
                                            PlayerAvatarView(
                                                avatarIndex = entry.avatarIndex,
                                                photoBase64 = entry.photoBase64,
                                                photoUrl = entry.photoUrl,
                                                size = 38.dp
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(entry.nickname, color = WarmCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    RankBadgeView(tier = entry.rankTier, badgeSize = 14.dp, showLabel = true)
                                                    Text("${entry.region} • ${entry.winRatePercent}% W", color = WarmCream.copy(alpha = 0.7f), fontSize = 10.sp)
                                                }
                                            }
                                            Text("${entry.eloRating}", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                CopyrightWatermark(modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun OnlineTabChip(title: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AntiqueGold else SurfaceEmerald,
        border = BorderStroke(1.dp, if (selected) BrightGold else AntiqueGold.copy(alpha = 0.35f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                title,
                color = if (selected) ObsidianEmerald else WarmCream,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}
