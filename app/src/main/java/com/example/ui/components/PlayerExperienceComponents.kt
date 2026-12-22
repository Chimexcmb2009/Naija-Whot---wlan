package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.CardBackTheme
import com.example.data.ProfilePhotoManager
import com.example.game.RankTier
import com.example.network.ConnectionQuality
import com.example.network.NetworkStatus
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.ObsidianEmerald
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PureIvory
import com.example.ui.theme.WarmCream

/**
 * Original shield/crown metallic emblem representing all 10 Naija Whot competitive ranks.
 */
@Composable
fun RankBadgeView(
    tier: RankTier,
    modifier: Modifier = Modifier,
    badgeSize: Dp = 20.dp,
    showLabel: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(modifier = Modifier.size(badgeSize)) {
            val w = size.width
            val h = size.height
            val shield = Path().apply {
                moveTo(w * 0.5f, h * 0.06f)
                lineTo(w * 0.90f, h * 0.24f)
                lineTo(w * 0.82f, h * 0.68f)
                lineTo(w * 0.5f, h * 0.95f)
                lineTo(w * 0.18f, h * 0.68f)
                lineTo(w * 0.10f, h * 0.24f)
                close()
            }
            drawPath(
                path = shield,
                brush = Brush.verticalGradient(listOf(tier.accentColor, tier.primaryColor))
            )
            drawPath(
                path = shield,
                color = PureIvory.copy(alpha = 0.85f),
                style = Stroke(width = w * 0.06f)
            )
            // Tier star/crown accent inside shield
            if (tier.level >= 8) {
                val crown = Path().apply {
                    moveTo(w * 0.28f, h * 0.60f)
                    lineTo(w * 0.28f, h * 0.36f)
                    lineTo(w * 0.42f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.30f)
                    lineTo(w * 0.58f, h * 0.48f)
                    lineTo(w * 0.72f, h * 0.36f)
                    lineTo(w * 0.72f, h * 0.60f)
                    close()
                }
                drawPath(crown, color = ObsidianEmerald.copy(alpha = 0.88f))
            } else if (tier.level >= 5) {
                val diamond = Path().apply {
                    moveTo(w * 0.5f, h * 0.28f)
                    lineTo(w * 0.68f, h * 0.48f)
                    lineTo(w * 0.5f, h * 0.68f)
                    lineTo(w * 0.32f, h * 0.48f)
                    close()
                }
                drawPath(diamond, color = ObsidianEmerald.copy(alpha = 0.8f))
            } else {
                drawCircle(
                    color = ObsidianEmerald.copy(alpha = 0.72f),
                    radius = w * (0.08f + tier.level * 0.025f),
                    center = Offset(w * 0.5f, h * 0.48f)
                )
            }
        }
        if (showLabel) {
            Text(
                text = tier.title,
                color = tier.primaryColor,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * Displays actual miniature fanned card backs beside an opponent's profile
 * matching their exact card count — NEVER displaying a numeric card counter!
 */
@Composable
fun MiniatureCardBackFan(
    cardCount: Int,
    theme: CardBackTheme,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val visibleCount = cardCount.coerceIn(0, 14)
    val cardW = if (compact) 15.dp else 19.dp
    val cardH = if (compact) 22.dp else 27.dp
    val step = when {
        visibleCount <= 5 -> if (compact) 9.dp else 11.dp
        visibleCount <= 8 -> if (compact) 7.dp else 8.dp
        else -> if (compact) 5.dp else 6.dp
    }
    val totalW = if (visibleCount == 0) 16.dp else cardW + step * (visibleCount - 1)

    Box(
        modifier = modifier
            .width(totalW)
            .height(cardH + 6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        for (i in 0 until visibleCount) {
            val mid = (visibleCount - 1) / 2f
            val angle = ((i - mid) * 3.8f).coerceIn(-18f, 18f)
            val arcY = (kotlin.math.abs(i - mid) * 0.6f).dp
            WhotCardBackView(
                theme = theme,
                modifier = Modifier
                    .offset(x = step * i, y = arcY)
                    .rotate(angle)
                    .shadow(2.dp, RoundedCornerShape(3.dp)),
                width = cardW,
                height = cardH
            )
        }
    }
}

/**
 * Live network connectivity quality pill shown cleanly in headers.
 */
@Composable
fun NetworkQualityPill(
    status: NetworkStatus,
    modifier: Modifier = Modifier
) {
    val dotColor = when (status.quality) {
        ConnectionQuality.EXCELLENT -> Color(0xFF39C682)
        ConnectionQuality.GOOD -> Color(0xFFF6DC8A)
        ConnectionQuality.POOR -> Color(0xFFFF9800)
        ConnectionQuality.OFFLINE -> Color(0xFF9AA7A0)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = ObsidianEmerald.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (status.isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                contentDescription = "Network ${status.quality.label}",
                tint = dotColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = if (status.isOnline) status.quality.label else "Offline",
                color = WarmCream,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = OutfitFamily
            )
        }
    }
}

/**
 * Interactive square crop & reposition dialog for custom uploaded profile photos.
 */
@Composable
fun PhotoCropDialog(
    sourceBitmap: Bitmap,
    onConfirm: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    var zoom by remember { mutableFloatStateOf(1.1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = DeepEmerald,
            border = BorderStroke(1.5.dp, AntiqueGold)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Crop Profile Photo",
                    color = BrightGold,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Drag to reposition and slide to zoom",
                    color = WarmCream.copy(alpha = 0.72f),
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .clip(CircleShape)
                        .background(ObsidianEmerald)
                        .border(2.5.dp, BrightGold, CircleShape)
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                panX = (panX + drag.x / 200f).coerceIn(-0.45f, 0.45f)
                                panY = (panY + drag.y / 200f).coerceIn(-0.45f, 0.45f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = sourceBitmap.asImageBitmap(),
                        contentDescription = "Crop preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zoom,
                                scaleY = zoom,
                                translationX = panX * 160f,
                                translationY = panY * 160f
                            )
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("Zoom", color = WarmCream, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = zoom,
                    onValueChange = { zoom = it },
                    valueRange = 1f..3.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = BrightGold,
                        activeTrackColor = AntiqueGold
                    )
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        zoom = 1.1f
                        panX = 0f
                        panY = 0f
                    }) {
                        Text("Reset", color = BrightGold.copy(alpha = 0.9f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = WarmCream.copy(alpha = 0.7f))
                        }
                        Spacer(Modifier.width(4.dp))
                        Button(
                            onClick = {
                                val cropped = ProfilePhotoManager.cropAndScaleSquare(
                                    source = sourceBitmap,
                                    zoom = zoom,
                                    offsetXFraction = -panX,
                                    offsetYFraction = -panY,
                                    targetSize = 192
                                )
                                onConfirm(cropped)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AntiqueGold,
                                contentColor = ObsidianEmerald
                            ),
                            modifier = Modifier.testTag("confirm_crop_photo_button")
                        ) {
                            Text("Save Photo", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
