package com.example.ui.screens

import android.Manifest
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AchievementEntity
import com.example.data.MatchHistoryEntity
import com.example.data.PlayerProfileEntity
import com.example.data.ProfilePhotoManager
import com.example.game.RankTier
import com.example.ui.PhotoSyncStatus
import com.example.ui.components.GoldLuxuryButton
import com.example.ui.components.PhotoCropDialog
import com.example.ui.components.PlayerAvatarView
import com.example.ui.components.RankBadgeView
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.ObsidianEmerald
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.SurfaceEmerald
import com.example.ui.theme.WarmCream

@Composable
fun ProfileScreen(
    profile: PlayerProfileEntity,
    achievements: List<AchievementEntity>,
    recentMatches: List<MatchHistoryEntity>,
    photoSyncStatus: PhotoSyncStatus = PhotoSyncStatus.NONE,
    onRetryPhotoSync: () -> Unit = {},
    onSaveProfile: (nickname: String, avatarIndex: Int, regionCode: String?) -> Unit,
    onSavePhoto: (Bitmap) -> Unit,
    onRemovePhoto: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var nickname by remember(profile.nickname) { mutableStateOf(profile.nickname) }
    var selectedAvatar by remember(profile.avatarIndex) { mutableIntStateOf(profile.avatarIndex) }
    var selectedRegion by remember(profile.regionCode) { mutableStateOf(profile.regionCode) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = ProfilePhotoManager.decodeUriToBitmap(context, uri)
            if (bmp != null) {
                pendingCropBitmap = bmp
            } else {
                Toast.makeText(context, "Could not load selected image.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Camera capture preview (runtime CAMERA permission gated)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            pendingCropBitmap = bitmap
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraLauncher.launch(null)
        } else {
            Toast.makeText(context, "Camera permission is needed to take a profile photo.", Toast.LENGTH_SHORT).show()
        }
    }

    val currentTier = profile.rankTier
    val nextTier = RankTier.entries.firstOrNull { it.level == currentTier.level + 1 }
    val tierProgress = if (nextTier != null) {
        ((profile.eloRating - currentTier.minElo).toFloat() / (nextTier.minElo - currentTier.minElo).coerceAtLeast(1))
            .coerceIn(0f, 1f)
    } else 1f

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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrightGold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "PLAYER PROFILE",
                            fontFamily = CinzelFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = BrightGold
                        )
                        Text(
                            text = "Photo, Competitive Rank, Trophies & History",
                            color = WarmCream.copy(alpha = 0.72f),
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Hero Banner with Rank Badge & Photo
                Box(modifier = Modifier.fillMaxWidth().height(126.dp).clip(RoundedCornerShape(18.dp))) {
                    Image(
                        painter = painterResource(id = R.drawable.img_tournament_banner),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianEmerald.copy(alpha = 0.62f))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerAvatarView(
                            avatarIndex = selectedAvatar,
                            photoBase64 = profile.customPhotoBase64,
                            photoUrl = profile.customPhotoUrl,
                            size = 68.dp,
                            isActiveTurn = true
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.nickname,
                                fontFamily = CinzelFamily,
                                fontWeight = FontWeight.Bold,
                                color = BrightGold,
                                fontSize = 18.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RankBadgeView(tier = currentTier, badgeSize = 18.dp, showLabel = true)
                                Text(
                                    text = "• ${profile.eloRating} Elo • ${profile.regionCode}",
                                    color = WarmCream,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { tierProgress },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                color = currentTier.primaryColor,
                                trackColor = ObsidianEmerald
                            )
                            Text(
                                text = if (nextTier != null) "${nextTier.minElo - profile.eloRating} Elo to ${nextTier.title}" else "Maximum Rank Achieved!",
                                color = WarmCream.copy(alpha = 0.78f),
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Custom Profile Photo Controls
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceEmerald,
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Profile Photo", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            "Saved offline on this device. Syncs over Local Wi-Fi and via Cloudinary when online.",
                            color = WarmCream.copy(alpha = 0.68f),
                            fontSize = 11.sp
                        )
                        if (photoSyncStatus != PhotoSyncStatus.NONE) {
                            Spacer(Modifier.height(6.dp))
                            val statusColor = when (photoSyncStatus) {
                                PhotoSyncStatus.SYNCED_ONLINE -> SuccessJade
                                PhotoSyncStatus.UPLOAD_FAILED -> AlertRed
                                PhotoSyncStatus.UPLOADING -> BrightGold
                                else -> AntiqueGold
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObsidianEmerald.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("photo_sync_status_chip")
                                    .then(
                                        if (photoSyncStatus == PhotoSyncStatus.UPLOAD_FAILED ||
                                            photoSyncStatus == PhotoSyncStatus.PENDING_OFFLINE
                                        ) Modifier.clickable(onClick = onRetryPhotoSync) else Modifier
                                    )
                            ) {
                                Text(
                                    text = photoSyncStatus.label,
                                    color = statusColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_pick_gallery_photo"),
                                border = BorderStroke(1.dp, BrightGold)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = BrightGold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery", color = BrightGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_take_camera_photo"),
                                border = BorderStroke(1.dp, SuccessJade)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = SuccessJade, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Camera", color = SuccessJade, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (!profile.customPhotoBase64.isNullOrBlank() || !profile.customPhotoUrl.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onRemovePhoto,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_remove_photo"),
                                border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.7f))
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = AlertRed, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Remove Custom Photo", color = AlertRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Edit Nickname, Region & Fallback Avatar
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceEmerald,
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Nickname, Region & Avatar", color = BrightGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
                        Spacer(Modifier.height(8.dp))
                        Text("Leaderboard Region", color = WarmCream.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("NG", "GH", "GB", "US", "ZA").forEach { code ->
                                FilterChip(
                                    selected = selectedRegion == code,
                                    onClick = { selectedRegion = code },
                                    label = { Text(code) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AntiqueGold,
                                        selectedLabelColor = ObsidianEmerald
                                    )
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            (0..3).forEach { idx ->
                                PlayerAvatarView(
                                    avatarIndex = idx,
                                    size = 50.dp,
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
                            onClick = { onSaveProfile(nickname, selectedAvatar, selectedRegion) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Stats Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileStatCard("GAMES", "${profile.totalGames}", Modifier.weight(1f))
                    ProfileStatCard("WINS", "${profile.wins}", Modifier.weight(1f))
                    ProfileStatCard("WIN %", "${profile.winRatePercent}%", Modifier.weight(1f))
                    ProfileStatCard("STREAK", "${profile.bestStreak}", Modifier.weight(1f))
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${m.mode} vs ${m.opponentSummary}", color = WarmCream, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                val eloTag = when {
                                    m.eloDelta > 0 -> " • +${m.eloDelta} Elo"
                                    m.eloDelta < 0 -> " • ${m.eloDelta} Elo"
                                    else -> ""
                                }
                                Text("+${m.xpEarned} XP • +${m.coinsEarned} coins$eloTag", color = AntiqueGold, fontSize = 10.sp)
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
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    pendingCropBitmap?.let { bmp ->
        PhotoCropDialog(
            sourceBitmap = bmp,
            onConfirm = { cropped ->
                pendingCropBitmap = null
                onSavePhoto(cropped)
            },
            onDismiss = { pendingCropBitmap = null }
        )
    }
}

@Composable
private fun ProfileStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = SurfaceEmerald,
        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = BrightGold, fontFamily = OutfitFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(label, color = WarmCream.copy(alpha = 0.68f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}
