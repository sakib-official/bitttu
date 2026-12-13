package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Candle
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun UltraKlineChart(
    candles: List<Candle>,
    currentPrice: Double,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    var visibleCount by remember { mutableIntStateOf(42) }
    var scrollOffsetCandles by remember { mutableFloatStateOf(0f) }
    var inspectedIndex by remember { mutableStateOf<Int?>(null) }

    val safeCandles = candles
    val count = visibleCount.coerceIn(18, maxOf(18, safeCandles.size))
    val maxOffset = maxOf(0, safeCandles.size - count).toFloat()
    val clampedOffset = scrollOffsetCandles.coerceIn(0f, maxOffset)
    val endIdx = (safeCandles.size - clampedOffset.roundToInt()).coerceIn(0, safeCandles.size)
    val startIdx = (endIdx - count).coerceAtLeast(0)
    val window = if (safeCandles.isEmpty()) emptyList() else safeCandles.subList(startIdx, endIdx)

    // Precompute MA7 and MA25 over all candles
    val ma7 = remember(safeCandles) { computeSma(safeCandles, 7) }
    val ma25 = remember(safeCandles) { computeSma(safeCandles, 25) }

    val activeCandle = inspectedIndex?.let { idx -> window.getOrNull(idx) } ?: window.lastOrNull()
    val activeGlobalIdx = inspectedIndex?.let { startIdx + it } ?: (endIdx - 1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceDark)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        // Indicator / OHLC HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeCandle != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "O ${formatPrice(activeCandle.open)}",
                        style = MonoPriceSmall,
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "H ${formatPrice(activeCandle.high)}",
                        style = MonoPriceSmall,
                        color = BullishGreen,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "L ${formatPrice(activeCandle.low)}",
                        style = MonoPriceSmall,
                        color = BearishRed,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "C ${formatPrice(activeCandle.close)}",
                        style = MonoPriceSmall,
                        color = TextPrimary,
                        fontSize = 10.sp
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val m7 = ma7.getOrNull(activeGlobalIdx)
                val m25 = ma25.getOrNull(activeGlobalIdx)
                if (m7 != null) {
                    Text("MA7:${formatPrice(m7)}", style = MonoPriceSmall, color = AmberWarning, fontSize = 10.sp)
                }
                if (m25 != null) {
                    Text("MA25:${formatPrice(m25)}", style = MonoPriceSmall, color = InfoBlue, fontSize = 10.sp)
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .pointerInput(safeCandles.size, count) {
                    detectTapGestures(
                        onTap = { pos ->
                            if (window.isNotEmpty()) {
                                val chartW = size.width * 0.84f
                                val idx = ((pos.x / chartW) * window.size).toInt().coerceIn(0, window.lastIndex)
                                inspectedIndex = if (inspectedIndex == idx) null else idx
                            }
                        }
                    )
                }
                .pointerInput(safeCandles.size, count) {
                    detectDragGestures(
                        onDragEnd = { },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (abs(dragAmount.x) >= abs(dragAmount.y)) {
                                val candleW = (size.width * 0.84f) / count.coerceAtLeast(1)
                                scrollOffsetCandles = (scrollOffsetCandles + dragAmount.x / candleW)
                                    .coerceIn(0f, maxOffset)
                            } else {
                                // Vertical drag zooms candlestick density smoothly
                                val delta = if (dragAmount.y > 0) 1 else -1
                                visibleCount = (visibleCount + delta).coerceIn(18, 80)
                            }
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (window.isEmpty()) return@Canvas

                val priceAreaWidth = size.width * 0.84f
                val axisX = priceAreaWidth + 4.dp.toPx()
                val candleAreaHeight = size.height * 0.74f
                val volTop = candleAreaHeight + 10.dp.toPx()
                val volHeight = size.height - volTop - 4.dp.toPx()

                val minLow = window.minOf { it.low }
                val maxHigh = window.maxOf { it.high }
                val range = (maxHigh - minLow).coerceAtLeast(maxHigh * 0.0005)
                val paddedMin = minLow - range * 0.08
                val paddedMax = maxHigh + range * 0.08
                val totalRange = (paddedMax - paddedMin).coerceAtLeast(0.0001)

                fun yForPrice(p: Double): Float {
                    val ratio = ((p - paddedMin) / totalRange).toFloat()
                    return candleAreaHeight * (1f - ratio)
                }

                // Gridlines + right price axis labels
                val axisStyle = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = TextMuted
                )
                for (step in 0..3) {
                    val frac = step / 3f
                    val y = candleAreaHeight * frac
                    drawLine(
                        color = HairlineBorder.copy(alpha = 0.6f),
                        start = Offset(0f, y),
                        end = Offset(priceAreaWidth, y),
                        strokeWidth = 1f
                    )
                    val priceAtLine = paddedMax - (totalRange * frac)
                    val label = formatPrice(priceAtLine)
                    val layout = textMeasurer.measure(label, axisStyle)
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(axisX, (y - layout.size.height / 2f).coerceIn(0f, candleAreaHeight - layout.size.height))
                    )
                }

                val slotWidth = priceAreaWidth / window.size
                val bodyWidth = (slotWidth * 0.66f).coerceIn(2.5f, 18f)
                val maxVol = window.maxOf { it.volume }.coerceAtLeast(1.0)

                // Draw candles and volume bars
                window.forEachIndexed { idx, c ->
                    val cx = idx * slotWidth + slotWidth / 2f
                    val isUp = c.close >= c.open
                    val color = if (isUp) BullishGreen else BearishRed

                    val yHigh = yForPrice(c.high)
                    val yLow = yForPrice(c.low)
                    val yOpen = yForPrice(c.open)
                    val yClose = yForPrice(c.close)

                    drawLine(
                        color = color,
                        start = Offset(cx, yHigh),
                        end = Offset(cx, yLow),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    val topY = minOf(yOpen, yClose)
                    val bodyH = maxOf(2f, abs(yClose - yOpen))
                    drawRect(
                        color = color,
                        topLeft = Offset(cx - bodyWidth / 2f, topY),
                        size = Size(bodyWidth, bodyH)
                    )

                    val volBarH = ((c.volume / maxVol) * volHeight).toFloat().coerceAtLeast(2f)
                    drawRect(
                        color = color.copy(alpha = 0.45f),
                        topLeft = Offset(cx - bodyWidth / 2f, volTop + volHeight - volBarH),
                        size = Size(bodyWidth, volBarH)
                    )
                }

                // Draw MA7 and MA25 curves
                drawMaLine(ma7, startIdx, window.size, slotWidth, ::yForPrice, AmberWarning)
                drawMaLine(ma25, startIdx, window.size, slotWidth, ::yForPrice, InfoBlue)

                // Live price line + neon badge
                if (currentPrice > 0.0) {
                    val liveY = yForPrice(currentPrice).coerceIn(4f, candleAreaHeight - 4f)
                    drawLine(
                        color = NeonLime.copy(alpha = 0.85f),
                        start = Offset(0f, liveY),
                        end = Offset(priceAreaWidth, liveY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                    val badgeText = formatPrice(currentPrice)
                    val badgeStyle = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = ObsidianBg
                    )
                    val measured = textMeasurer.measure(badgeText, badgeStyle)
                    val padH = 4.dp.toPx()
                    val padV = 2.dp.toPx()
                    val bx = priceAreaWidth + 2.dp.toPx()
                    val by = (liveY - measured.size.height / 2f - padV).coerceIn(0f, candleAreaHeight - measured.size.height - padV * 2)
                    drawRoundRect(
                        color = NeonLime,
                        topLeft = Offset(bx, by),
                        size = Size(measured.size.width + padH * 2, measured.size.height + padV * 2),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawText(measured, topLeft = Offset(bx + padH, by + padV))
                }

                // Crosshair if user tapped a candle
                val selIdx = inspectedIndex
                if (selIdx != null && selIdx in window.indices) {
                    val selCandle = window[selIdx]
                    val cx = selIdx * slotWidth + slotWidth / 2f
                    val cy = yForPrice(selCandle.close)
                    drawLine(
                        color = TextPrimary.copy(alpha = 0.55f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 1f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                    drawLine(
                        color = TextPrimary.copy(alpha = 0.55f),
                        start = Offset(0f, cy),
                        end = Offset(priceAreaWidth, cy),
                        strokeWidth = 1f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                    drawCircle(
                        color = NeonLime,
                        radius = 4.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMaLine(
    maValues: List<Double?>,
    startIdx: Int,
    windowSize: Int,
    slotWidth: Float,
    yForPrice: (Double) -> Float,
    color: Color
) {
    val path = Path()
    var started = false
    for (i in 0 until windowSize) {
        val v = maValues.getOrNull(startIdx + i) ?: continue
        val x = i * slotWidth + slotWidth / 2f
        val y = yForPrice(v)
        if (!started) {
            path.moveTo(x, y)
            started = true
        } else {
            path.lineTo(x, y)
        }
    }
    if (started) {
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun computeSma(candles: List<Candle>, period: Int): List<Double?> {
    if (candles.isEmpty()) return emptyList()
    val result = MutableList<Double?>(candles.size) { null }
    var sum = 0.0
    for (i in candles.indices) {
        sum += candles[i].close
        if (i >= period) sum -= candles[i - period].close
        if (i >= period - 1) result[i] = sum / period
    }
    return result
}

@Composable
fun MiniSparkline(
    points: List<Double>,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor = if (isPositive) BullishGreen else BearishRed
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val min = points.minOrNull() ?: 0.0
        val max = points.maxOrNull() ?: 1.0
        val span = (max - min).coerceAtLeast(max * 0.0001)
        val stepX = size.width / (points.size - 1)
        val path = Path()
        points.forEachIndexed { idx, value ->
            val x = idx * stepX
            val y = size.height * (1f - ((value - min) / span).toFloat())
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun PortfolioDonutChart(
    slices: List<Pair<Color, Float>>,
    centerLabel: String,
    centerValue: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 14.dp.toPx()
            val total = slices.sumOf { it.second.toDouble() }.toFloat()
            if (total <= 0f) {
                drawArc(
                    color = SurfaceElevated,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeW)
                )
            } else {
                var startAngle = -90f
                slices.forEach { (color, value) ->
                    val sweep = (value / total) * 360f
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(centerValue, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        }
    }
}

@Composable
fun DeterministicQrCanvas(
    address: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(10.dp)
    ) {
        val grid = 21
        val cell = size.width / grid
        val hashSeed = address.hashCode()

        fun drawFinder(gx: Int, gy: Int) {
            drawRect(Color.Black, Offset(gx * cell, gy * cell), Size(7 * cell, 7 * cell))
            drawRect(Color.White, Offset((gx + 1) * cell, (gy + 1) * cell), Size(5 * cell, 5 * cell))
            drawRect(Color.Black, Offset((gx + 2) * cell, (gy + 2) * cell), Size(3 * cell, 3 * cell))
        }
        drawFinder(0, 0)
        drawFinder(grid - 7, 0)
        drawFinder(0, grid - 7)

        for (y in 0 until grid) {
            for (x in 0 until grid) {
                val inFinder = (x < 8 && y < 8) || (x >= grid - 8 && y < 8) || (x < 8 && y >= grid - 8)
                if (inFinder) continue
                val bit = ((hashSeed xor (x * 73856093) xor (y * 19349663) xor (address.getOrElse((x + y) % address.length.coerceAtLeast(1)) { '0' }.code)) and 1) == 0
                if (bit) {
                    drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell * 0.96f, cell * 0.96f))
                }
            }
        }
    }
}
