package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExchangeCatalog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val KnownCoinSymbols = setOf(
    "BTC", "ETH", "USDT", "SOL", "BNB", "XRP", "DOGE",
    "ADA", "AVAX", "TON", "SUI", "LINK", "LTC"
)

/**
 * Renders an authentic vector/Canvas cryptocurrency symbol badge for major assets.
 */
@Composable
fun CoinSymbolIcon(
    asset: String,
    size: Dp = 34.dp,
    modifier: Modifier = Modifier
) {
    val cleanAsset = remember(asset) { asset.trim().uppercase().removeSuffix("USDT") }
    val isKnown = cleanAsset in KnownCoinSymbols

    val bgBrush = remember(cleanAsset) {
        when (cleanAsset) {
            "BTC" -> Brush.linearGradient(listOf(Color(0xFFFFA726), Color(0xFFE67E00)))
            "ETH" -> Brush.linearGradient(listOf(Color(0xFF7B93F5), Color(0xFF4B62CC)))
            "USDT" -> Brush.linearGradient(listOf(Color(0xFF2EC496), Color(0xFF198563)))
            "SOL" -> Brush.linearGradient(listOf(Color(0xFF1F1638), Color(0xFF12141E)))
            "BNB" -> Brush.linearGradient(listOf(Color(0xFFF6C644), Color(0xFFD49704)))
            "XRP" -> Brush.linearGradient(listOf(Color(0xFF1C2938), Color(0xFF0E1621)))
            "DOGE" -> Brush.linearGradient(listOf(Color(0xFFD6B945), Color(0xFFA6881D)))
            "ADA" -> Brush.linearGradient(listOf(Color(0xFF0A47D6), Color(0xFF002685)))
            "AVAX" -> Brush.linearGradient(listOf(Color(0xFFF25252), Color(0xFFC22728)))
            "TON" -> Brush.linearGradient(listOf(Color(0xFF19ADFA), Color(0xFF007ACC)))
            "SUI" -> Brush.linearGradient(listOf(Color(0xFF5EB0FF), Color(0xFF1E78D6)))
            "LINK" -> Brush.linearGradient(listOf(Color(0xFF3E6FF0), Color(0xFF2045B5)))
            "LTC" -> Brush.linearGradient(listOf(Color(0xFF4B77BE), Color(0xFF2B4D85)))
            else -> {
                val spec = ExchangeCatalog.assetSpec(cleanAsset)
                Brush.linearGradient(
                    listOf(spec.accentColor.copy(alpha = 0.95f), spec.accentColor.copy(alpha = 0.65f))
                )
            }
        }
    }
    val rimColor = remember(cleanAsset) {
        when (cleanAsset) {
            "SOL" -> Color(0xFF14F195).copy(alpha = 0.55f)
            "XRP" -> Color(0xFF00AAE4).copy(alpha = 0.55f)
            else -> Color.White.copy(alpha = 0.25f)
        }
    }

    if (isKnown) {
        Canvas(modifier = modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val r = minOf(w, h) / 2f
            val center = Offset(w / 2f, h / 2f)

            drawCircle(brush = bgBrush, radius = r, center = center)
            drawCircle(
                color = rimColor,
                radius = r - (w * 0.025f),
                center = center,
                style = Stroke(width = (w * 0.045f).coerceAtLeast(1f))
            )

            when (cleanAsset) {
                "BTC" -> drawBitcoinGlyph(center, r)
                "ETH" -> drawEthereumGlyph(center, r)
                "USDT" -> drawTetherGlyph(center, r)
                "SOL" -> drawSolanaGlyph(center, r)
                "BNB" -> drawBnbGlyph(center, r)
                "XRP" -> drawXrpGlyph(center, r)
                "DOGE" -> drawDogeGlyph(center, r)
                "ADA" -> drawCardanoGlyph(center, r)
                "AVAX" -> drawAvalancheGlyph(center, r)
                "TON" -> drawTonGlyph(center, r)
                "SUI" -> drawSuiGlyph(center, r)
                "LINK" -> drawChainlinkGlyph(center, r)
                "LTC" -> drawLitecoinGlyph(center, r)
            }
        }
    } else {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val r = minOf(w, h) / 2f
                val center = Offset(w / 2f, h / 2f)
                drawCircle(brush = bgBrush, radius = r, center = center)
                drawCircle(
                    color = rimColor,
                    radius = r - (w * 0.025f),
                    center = center,
                    style = Stroke(width = (w * 0.045f).coerceAtLeast(1f))
                )
            }
            Text(
                text = cleanAsset.take(3),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.30f).coerceIn(8f, 15f).sp,
                maxLines = 1
            )
        }
    }
}

