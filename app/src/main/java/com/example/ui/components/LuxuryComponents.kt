package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.data.CloudinaryPhotoService
import com.example.data.ProfilePhotoManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepGold
import com.example.ui.theme.ObsidianEmerald
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PureIvory
import com.example.ui.theme.RoyalMaroon
import com.example.ui.theme.SurfaceEmerald
import com.example.ui.theme.WarmCream
import kotlin.random.Random

/**
 * Dynamically switches activity to landscape for the game table,
 * restoring default portrait/auto orientation on exit.
 */
@Composable
fun LockOrientationEffect(orientation: Int = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
    val context = LocalContext.current
    DisposableEffect(orientation) {
        val activity = context.findActivity()
        val original = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = orientation
        onDispose {
            activity?.requestedOrientation = original
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun GoldLuxuryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    testTag: String = "gold_button",
    height: Dp = 54.dp,
    enabled: Boolean = true
) {
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(DeepGold, AntiqueGold, BrightGold, AntiqueGold, DeepGold))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF47544E), Color(0xFF5A6862)))
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .shadow(if (enabled) 10.dp else 0.dp, RoundedCornerShape(16.dp), ambientColor = AntiqueGold)
            .clip(RoundedCornerShape(16.dp))
            .testTag(testTag)
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, if (enabled) BrightGold else Color.Gray.copy(alpha = 0.4f)),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = ObsidianEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = text,
                        color = ObsidianEmerald,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            color = ObsidianEmerald.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmeraldMenuTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = AntiqueGold,
    testTag: String = "menu_tile"
) {
    Surface(
        modifier = modifier
            .shadow(6.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
        color = DeepEmerald.copy(alpha = 0.9f)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(SurfaceEmerald.copy(alpha = 0.92f), DeepEmerald.copy(alpha = 0.96f))
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.2.dp, accentColor.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = WarmCream,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        color = WarmCream.copy(alpha = 0.68f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Original African-inspired vector avatar badges with 4 distinct royal characters,
 * automatically displaying a custom cropped profile photo when provided.
 */
@Composable
fun PlayerAvatarView(
    avatarIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    isActiveTurn: Boolean = false,
    photoBase64: String? = null,
    photoUrl: String? = null
) {
    val context = LocalContext.current
    val ringColor = if (isActiveTurn) BrightGold else AntiqueGold.copy(alpha = 0.65f)
    val base64Bitmap: Bitmap? = remember(photoBase64) {
        if (!photoBase64.isNullOrBlank()) ProfilePhotoManager.decodeBase64ToBitmap(photoBase64) else null
    }
    var cachedRemoteBitmap by remember(photoUrl) {
        mutableStateOf(
            if (!photoUrl.isNullOrBlank()) ProfilePhotoManager.loadCachedRemoteBitmap(context, photoUrl) else null
        )
    }
    LaunchedEffect(photoUrl) {
        if (!photoUrl.isNullOrBlank() && cachedRemoteBitmap == null) {
            val bytes = CloudinaryPhotoService.downloadImageBytes(photoUrl)
            if (bytes != null) {
                cachedRemoteBitmap = ProfilePhotoManager.cacheRemotePhotoBytes(context, photoUrl, bytes)
            }
        }
    }
    val customBitmap: Bitmap? = cachedRemoteBitmap ?: base64Bitmap
    val bg = when (avatarIndex.coerceIn(0, 3)) {
        0 -> DeepEmerald
        1 -> Color(0xFF3E1220)
        2 -> Color(0xFF102C42)
        else -> Color(0xFF2B200B)
    }
    val skin = when (avatarIndex.coerceIn(0, 3)) {
        0 -> Color(0xFFD69A64)
        1 -> Color(0xFF9E6238)
        2 -> Color(0xFFB97E50)
        else -> Color(0xFF7D4B26)
    }
    val robe = when (avatarIndex.coerceIn(0, 3)) {
        0 -> AntiqueGold
        1 -> Color(0xFF116B48)
        2 -> RoyalMaroon
        else -> Color(0xFF145E41)
    }
    val hat = when (avatarIndex.coerceIn(0, 3)) {
        0 -> RoyalMaroon
        1 -> AntiqueGold
        2 -> PureIvory
        else -> BrightGold
    }

    Box(
        modifier = modifier
            .size(size)
            .shadow(if (isActiveTurn) 10.dp else 3.dp, CircleShape, ambientColor = BrightGold)
            .clip(CircleShape)
            .background(bg)
            .border(if (isActiveTurn) 2.5.dp else 1.5.dp, ringColor, CircleShape)
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = "Player profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                // Shoulders / Agbada
                val robePath = Path().apply {
                    moveTo(w * 0.14f, h * 0.98f)
                    cubicTo(w * 0.16f, h * 0.62f, w * 0.84f, h * 0.62f, w * 0.86f, h * 0.98f)
                    close()
                }
                drawPath(robePath, color = robe)
                // Head
                drawCircle(color = skin, radius = w * 0.19f, center = Offset(w * 0.5f, h * 0.44f))
                // Royal headgear (Fila / Gele / Crown)
                val capPath = Path().apply {
                    when (avatarIndex.coerceIn(0, 3)) {
                        0 -> {
                            moveTo(w * 0.28f, h * 0.34f)
                            quadraticTo(w * 0.5f, h * 0.1f, w * 0.72f, h * 0.34f)
                            close()
                        }
                        1 -> {
                            moveTo(w * 0.22f, h * 0.38f)
                            quadraticTo(w * 0.5f, h * 0.08f, w * 0.78f, h * 0.38f)
                            quadraticTo(w * 0.5f, h * 0.28f, w * 0.22f, h * 0.38f)
                            close()
                        }
                        2 -> {
                            moveTo(w * 0.32f, h * 0.31f)
                            lineTo(w * 0.32f, h * 0.17f)
                            lineTo(w * 0.68f, h * 0.17f)
                            lineTo(w * 0.68f, h * 0.31f)
                            close()
                        }
                        else -> {
                            moveTo(w * 0.28f, h * 0.34f)
                            lineTo(w * 0.36f, h * 0.14f)
                            lineTo(w * 0.5f, h * 0.26f)
                            lineTo(w * 0.64f, h * 0.14f)
                            lineTo(w * 0.72f, h * 0.34f)
                            close()
                        }
                    }
                }
                drawPath(capPath, color = hat)
            }
        }
    }
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun CopyrightWatermark(
    modifier: Modifier = Modifier,
    color: Color = WarmCream.copy(alpha = 0.44f)
) {
    Text(
        text = "© @ChimexCMB",
        color = color,
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.6.sp,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier.testTag("copyright_watermark")
    )
}

@Composable
fun VictoryConfettiOverlay(
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberReducedMotion()
) {
    val particles = remember {
        val rng = Random(42)
        val palette = listOf(BrightGold, AntiqueGold, PureIvory, Color(0xFF39C682), RoyalMaroon)
        List(52) {
            Triple(
                Offset(rng.nextFloat(), rng.nextFloat()),
                rng.nextFloat() * 0.6f + 0.4f,
                palette[rng.nextInt(palette.size)]
            )
        }
    }
    val progress = if (reducedMotion) {
        0.25f
    } else {
        val transition = rememberInfiniteTransition(label = "confetti")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "confetti_progress"
        )
        animated
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        particles.forEachIndexed { idx, (origin, speed, color) ->
            val x = origin.x * size.width + kotlin.math.sin((progress * 6.28f + idx).toDouble()).toFloat() * 18f
            val y = ((origin.y + progress * speed) % 1f) * size.height
            drawCircle(
                color = color.copy(alpha = 0.85f),
                radius = 5f + (idx % 4) * 2f,
                center = Offset(x, y)
            )
        }
    }
}
