package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerProfileEntity
import com.example.game.HouseRules
import com.example.network.LanConnectionState
import com.example.ui.components.GoldLuxuryButton
import com.example.ui.components.PlayerAvatarView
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
    onHostRoom: (roomName: String, maxPlayers: Int, rules: HouseRules) -> Unit,
    onStartDiscovery: () -> Unit,
    onJoinRoom: (hostIp: String) -> Unit,
    onStartMatch: (fillWithAi: Boolean) -> Unit,
    onCancelLan: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Create, 1 = Join
    var roomName by remember { mutableStateOf("${profile.nickname}'s Table") }
    var maxPlayers by remember { mutableIntStateOf(4) }
    var fillWithAi by remember { mutableStateOf(true) }
    var manualIp by remember { mutableStateOf("192.168.43.1") }

    val openHotspotSettings = {
        try {
            val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                })
            } catch (_: Exception) {
            }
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
                            text = "Wi-Fi Hotspot & Local LAN • Zero Internet Required",
                            color = SuccessJade,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Hotspot Setup Guide Card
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
                                text = "How Wi-Fi Hotspot Mode Works",
                                color = WarmCream,
                                fontFamily = OutfitFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "1. Host turns on Android Wi-Fi Hotspot (or joins same Wi-Fi).\n2. Friends connect their phones to Host's hotspot.\n3. Host taps Create Room. Friends tap Join Local Game.",
                            color = WarmCream.copy(alpha = 0.8f),
                            fontSize = 12.sp,
                            lineHeight = 18.sp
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
                            Text("Open Phone Wi-Fi / Hotspot Settings", color = SuccessJade, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Mode Switch Tabs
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
                            title = "JOIN GAME",
                            icon = Icons.Default.Search,
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1; onStartDiscovery() },
                            modifier = Modifier.weight(1f).testTag("tab_join_game")
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }

                // Dynamic State Body
                when (lanState) {
                    is LanConnectionState.Hosting -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = DeepEmerald,
                            border = BorderStroke(1.5.dp, BrightGold),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "HOSTING: ${lanState.roomName}",
                                    fontFamily = CinzelFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = BrightGold
                                )
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ObsidianEmerald,
                                    border = BorderStroke(1.dp, SuccessJade.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "Host IP: ${lanState.hostIp}  •  Port: 45455",
                                        color = SuccessJade,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Connected Players (${lanState.players.size}/${lanState.maxPlayers})",
                                    color = WarmCream,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                lanState.players.forEach { lp ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .background(SurfaceEmerald, RoundedCornerShape(12.dp))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PlayerAvatarView(avatarIndex = lp.avatarIndex, size = 36.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "${lp.name}${if (lp.isHost) " (Host)" else ""}",
                                            color = WarmCream,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Connected",
                                            tint = if (lp.isConnected) SuccessJade else AlertRed,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Fill empty seats with AI", color = WarmCream, fontSize = 13.sp)
                                    Switch(
                                        checked = fillWithAi,
                                        onCheckedChange = { fillWithAi = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianEmerald, checkedTrackColor = AntiqueGold)
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                GoldLuxuryButton(
                                    text = "START MATCH",
                                    icon = Icons.Default.PlayArrow,
                                    testTag = "btn_host_start_match",
                                    onClick = { onStartMatch(fillWithAi) }
                                )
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
                                    text = "JOINED: ${lanState.roomName}",
                                    fontFamily = CinzelFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = BrightGold,
                                    fontSize = 17.sp
                                )
                                Text(
                                    text = "Connected to ${lanState.hostIp} • Waiting for Host to start...",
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
                                        PlayerAvatarView(avatarIndex = lp.avatarIndex, size = 34.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "${lp.name}${if (lp.id == lanState.localPlayerId) " (You)" else ""}",
                                            color = WarmCream,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                CircularProgressIndicator(color = BrightGold, modifier = Modifier.size(28.dp))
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
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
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
                                Text(
                                    text = lanState.message,
                                    color = WarmCream,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (selectedTab == 0) {
                            // CREATE ROOM FORM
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
                                        onValueChange = { roomName = it.take(26) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("input_room_name"),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BrightGold,
                                            unfocusedBorderColor = AntiqueGold.copy(alpha = 0.5f),
                                            focusedTextColor = WarmCream,
                                            unfocusedTextColor = WarmCream
                                        )
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text("Number of Players", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(2, 3, 4).forEach { count ->
                                            FilterChip(
                                                selected = maxPlayers == count,
                                                onClick = { maxPlayers = count },
                                                label = { Text("$count Players") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = AntiqueGold,
                                                    selectedLabelColor = ObsidianEmerald
                                                )
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    GoldLuxuryButton(
                                        text = "CREATE ROOM",
                                        icon = Icons.Default.WifiTethering,
                                        testTag = "btn_create_lan_room",
                                        onClick = { onHostRoom(roomName, maxPlayers, houseRules) }
                                    )
                                }
                            }
                        } else {
                            // JOIN GAME VIEW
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
                                        Text("Nearby Rooms (Auto-Scan)", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        IconButton(onClick = onStartDiscovery) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Refresh scan", tint = BrightGold)
                                        }
                                    }
                                    val rooms = (lanState as? LanConnectionState.Discovering)?.rooms.orEmpty()
                                    if (rooms.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 14.dp)
                                                .background(ObsidianEmerald.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                                .padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                CircularProgressIndicator(color = AntiqueGold, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.height(8.dp))
                                                Text(
                                                    text = "Listening for local hosts on your Wi-Fi/Hotspot...",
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
                                                    .clickable { onJoinRoom(room.hostIp) },
                                                color = DeepEmerald,
                                                border = BorderStroke(1.dp, SuccessJade)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column {
                                                        Text(room.roomName, color = WarmCream, fontWeight = FontWeight.Bold)
                                                        Text("${room.hostName} • ${room.hostIp}", color = SuccessJade, fontSize = 11.sp)
                                                    }
                                                    Text(
                                                        "${room.playerCount}/${room.maxPlayers}",
                                                        color = BrightGold,
                                                        fontWeight = FontWeight.Bold
                                                    )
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
                                    Spacer(Modifier.height(12.dp))
                                    GoldLuxuryButton(
                                        text = "JOIN HOST IP",
                                        icon = Icons.Default.Wifi,
                                        testTag = "btn_join_host_ip",
                                        onClick = { onJoinRoom(manualIp) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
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
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) ObsidianEmerald else WarmCream,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                title,
                color = if (selected) ObsidianEmerald else WarmCream,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}