private fun DrawScope.drawBitcoinGlyph(center: Offset, r: Float) {
    rotate(degrees = 12f, pivot = center) {
        val stroke = (r * 0.16f).coerceAtLeast(1.5f)
        val leftX = center.x - r * 0.24f
        val topY = center.y - r * 0.42f
        val botY = center.y + r * 0.42f
        val midY = center.y

        // Two vertical top & bottom serif stems
        val stem1X = center.x - r * 0.10f
        val stem2X = center.x + r * 0.10f
        drawLine(Color.White, Offset(stem1X, topY - r * 0.14f), Offset(stem1X, botY + r * 0.14f), strokeWidth = stroke * 0.72f, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(stem2X, topY - r * 0.14f), Offset(stem2X, topY + r * 0.04f), strokeWidth = stroke * 0.72f, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(stem2X, botY - r * 0.04f), Offset(stem2X, botY + r * 0.14f), strokeWidth = stroke * 0.72f, cap = StrokeCap.Round)

        // Crisp B outline
        val path = Path().apply {
            moveTo(leftX, topY)
            lineTo(leftX, botY)
            // Lower bowl
            lineTo(center.x + r * 0.14f, botY)
            cubicTo(
                center.x + r * 0.44f, botY,
                center.x + r * 0.44f, midY,
                center.x + r * 0.12f, midY
            )
            lineTo(leftX, midY)
            // Upper bowl
            moveTo(leftX, topY)
            lineTo(center.x + r * 0.10f, topY)
            cubicTo(
                center.x + r * 0.38f, topY,
                center.x + r * 0.38f, midY,
                center.x + r * 0.12f, midY
            )
        }
        drawPath(path, color = Color.White, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawEthereumGlyph(center: Offset, r: Float) {
    val top = Offset(center.x, center.y - r * 0.62f)
    val mid = Offset(center.x, center.y + r * 0.06f)
    val midSplit = Offset(center.x, center.y - r * 0.10f)
    val left = Offset(center.x - r * 0.38f, center.y - r * 0.04f)
    val right = Offset(center.x + r * 0.38f, center.y - r * 0.04f)
    val bot = Offset(center.x, center.y + r * 0.62f)
    val botLeft = Offset(center.x - r * 0.36f, center.y + r * 0.08f)
    val botRight = Offset(center.x + r * 0.36f, center.y + r * 0.08f)
    val midBot = Offset(center.x, center.y + r * 0.24f)

    // Upper left facet (bright)
    drawPath(Path().apply { moveTo(top.x, top.y); lineTo(left.x, left.y); lineTo(mid.x, mid.y); close() }, Color.White)
    // Upper right facet (soft translucent)
    drawPath(Path().apply { moveTo(top.x, top.y); lineTo(right.x, right.y); lineTo(mid.x, mid.y); close() }, Color.White.copy(alpha = 0.72f))
    // Center highlight facet
    drawPath(Path().apply { moveTo(left.x, left.y); lineTo(midSplit.x, midSplit.y); lineTo(right.x, right.y); lineTo(mid.x, mid.y); close() }, Color.White.copy(alpha = 0.50f))
    // Lower left facet
    drawPath(Path().apply { moveTo(bot.x, bot.y); lineTo(botLeft.x, botLeft.y); lineTo(midBot.x, midBot.y); close() }, Color.White)
    // Lower right facet
    drawPath(Path().apply { moveTo(bot.x, bot.y); lineTo(botRight.x, botRight.y); lineTo(midBot.x, midBot.y); close() }, Color.White.copy(alpha = 0.72f))
}

private fun DrawScope.drawTetherGlyph(center: Offset, r: Float) {
    val stroke = (r * 0.16f).coerceAtLeast(1.5f)
    // Horizontal T top bar
    drawLine(
        color = Color.White,
        start = Offset(center.x - r * 0.40f, center.y - r * 0.34f),
        end = Offset(center.x + r * 0.40f, center.y - r * 0.34f),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
    // Vertical T stem
    drawLine(
        color = Color.White,
        start = Offset(center.x, center.y - r * 0.34f),
        end = Offset(center.x, center.y + r * 0.46f),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
    // Elliptical ring around T stem
    drawArc(
        color = Color.White,
        startAngle = -20f,
        sweepAngle = 220f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.46f, center.y - r * 0.12f),
        size = Size(r * 0.92f, r * 0.28f),
        style = Stroke(width = stroke * 0.78f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawSolanaGlyph(center: Offset, r: Float) {
    val solBrush = Brush.horizontalGradient(
        listOf(Color(0xFF00FFA3), Color(0xFF39D0D8), Color(0xFFDC1FFF))
    )
    val barH = r * 0.22f
    val halfW = r * 0.44f
    val skew = r * 0.14f

    fun drawBar(yOffset: Float, leanRight: Boolean) {
        val yTop = center.y + yOffset - barH / 2f
        val yBot = yTop + barH
        val dx = if (leanRight) skew else -skew
        val p = Path().apply {
            moveTo(center.x - halfW + dx, yTop)
            lineTo(center.x + halfW + dx, yTop)
            lineTo(center.x + halfW - dx, yBot)
            lineTo(center.x - halfW - dx, yBot)
            close()
        }
        drawPath(p, brush = solBrush)
    }

    drawBar(-r * 0.34f, leanRight = true)
    drawBar(0f, leanRight = false)
    drawBar(r * 0.34f, leanRight = true)
}

private fun DrawScope.drawBnbGlyph(center: Offset, r: Float) {
    val stroke = (r * 0.14f).coerceAtLeast(1.5f)
    // Center small diamond
    val cR = r * 0.16f
    drawPath(
        Path().apply {
            moveTo(center.x, center.y - cR)
            lineTo(center.x + cR, center.y)
            lineTo(center.x, center.y + cR)
            lineTo(center.x - cR, center.y)
            close()
        },
        Color.White
    )
    // Top chevron
    val oR = r * 0.50f
    val mR = r * 0.24f
    drawPath(
        Path().apply {
            moveTo(center.x - mR, center.y - mR)
            lineTo(center.x, center.y - oR)
            lineTo(center.x + mR, center.y - mR)
        },
        Color.White,
        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Bottom chevron
    drawPath(
        Path().apply {
            moveTo(center.x - mR, center.y + mR)
            lineTo(center.x, center.y + oR)
            lineTo(center.x + mR, center.y + mR)
        },
        Color.White,
        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Left & right side dots/diamonds
    val sideOff = r * 0.44f
    val sR = r * 0.12f
    for (sx in listOf(-sideOff, sideOff)) {
        drawPath(
            Path().apply {
                moveTo(center.x + sx, center.y - sR)
                lineTo(center.x + sx + sR, center.y)
                lineTo(center.x + sx, center.y + sR)
                lineTo(center.x + sx - sR, center.y)
                close()
            },
            Color.White
        )
    }
}

private fun DrawScope.drawXrpGlyph(center: Offset, r: Float) {
    val stroke = (r * 0.16f).coerceAtLeast(1.5f)
    val dx = r * 0.42f
    val dy = r * 0.36f
    val topCurve = Path().apply {
        moveTo(center.x - dx, center.y - dy)
        quadraticTo(center.x, center.y + r * 0.04f, center.x + dx, center.y - dy)
    }
    val botCurve = Path().apply {
        moveTo(center.x - dx, center.y + dy)
        quadraticTo(center.x, center.y - r * 0.04f, center.x + dx, center.y + dy)
    }
    drawPath(topCurve, Color(0xFF00AAE4), style = Stroke(width = stroke, cap = StrokeCap.Round))
    drawPath(botCurve, Color.White, style = Stroke(width = stroke, cap = StrokeCap.Round))
}

private fun DrawScope.drawDogeGlyph(center: Offset, r: Float) {
    val stroke = (r * 0.16f).coerceAtLeast(1.5f)
    val left = center.x - r * 0.24f
    val top = center.y - r * 0.38f
    val bot = center.y + r * 0.38f
    val dPath = Path().apply {
        moveTo(left, top)
        lineTo(left, bot)
        lineTo(center.x + r * 0.04f, bot)
        cubicTo(
            center.x + r * 0.44f, bot,
            center.x + r * 0.44f, top,
            center.x + r * 0.04f, top
        )
        close()
    }
    drawPath(dPath, Color.White, style = Stroke(width = stroke, join = StrokeJoin.Round))
    drawLine(
        Color.White,
        Offset(center.x - r * 0.40f, center.y),
        Offset(center.x + r * 0.12f, center.y),
        strokeWidth = stroke * 0.8f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawCardanoGlyph(center: Offset, r: Float) {
    drawCircle(Color.White, radius = r * 0.11f, center = center)
    for (i in 0 until 6) {
        val angle = (i * 60.0) * PI / 180.0
        val innerPos = Offset(
            center.x + (r * 0.30f * cos(angle)).toFloat(),
            center.y + (r * 0.30f * sin(angle)).toFloat()
        )
        drawCircle(Color.White, radius = r * 0.075f, center = innerPos)
        val outerPos = Offset(
            center.x + (r * 0.52f * cos(angle + PI / 6.0)).toFloat(),
            center.y + (r * 0.52f * sin(angle + PI / 6.0)).toFloat()
        )
        drawCircle(Color.White.copy(alpha = 0.85f), radius = r * 0.055f, center = outerPos)
    }
}

private fun DrawScope.drawAvalancheGlyph(center: Offset, r: Float) {
    val mainTri = Path().apply {
        moveTo(center.x - r * 0.04f, center.y - r * 0.48f)
        lineTo(center.x - r * 0.48f, center.y + r * 0.38f)
        lineTo(center.x + r * 0.02f, center.y + r * 0.38f)
        lineTo(center.x + r * 0.18f, center.y + r * 0.08f)
        close()
    }
    val subTri = Path().apply {
        moveTo(center.x + r * 0.28f, center.y + r * 0.04f)
        lineTo(center.x + r * 0.10f, center.y + r * 0.38f)
        lineTo(center.x + r * 0.48f, center.y + r * 0.38f)
        close()
    }
    drawPath(mainTri, Color.White)
    drawPath(subTri, Color.White.copy(alpha = 0.9f))
}

private fun DrawScope.drawTonGlyph(center: Offset, r: Float) {
    val stroke = (r * 0.13f).coerceAtLeast(1.4f)
    val p = Path().apply {
        moveTo(center.x - r * 0.38f, center.y - r * 0.24f)
        lineTo(center.x + r * 0.38f, center.y - r * 0.24f)
        lineTo(center.x, center.y + r * 0.44f)
        close()
    }
    drawPath(p, Color.White, style = Stroke(width = stroke, join = StrokeJoin.Round))
    drawLine(
        Color.White,
        Offset(center.x, center.y - r * 0.24f),
        Offset(center.x, center.y + r * 0.44f),
        strokeWidth = stroke * 0.9f
    )
}

private fun DrawScope.drawSuiGlyph(center: Offset, r: Float) {
    val drop = Path().apply {
        moveTo(center.x, center.y - r * 0.52f)
        cubicTo(
            center.x + r * 0.44f, center.y + r * 0.02f,
            center.x + r * 0.42f, center.y + r * 0.48f,
            center.x, center.y + r * 0.48f
        )
        cubicTo(
            center.x - r * 0.42f, center.y + r * 0.48f,
            center.x - r * 0.44f, center.y + r * 0.02f,
            center.x, center.y - r * 0.52f
        )
        close()
    }
    drawPath(drop, Color.White, style = Stroke(width = (r * 0.14f).coerceAtLeast(1.5f), join = StrokeJoin.Round))
    val wave = Path().apply {
        moveTo(center.x - r * 0.24f, center.y + r * 0.10f)
        quadraticTo(center.x, center.y + r * 0.28f, center.x + r * 0.24f, center.y + r * 0.06f)
    }
    drawPath(wave, Color.White, style = Stroke(width = (r * 0.12f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
}

private fun DrawScope.drawChainlinkGlyph(center: Offset, r: Float) {
    val stroke = (r * 0.18f).coerceAtLeast(1.6f)
    val hexR = r * 0.48f
    val path = Path()
    for (i in 0 until 6) {
        val angle = (i * 60.0 - 90.0) * PI / 180.0
        val pt = Offset(
            center.x + (hexR * cos(angle)).toFloat(),
            center.y + (hexR * sin(angle)).toFloat()
        )
        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    path.close()
    drawPath(path, Color.White, style = Stroke(width = stroke, join = StrokeJoin.Miter))
}

private fun DrawScope.drawLitecoinGlyph(center: Offset, r: Float) {
    val stroke = (r * 0.17f).coerceAtLeast(1.5f)
    val p = Path().apply {
        moveTo(center.x + r * 0.06f, center.y - r * 0.42f)
        lineTo(center.x - r * 0.18f, center.y + r * 0.36f)
        lineTo(center.x + r * 0.28f, center.y + r * 0.36f)
    }
    drawPath(p, Color.White, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(
        Color.White,
        Offset(center.x - r * 0.30f, center.y + r * 0.04f),
        Offset(center.x + r * 0.16f, center.y - r * 0.12f),
        strokeWidth = stroke * 0.8f,
        cap = StrokeCap.Round
    )
}
