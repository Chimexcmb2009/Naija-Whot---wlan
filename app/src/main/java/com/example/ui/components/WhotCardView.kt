package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CardBackTheme
import com.example.game.SpecialEffect
import com.example.game.WhotCard
import com.example.game.WhotShape
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.MaroonDark
import com.example.ui.theme.ObsidianEmerald
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PureIvory
import com.example.ui.theme.RoyalMaroon
import com.example.ui.theme.WarmCream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WhotCardView(
    card: WhotCard,
    modifier: Modifier = Modifier,
    width: Dp = 76.dp,
    height: Dp = 112.dp,
    isPlayable: Boolean = false,
    isHighlighted: Boolean = false,
    useCreamFace: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val liftY by animateDpAsState(
        targetValue = if (isPlayable || isHighlighted) (-8).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 450f),
        label = "card_lift"
    )
    val scale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.7f),
        label = "card_scale"
    )

    val isWhot = card.shape == WhotShape.WHOT
    val isStar = card.shape == WhotShape.STAR
    val shapeCorner = RoundedCornerShape((width.value * 0.14f).dp)

    val faceBrush = when {
        isWhot -> Brush.linearGradient(
            colors = listOf(Color(0xFF0E4D37), DeepEmerald, ObsidianEmerald)
        )
        useCreamFace -> Brush.linearGradient(
            colors = listOf(PureIvory, WarmCream, Color(0xFFEBDFC3))
        )
        else -> Brush.linearGradient(
            colors = listOf(Color.White, Color(0xFFF6F7F5))
        )
    }

    val borderStroke = when {
        isPlayable -> BorderStroke(2.5.dp, Brush.linearGradient(listOf(BrightGold, AntiqueGold, BrightGold)))
        isWhot -> BorderStroke(2.dp, AntiqueGold)
        isStar -> BorderStroke(1.8.dp, AntiqueGold.copy(alpha = 0.85f))
        else -> BorderStroke(1.dp, Color(0xFFD5C7A5))
    }

    val numColor = when {
        isWhot -> BrightGold
        isStar -> Color(0xFF7B1326)
        else -> RoyalMaroon
    }

    val clickableMod = if (onClick != null) {
        Modifier
            .testTag("card_${card.id}")
            .clickable(onClick = onClick)
    } else Modifier

    Surface(
        modifier = modifier
            .offset(y = liftY)
            .scale(scale)
            .size(width, height)
            .shadow(
                elevation = if (isPlayable) 12.dp else 5.dp,
                shape = shapeCorner,
                ambientColor = if (isPlayable) AntiqueGold else Color.Black,
                spotColor = if (isPlayable) AntiqueGold else Color.Black
            )
            .semantics {
                contentDescription = if (isWhot) "Whot 20 wild card" else "${card.shape.displayName} ${card.number}"
            }
            .then(clickableMod),
        shape = shapeCorner,
        border = borderStroke,
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(faceBrush)
                .padding((width.value * 0.055f).dp)
        ) {
            // Subtle inner gold filigree border for luxury look
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 0.8.dp,
                        color = if (isWhot) AntiqueGold.copy(alpha = 0.55f) else AntiqueGold.copy(alpha = 0.35f),
                        shape = RoundedCornerShape((width.value * 0.09f).dp)
                    )
            )

            // Top-left index
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 4.dp, top = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = card.number.toString(),
                    color = numColor,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (width.value * 0.21f).sp,
                    lineHeight = (width.value * 0.22f).sp
                )
                if (!isWhot) {
                    WhotSuitCanvas(
                        shape = card.shape,
                        modifier = Modifier.size((width.value * 0.16f).dp)
                    )
                }
            }

            // Center emblem
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size((width.value * 0.54f).dp),
                contentAlignment = Alignment.Center
            ) {
                if (isWhot) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        WhotSuitCanvas(
                            shape = WhotShape.WHOT,
                            modifier = Modifier.size((width.value * 0.44f).dp)
                        )
                        Text(
                            text = "WHOT",
                            color = BrightGold,
                            fontFamily = CinzelFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (width.value * 0.135f).sp,
                            letterSpacing = 1.sp
                        )
                    }
                } else {
                    WhotSuitCanvas(
                        shape = card.shape,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Subtle special-card effect pill for instant readability
            if (card.effect != SpecialEffect.NONE && card.effect != SpecialEffect.WHOT_WILD && width >= 62.dp) {
                Text(
                    text = when (card.effect) {
                        SpecialEffect.HOLD_ON -> "HOLD"
                        SpecialEffect.PICK_TWO -> "+2"
                        SpecialEffect.PICK_THREE -> "+3"
                        SpecialEffect.SUSPENSION -> "SUSP"
                        SpecialEffect.GENERAL_MARKET -> "MKT"
                        else -> ""
                    },
                    color = PureIvory,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (width.value * 0.115f).sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 3.dp)
                        .background(
                            color = when (card.effect) {
                                SpecialEffect.PICK_TWO, SpecialEffect.PICK_THREE -> Color(0xFFB31E33)
                                SpecialEffect.GENERAL_MARKET -> DeepEmerald
                                else -> MaroonDark
                            },
                            shape = RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                )
            }

            // Bottom-right rotated index
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 2.dp)
                    .rotate(180f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = card.number.toString(),
                    color = numColor,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (width.value * 0.21f).sp,
                    lineHeight = (width.value * 0.22f).sp
                )
                if (!isWhot) {
                    WhotSuitCanvas(
                        shape = card.shape,
                        modifier = Modifier.size((width.value * 0.16f).dp)
                    )
                }
            }
        }
    }
}

