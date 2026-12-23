package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerProfileEntity
import com.example.game.AiDifficulty
import com.example.game.HouseRules
import com.example.network.DiscoveredRoom
import com.example.network.LanConnectionState
import com.example.network.LobbyNotification
import com.example.ui.components.CopyrightWatermark
import com.example.ui.components.GoldLuxuryButton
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

@Composable
fun LocalMultiplayerScreen(
    profile: PlayerProfileEntity,
    houseRules: HouseRules,
    lanState: LanConnectionState,
    lobbyNotification: LobbyNotification?,
    onHostRoom: (
        roomName: String,
        maxPlayers: Int,
        isPublic: Boolean,
        password: String,
        aiDifficulty: AiDifficulty,
        rules: HouseRules
    ) -> Unit,
    onStartDiscovery: () -> Unit,
    onJoinRoom: (hostIp: String, password: String) -> Unit,
    onStartMatch: (fillWithAi: Boolean) -> Unit,
    onCancelLan: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Create, 1 = Join
    var roomName by remember { mutableStateOf("") }
    var roomNameError by remember { mutableStateOf(false) }
    var maxPlayers by remember { mutableIntStateOf(4) }
    var isPublicRoom by remember { mutableStateOf(true) }
    var roomPassword by remember { mutableStateOf("") }
    var aiDifficulty by remember { mutableStateOf(AiDifficulty.NORMAL) }
    var manualIp by remember { mutableStateOf("192.168.43.1") }
    var manualPassword by remember { mutableStateOf("") }
    var lockedRoomPrompt by remember { mutableStateOf<DiscoveredRoom?>(null) }
    var promptPassword by remember { mutableStateOf("") }

    val openHotspotSettings = {
        try {
            context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
            } catch (_: Exception) {}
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
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onCancelLan(); onBack() },
                        modifier = Modifier.testTag("lan_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrightGold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "LOCAL MULTIPLAYER",
                            fontFamily = CinzelFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = BrightGold
                        )
                        Text(
                            text = "2–5 Players • Wi-Fi Hotspot • Zero Internet Required",
                            color = SuccessJade,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Live Animated Lobby Notification Banner
                AnimatedVisibility(visible = lobbyNotification != null, enter = fadeIn(), exit = fadeOut()) {
                    lobbyNotification?.let { notif ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = RoyalMaroon.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, BrightGold)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = BrightGold, modifier = Modifier.size(18.dp))
                                Text(
                                    text = notif.message,
                                    color = WarmCream,
                                    fontFamily = OutfitFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Hotspot Quick Guide
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceEmerald.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, SuccessJade.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.WifiTethering, contentDescription = null, tint = SuccessJade)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Wi-Fi Hotspot Setup (No Internet Needed)",
                                color = WarmCream,
                                fontFamily = OutfitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Host enables Wi-Fi Hotspot (or everyone joins the same Wi-Fi). Friends tap Join Game to connect — profile photos & ranks sync automatically!",
                            color = WarmCream.copy(alpha = 0.8f),
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = openHotspotSettings,
                            border = BorderStroke(1.dp, SuccessJade),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("btn_open_hotspot_settings")
                        ) {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = SuccessJade, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Wi-Fi / Hotspot Settings", color = SuccessJade, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (lanState is LanConnectionState.Idle || lanState is LanConnectionState.Error || lanState is LanConnectionState.Discovering) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LanTabButton(
                            title = "CREATE ROOM",
                            icon = Icons.Default.AddCircle,
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0; onCancelLan() },
                            modifier = Modifier.weight(1f).testTag("tab_create_room")
                        )
                        LanTabButton(
                            title = "FIND NEARBY",
                            icon = Icons.Default.Search,
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1; onStartDiscovery() },
                            modifier = Modifier.weight(1f).testTag("tab_join_game")
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }

                when (lanState) {
                    is LanConnectionState.Hosting -> {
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
                                    Text(
                                        text = lanState.roomName,
                                        fontFamily = CinzelFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = BrightGold
                                    )
                                    Text(
                                        text = "Host: ${lanState.hostUsername.ifBlank { profile.nickname }}",
                                        color = WarmCream.copy(alpha = 0.78f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (lanState.isFull) SuccessJade.copy(alpha = 0.25f) else RoyalMaroon
                                    ) {
                                        Text(
                                            text = if (lanState.isFull) "ROOM FULL" else "${lanState.players.size}/${lanState.maxPlayers}",
                                            color = if (lanState.isFull) SuccessJade else BrightGold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ObsidianEmerald,
                                    border = BorderStroke(1.dp, SuccessJade.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "Host IP: ${lanState.hostIp} • Port 45455" +
                                            if (lanState.requiresPassword) " • 🔒 Locked" else "",
                                        color = SuccessJade,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                if (!lanState.isFull) {
                                    Text(
                                        text = "Waiting for ${lanState.remainingSlots} more ${if (lanState.remainingSlots == 1) "player" else "players"}...",
                                        color = BrightGold,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }

                                lanState.players.forEach { lp ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .background(SurfaceEmerald, RoundedCornerShape(12.dp))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PlayerAvatarView(
                                            avatarIndex = lp.avatarIndex,
                                            photoBase64 = lp.photoBase64,
                                            size = 38.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${lp.name}${if (lp.isHost) " (Host)" else ""}",
                                                color = WarmCream,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            RankBadgeView(tier = lp.rankTier, badgeSize = 14.dp, showLabel = true)
                                        }
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Connected",
                                            tint = if (lp.isConnected) SuccessJade else AlertRed,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                repeat(lanState.remainingSlots) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                            .border(1.dp, AntiqueGold.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AntiqueGold)
                                        Spacer(Modifier.width(10.dp))
                                        Text("Open seat — waiting for friend or AI", color = WarmCream.copy(alpha = 0.55f), fontSize = 12.sp)
                                    }
                                }

                                Spacer(Modifier.height(14.dp))
                                if (lanState.isFull) {
                                    GoldLuxuryButton(
                                        text = "START MATCH",
                                        icon = Icons.Default.PlayArrow,
                                        testTag = "btn_host_start_match",
                                        onClick = { onStartMatch(false) }
                                    )
                                } else {
                                    GoldLuxuryButton(
                                        text = "START WITH AI",
                                        subtitle = "Fill ${lanState.remainingSlots} open seat(s) with ${lanState.aiDifficulty.label} AI",
                                        icon = Icons.Default.SmartToy,
                                        testTag = "btn_host_start_with_ai",
                                        onClick = { onStartMatch(true) }
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onCancelLan,
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.7f))
                                ) {
                                    Text("Close Room", color = AlertRed, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    is LanConnectionState.JoinedLobby -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = DeepEmerald,
                            border = BorderStroke(1.5.dp, SuccessJade),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = lanState.roomName,
                                    fontFamily = CinzelFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = BrightGold,
                                    fontSize = 17.sp
                                )
                                Text(
                                    text = "Host: ${lanState.hostUsername.ifBlank { "Host" }}",
                                    color = WarmCream.copy(alpha = 0.8f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${lanState.players.size}/${lanState.maxPlayers} players • Waiting for host to start",
                                    color = SuccessJade,
                                    fontSize = 12.sp
                                )
                                Spacer(Modifier.height(12.dp))
                                lanState.players.forEach { lp ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .background(SurfaceEmerald, RoundedCornerShape(12.dp))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PlayerAvatarView(
                                            avatarIndex = lp.avatarIndex,
                                            photoBase64 = lp.photoBase64,
                                            size = 36.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "${lp.name}${if (lp.id == lanState.localPlayerId) " (You)" else ""}",
                                                color = WarmCream,
                                                fontWeight = FontWeight.Bold
                                            )
                                            RankBadgeView(tier = lp.rankTier, badgeSize = 13.dp, showLabel = true)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                CircularProgressIndicator(color = BrightGold, modifier = Modifier.size(26.dp))
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = onCancelLan,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Leave Lobby", color = AlertRed, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    is LanConnectionState.Connecting -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = DeepEmerald,
                            border = BorderStroke(1.dp, AntiqueGold),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = BrightGold)
                                Spacer(Modifier.height(12.dp))
                                Text("Connecting to ${lanState.hostIp}...", color = WarmCream, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    else -> {
                        if (lanState is LanConnectionState.Error) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = RoyalMaroon.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, AlertRed),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                            ) {
                                Text(lanState.message, color = WarmCream, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                            }
                        }

                        if (selectedTab == 0) {
                            // CREATE ROOM FORM (2–5 players, privacy, password, AI difficulty)
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SurfaceEmerald.copy(alpha = 0.9f),
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Room Name", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = roomName,
                                        onValueChange = {
                                            roomName = it.take(26)
                                            roomNameError = false
                                        },
                                        singleLine = true,
                                        isError = roomNameError,
                                        placeholder = { Text("e.g. Lagos Friday Table", color = WarmCream.copy(alpha = 0.45f)) },
                                        supportingText = if (roomNameError) {
                                            { Text("Please enter a room name", color = AlertRed, fontSize = 11.sp) }
                                        } else null,
                                        modifier = Modifier.fillMaxWidth().testTag("input_room_name"),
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
                                    Spacer(Modifier.height(12.dp))
                                    Text("Max Players (2–5)", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    Spacer(Modifier.height(10.dp))
                                    Text("AI Fill Difficulty", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AiDifficulty.entries.forEach { diff ->
                                            FilterChip(
                                                selected = aiDifficulty == diff,
                                                onClick = { aiDifficulty = diff },
                                                label = { Text(diff.label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = AntiqueGold,
                                                    selectedLabelColor = ObsidianEmerald
                                                )
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Broadcast Publicly on LAN", color = WarmCream, fontSize = 13.sp)
                                        Switch(
                                            checked = isPublicRoom,
                                            onCheckedChange = { isPublicRoom = it },
                                            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianEmerald, checkedTrackColor = AntiqueGold)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text("Optional Room Password", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Spacer(Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = roomPassword,
                                        onValueChange = { roomPassword = it.take(18) },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        placeholder = { Text("Leave blank for open room") },
                                        modifier = Modifier.fillMaxWidth().testTag("input_lan_password"),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BrightGold,
                                            unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                                            focusedTextColor = WarmCream,
                                            unfocusedTextColor = WarmCream
                                        )
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    GoldLuxuryButton(
                                        text = "CREATE ROOM",
                                        icon = Icons.Default.WifiTethering,
                                        testTag = "btn_create_lan_room",
                                        onClick = {
                                            val cleanName = roomName.trim()
                                            if (cleanName.isEmpty()) {
                                                roomNameError = true
                                            } else {
                                                onHostRoom(cleanName, maxPlayers, isPublicRoom, roomPassword, aiDifficulty, houseRules)
                                            }
                                        }
                                    )
                                }
                            }
                        } else {
                            // FIND NEARBY / JOIN GAME
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SurfaceEmerald.copy(alpha = 0.9f),
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Nearby Tables", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        IconButton(onClick = onStartDiscovery) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Refresh scan", tint = BrightGold)
                                        }
                                    }
                                    val rooms = (lanState as? LanConnectionState.Discovering)?.rooms.orEmpty()
                                    if (rooms.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 12.dp)
                                                .background(ObsidianEmerald.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                                .padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                CircularProgressIndicator(color = AntiqueGold, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.height(8.dp))
                                                Text(
                                                    text = "Scanning your Wi-Fi/Hotspot for hosts...",
                                                    color = WarmCream.copy(alpha = 0.75f),
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    } else {
                                        rooms.forEach { room ->
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        if (room.requiresPassword) {
                                                            promptPassword = ""
                                                            lockedRoomPrompt = room
                                                        } else {
                                                            onJoinRoom(room.hostIp, "")
                                                        }
                                                    },
                                                color = DeepEmerald,
                                                border = BorderStroke(1.dp, SuccessJade)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                            Text(room.roomName, color = WarmCream, fontWeight = FontWeight.Bold)
                                                            if (room.requiresPassword) {
                                                                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = BrightGold, modifier = Modifier.size(14.dp))
                                                            }
                                                        }
                                                        Text("Host: ${room.hostUsername.ifBlank { room.hostName }} • ${room.hostIp}", color = SuccessJade, fontSize = 11.sp)
                                                    }
                                                    Text("${room.playerCount}/${room.maxPlayers}", color = BrightGold, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Text("Or Join Directly by Host IP", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = manualIp,
                                        onValueChange = { manualIp = it.trim() },
                                        singleLine = true,
                                        placeholder = { Text("e.g. 192.168.43.1") },
                                        modifier = Modifier.fillMaxWidth().testTag("input_host_ip"),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BrightGold,
                                            unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                                            focusedTextColor = WarmCream,
                                            unfocusedTextColor = WarmCream
                                        )
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = manualPassword,
                                        onValueChange = { manualPassword = it },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        placeholder = { Text("Password (if required)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BrightGold,
                                            unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                                            focusedTextColor = WarmCream,
                                            unfocusedTextColor = WarmCream
                                        )
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    GoldLuxuryButton(
                                        text = "JOIN HOST IP",
                                        icon = Icons.Default.Wifi,
                                        testTag = "btn_join_host_ip",
                                        onClick = { onJoinRoom(manualIp, manualPassword) }
                                    )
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

    lockedRoomPrompt?.let { room ->
        AlertDialog(
            onDismissRequest = { lockedRoomPrompt = null },
            containerColor = DeepEmerald,
            title = { Text("Enter Password", color = BrightGold, fontFamily = CinzelFamily) },
            text = {
                Column {
                    Text("Room \"${room.roomName}\" is password protected.", color = WarmCream, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = promptPassword,
                        onValueChange = { promptPassword = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrightGold,
                            unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                            focusedTextColor = WarmCream,
                            unfocusedTextColor = WarmCream
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        lockedRoomPrompt = null
                        onJoinRoom(room.hostIp, promptPassword)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianEmerald)
                ) { Text("Join", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { lockedRoomPrompt = null }) { Text("Cancel", color = WarmCream) }
            }
        )
    }
}

@Composable
private fun LanTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AntiqueGold else SurfaceEmerald,
        border = BorderStroke(1.dp, if (selected) BrightGold else AntiqueGold.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) ObsidianEmerald else WarmCream, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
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