@Composable
fun WhotCardBackView(
    theme: CardBackTheme,
    modifier: Modifier = Modifier,
    width: Dp = 76.dp,
    height: Dp = 112.dp,
    badgeText: String? = null,
    onClick: (() -> Unit)? = null
) {
    val shapeCorner = RoundedCornerShape((width.value * 0.14f).dp)
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Surface(
        modifier = modifier
            .size(width, height)
            .shadow(8.dp, shapeCorner)
            .then(clickMod),
        shape = shapeCorner,
        border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.85f)),
        color = MaroonDark
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (theme) {
                CardBackTheme.ROYAL_MAROON -> {
                    Image(
                        painter = painterResource(id = R.drawable.img_card_back),
                        contentDescription = "Whot card back",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                CardBackTheme.EMERALD_ADIRE -> {
                    CustomCardBackPattern(
                        baseColor = DeepEmerald,
                        accentColor = Color(0xFF146447),
                        goldColor = AntiqueGold
                    )
                }
                CardBackTheme.GOLD_SOVEREIGN -> {
                    CustomCardBackPattern(
                        baseColor = Color(0xFF3E2D07),
                        accentColor = Color(0xFF7D5D14),
                        goldColor = BrightGold
                    )
                }
                CardBackTheme.LAGOS_NIGHT -> {
                    CustomCardBackPattern(
                        baseColor = Color(0xFF0A1C33),
                        accentColor = Color(0xFF163A66),
                        goldColor = Color(0xFFF6DC8A)
                    )
                }
            }

            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianEmerald.copy(alpha = 0.86f))
                        .border(1.dp, AntiqueGold, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = BrightGold,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomCardBackPattern(baseColor: Color, accentColor: Color, goldColor: Color) {
    Canvas(modifier = Modifier.fillMaxSize().background(baseColor)) {
        val pad = size.minDimension * 0.08f
        drawRoundRect(
            color = goldColor,
            topLeft = Offset(pad, pad),
            size = Size(size.width - pad * 2, size.height - pad * 2),
            cornerRadius = CornerRadius(10f, 10f),
            style = Stroke(width = 2.5f)
        )
        val cx = size.width / 2f
        val cy = size.height / 2f
        val diamond = Path().apply {
            moveTo(cx, pad * 2.2f)
            lineTo(size.width - pad * 2.2f, cy)
            lineTo(cx, size.height - pad * 2.2f)
            lineTo(pad * 2.2f, cy)
            close()
        }
        drawPath(diamond, color = accentColor)
        drawPath(diamond, color = goldColor, style = Stroke(width = 2f))
        drawStarPath(cx, cy, size.minDimension * 0.22f, size.minDimension * 0.095f, goldColor)
    }
}

@Composable
fun WhotSuitCanvas(
    shape: WhotShape,
    modifier: Modifier = Modifier,
    tintOverride: Color? = null
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.42f
        val mainColor = tintOverride ?: when (shape) {
            WhotShape.STAR -> AntiqueGold
            WhotShape.WHOT -> BrightGold
            else -> RoyalMaroon
        }
        val highlight = tintOverride?.copy(alpha = 0.7f) ?: Color(0xFFA8243E)

        when (shape) {
            WhotShape.CIRCLE -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(highlight, mainColor),
                        center = Offset(cx - r * 0.25f, cy - r * 0.25f),
                        radius = r * 1.4f
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = AntiqueGold.copy(alpha = 0.45f),
                    radius = r * 0.84f,
                    center = Offset(cx, cy),
                    style = Stroke(width = r * 0.06f)
                )
            }
            WhotShape.TRIANGLE -> {
                val path = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 1.05f, cy + r * 0.88f)
                    lineTo(cx - r * 1.05f, cy + r * 0.88f)
                    close()
                }
                drawPath(path, color = mainColor)
                drawPath(
                    path,
                    color = AntiqueGold.copy(alpha = 0.55f),
                    style = Stroke(width = r * 0.07f, join = StrokeJoin.Round)
                )
            }
            WhotShape.SQUARE -> {
                val s = r * 1.72f
                drawRoundRect(
                    color = mainColor,
                    topLeft = Offset(cx - s / 2f, cy - s / 2f),
                    size = Size(s, s),
                    cornerRadius = CornerRadius(r * 0.14f, r * 0.14f)
                )
                drawRoundRect(
                    color = AntiqueGold.copy(alpha = 0.45f),
                    topLeft = Offset(cx - s * 0.4f, cy - s * 0.4f),
                    size = Size(s * 0.8f, s * 0.8f),
                    cornerRadius = CornerRadius(r * 0.08f, r * 0.08f),
                    style = Stroke(width = r * 0.06f)
                )
            }
            WhotShape.CROSS -> {
                val arm = r * 0.36f
                val path = Path().apply {
                    moveTo(cx - arm, cy - r)
                    lineTo(cx + arm, cy - r)
                    lineTo(cx + arm, cy - arm)
                    lineTo(cx + r, cy - arm)
                    lineTo(cx + r, cy + arm)
                    lineTo(cx + arm, cy + arm)
                    lineTo(cx + arm, cy + r)
                    lineTo(cx - arm, cy + r)
                    lineTo(cx - arm, cy + arm)
                    lineTo(cx - r, cy + arm)
                    lineTo(cx - r, cy - arm)
                    lineTo(cx - arm, cy - arm)
                    close()
                }
                drawPath(path, color = mainColor)
                drawPath(
                    path,
                    color = AntiqueGold.copy(alpha = 0.45f),
                    style = Stroke(width = r * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            WhotShape.STAR -> {
                drawStarPath(cx, cy, r * 1.08f, r * 0.46f, mainColor)
                val inner = buildStarPath(cx, cy, r * 0.7f, r * 0.3f)
                drawPath(inner, color = Color(0xFFFFF4C2).copy(alpha = 0.6f), style = Stroke(width = r * 0.06f))
            }
            WhotShape.WHOT -> {
                drawCircle(color = AntiqueGold.copy(alpha = 0.25f), radius = r * 1.06f, center = Offset(cx, cy))
                drawCircle(
                    color = AntiqueGold,
                    radius = r * 0.96f,
                    center = Offset(cx, cy),
                    style = Stroke(width = r * 0.09f)
                )
                drawStarPath(cx, cy, r * 0.78f, r * 0.34f, BrightGold)
                drawCircle(color = RoyalMaroon, radius = r * 0.2f, center = Offset(cx, cy))
            }
        }
    }
}

private fun DrawScope.drawStarPath(cx: Float, cy: Float, outerR: Float, innerR: Float, color: Color) {
    drawPath(buildStarPath(cx, cy, outerR, innerR), color = color)
}

private fun buildStarPath(cx: Float, cy: Float, outerR: Float, innerR: Float): Path {
    val path = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outerR else innerR
        val angle = -PI / 2.0 + i * PI / 5.0
        val x = cx + (radius * cos(angle)).toFloat()
        val y = cy + (radius * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
