package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PortfolioHistoryPoint
import com.example.data.model.PortfolioPerformanceSummary
import com.example.data.model.PortfolioRange
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BearishRedBg
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenBg
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MonoPriceLarge
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun PortfolioPerformanceCard(
    summary: PortfolioPerformanceSummary,
    selectedRange: PortfolioRange,
    isLoading: Boolean,
    hideBalances: Boolean,
    onSelectRange: (PortfolioRange) -> Unit,
    onDepositClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var inspectedIndex by remember(selectedRange, summary.points.size) { mutableStateOf<Int?>(null) }
    var showBtcBenchmark by remember { mutableStateOf(false) }

    val points = summary.points
    val activeIdx = inspectedIndex?.coerceIn(0, (points.size - 1).coerceAtLeast(0))
    val activePoint = activeIdx?.let { points.getOrNull(it) }

    val isPositive = summary.deltaUsdt >= 0.0
    val trendColor = if (isPositive) BullishGreen else BearishRed
    val trendBg = if (isPositive) BullishGreenBg else BearishRedBg
    val lineColor = if (summary.isMarketReferenceOnly) NeonLime else trendColor

    val displayHeadlineValue = activePoint?.netWorthUsdt ?: summary.endValue
    val activeDeltaUsdt = if (activePoint != null) activePoint.netWorthUsdt - summary.startValue else summary.deltaUsdt
    val activeDeltaPct = if (activePoint != null && summary.startValue > 0.01) {
        ((activePoint.netWorthUsdt - summary.startValue) / summary.startValue) * 100.0
    } else {
        summary.deltaPercent
    }
    val activePositive = activeDeltaUsdt >= 0.0
    val activeBadgeColor = if (activePositive) BullishGreen else BearishRed
    val activeBadgeBg = if (activePositive) BullishGreenBg else BearishRedBg

    val textMeasurer = rememberTextMeasurer()
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }

    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("portfolio_performance_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Title + 7D / 30D / 1Y Selector Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (isPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = null,
                            tint = lineColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (summary.isMarketReferenceOnly) "Market Growth Reference" else "Net Worth Performance",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = if (summary.isMarketReferenceOnly) {
                            "Live BTC/USDT ${selectedRange.label} index • Deposit to track your equity"
                        } else {
                            "${selectedRange.label} historical portfolio valuation"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                // Range Switcher (7D / 30D / 1Y)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PortfolioRange.entries.forEach { range ->
                        val active = range == selectedRange
                        Surface(
                            color = if (active) NeonLime else Color.Transparent,
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .clickable {
                                    inspectedIndex = null
                                    onSelectRange(range)
                                }
                                .testTag("portfolio_range_${range.label.lowercase()}")
                        ) {
                            Text(
                                text = range.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) OnNeonLime else TextSecondary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Headline Value + Period Delta + vs BTC Benchmark Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = when {
                            hideBalances && !summary.isMarketReferenceOnly -> "******"
                            else -> "$${"%,.2f".format(displayHeadlineValue)}"
                        },
                        style = MonoPriceLarge,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = activeBadgeBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            val sign = if (activeDeltaUsdt >= 0) "+" else "-"
                            val formattedDelta = if (hideBalances && !summary.isMarketReferenceOnly) {
                                "${if (activeDeltaPct >= 0) "+" else ""}${"%.2f".format(activeDeltaPct)}%"
                            } else {
                                "$sign$${"%,.2f".format(abs(activeDeltaUsdt))} (${formatSignedPercent(activeDeltaPct)})"
                            }
                            Text(
                                text = formattedDelta,
                                style = MonoPriceSmall,
                                color = activeBadgeColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = if (activePoint != null) {
                                formatAxisPointDate(activePoint.timestampMillis, selectedRange)
                            } else {
                                "${selectedRange.label} Change"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                if (!summary.isMarketReferenceOnly) {
                    Surface(
                        color = if (showBtcBenchmark) InfoBlue.copy(alpha = 0.16f) else ObsidianBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (showBtcBenchmark) InfoBlue else HairlineBorder),
                        modifier = Modifier
                            .clickable { showBtcBenchmark = !showBtcBenchmark }
                            .testTag("portfolio_vs_btc_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (showBtcBenchmark) InfoBlue else TextMuted)
                            )
                            Text(
                                text = "vs BTC",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showBtcBenchmark) InfoBlue else TextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else if (onDepositClick != null) {
                    Surface(
                        color = NeonLime.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.55f)),
                        modifier = Modifier.clickable(onClick = onDepositClick)
                    ) {
                        Text(
                            text = "Deposit",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonLime,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Area Chart Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(184.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBg)
                    .padding(top = 10.dp, bottom = 6.dp, start = 6.dp, end = 6.dp)
            ) {
                if (points.size < 2) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (isLoading) {
                            CircularProgressIndicator(color = NeonLime, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                        } else {
                            Text("Loading historical performance...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(points.size, selectedRange) {
                                fun pickIndex(xPos: Float) {
                                    val chartW = (size.width * 0.80f).coerceAtLeast(1f)
                                    val frac = (xPos / chartW).coerceIn(0f, 1f)
                                    inspectedIndex = (frac * (points.size - 1)).toInt().coerceIn(0, points.lastIndex)
                                }
                                detectTapGestures { offset ->
                                    val chartW = (size.width * 0.80f).coerceAtLeast(1f)
                                    val frac = (offset.x / chartW).coerceIn(0f, 1f)
                                    val tappedIdx = (frac * (points.size - 1)).toInt().coerceIn(0, points.lastIndex)
                                    inspectedIndex = if (inspectedIndex == tappedIdx) null else tappedIdx
                                }
                            }
                            .pointerInput(points.size, selectedRange) {
                                fun pickIndex(xPos: Float) {
                                    val chartW = (size.width * 0.80f).coerceAtLeast(1f)
                                    val frac = (xPos / chartW).coerceIn(0f, 1f)
                                    inspectedIndex = (frac * (points.size - 1)).toInt().coerceIn(0, points.lastIndex)
                                }
                                detectDragGestures(
                                    onDragStart = { offset -> pickIndex(offset.x) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        pickIndex(change.position.x)
                                    }
                                )
                            }
                    ) {
                        val chartW = size.width * 0.80f
                        val labelX = chartW + 6.dp.toPx()
                        val topPad = 8.dp.toPx()
                        val bottomPad = 8.dp.toPx()
                        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                        val allValues = buildList {
                            points.forEach { pt ->
                                add(pt.netWorthUsdt)
                                if (showBtcBenchmark && !summary.isMarketReferenceOnly) {
                                    add(pt.btcBenchmarkIndexedUsdt)
                                }
                            }
                        }
                        val minVal = allValues.minOrNull() ?: 0.0
                        val maxVal = allValues.maxOrNull() ?: 1.0
                        val rawSpan = maxVal - minVal
                        val pad = if (rawSpan < maxOf(1.0, maxVal * 0.002)) maxOf(5.0, maxVal * 0.03) else rawSpan * 0.14
                        val axisMin = (minVal - pad).coerceAtLeast(0.0)
                        val axisMax = maxVal + pad
                        val axisSpan = (axisMax - axisMin).coerceAtLeast(1e-4)

                        fun yForValue(v: Double): Float {
                            val norm = ((v - axisMin) / axisSpan).coerceIn(0.0, 1.0)
                            return (topPad + usableH * (1.0 - norm)).toFloat()
                        }

                        fun xForIndex(i: Int): Float {
                            val denom = (points.size - 1).coerceAtLeast(1)
                            return (i.toFloat() / denom.toFloat()) * chartW
                        }

                        // Horizontal Gridlines + Right Y-Axis USD Labels
                        val axisStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = TextMuted
                        )
                        for (step in 0..2) {
                            val frac = step / 2f
                            val gy = topPad + usableH * frac
                            drawLine(
                                color = HairlineBorder.copy(alpha = 0.65f),
                                start = Offset(0f, gy),
                                end = Offset(chartW, gy),
                                strokeWidth = 1f,
                                pathEffect = dashEffect
                            )
                            val priceAtLine = axisMax - (axisSpan * frac)
                            val label = if (hideBalances && !summary.isMarketReferenceOnly) "***" else formatCompactCurrency(priceAtLine)
                            val measured = textMeasurer.measure(label, axisStyle)
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(
                                    labelX,
                                    (gy - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
                                )
                            )
                        }

                        // Baseline (Starting Value) Dashed Reference
                        val startY = yForValue(summary.startValue)
                        drawLine(
                            color = TextMuted.copy(alpha = 0.35f),
                            start = Offset(0f, startY),
                            end = Offset(chartW, startY),
                            strokeWidth = 1f,
                            pathEffect = dashEffect
                        )

                        // Optional BTC Benchmark Dashed Curve
                        if (showBtcBenchmark && !summary.isMarketReferenceOnly) {
                            val btcPath = buildSmoothCurvePath(
                                points = points,
                                valueSelector = { it.btcBenchmarkIndexedUsdt },
                                xForIndex = ::xForIndex,
                                yForValue = ::yForValue
                            )
                            drawPath(
                                path = btcPath,
                                color = InfoBlue.copy(alpha = 0.85f),
                                style = Stroke(
                                    width = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                                )
                            )
                        }

                        // Primary Net Worth Smooth Curve + Area Fill
                        val strokePath = buildSmoothCurvePath(
                            points = points,
                            valueSelector = { it.netWorthUsdt },
                            xForIndex = ::xForIndex,
                            yForValue = ::yForValue
                        )
                        val fillPath = Path().apply {
                            addPath(strokePath)
                            lineTo(xForIndex(points.lastIndex), topPad + usableH)
                            lineTo(0f, topPad + usableH)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(lineColor.copy(alpha = 0.34f), lineColor.copy(alpha = 0.02f)),
                                startY = topPad,
                                endY = topPad + usableH
                            )
                        )
                        drawPath(
                            path = strokePath,
                            color = lineColor,
                            style = Stroke(
                                width = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // End Point Marker (when not scrubbing) or Active Crosshair Marker
                        val sel = activeIdx ?: points.lastIndex
                        val selPoint = points[sel]
                        val cx = xForIndex(sel)
                        val cy = yForValue(selPoint.netWorthUsdt)

                        if (activeIdx != null) {
                            drawLine(
                                color = TextPrimary.copy(alpha = 0.45f),
                                start = Offset(cx, topPad),
                                end = Offset(cx, topPad + usableH),
                                strokeWidth = 1.2f,
                                pathEffect = dashEffect
                            )
                        }
                        drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = Offset(cx, cy))
                        drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(cx, cy))
                    }

                    if (isLoading) {
                        CircularProgressIndicator(
                            color = NeonLime,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .size(14.dp)
                        )
                    }
                }
            }

            // X-Axis Time Labels
            if (points.size >= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatAxisPointDate(points.first().timestampMillis, selectedRange),
                        style = MonoPriceSmall,
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                    Text(
                        text = formatAxisPointDate(points[points.size / 2].timestampMillis, selectedRange),
                        style = MonoPriceSmall,
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                    Text(
                        text = "Now",
                        style = MonoPriceSmall,
                        fontSize = 10.sp,
                        color = NeonLime,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            HorizontalDivider(color = HairlineBorder)

            // Period Summary Stats Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PortfolioStatCell(
                    label = "${selectedRange.label} High",
                    value = if (hideBalances && !summary.isMarketReferenceOnly) "***" else "$${"%,.2f".format(summary.periodHigh)}",
                    color = BullishGreen
                )
                PortfolioStatCell(
                    label = "${selectedRange.label} Low",
                    value = if (hideBalances && !summary.isMarketReferenceOnly) "***" else "$${"%,.2f".format(summary.periodLow)}",
                    color = BearishRed
                )
                PortfolioStatCell(
                    label = "BTC ${selectedRange.label}",
                    value = formatSignedPercent(summary.btcDeltaPercent),
                    color = if (summary.btcDeltaPercent >= 0) BullishGreen else BearishRed,
                    alignEnd = true
                )
            }
        }
    }
}

@Composable
private fun PortfolioStatCell(
    label: String,
    value: String,
    color: Color,
    alignEnd: Boolean = false
) {
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MonoPriceSmall, color = color, fontWeight = FontWeight.SemiBold)
    }
}

private fun buildSmoothCurvePath(
    points: List<PortfolioHistoryPoint>,
    valueSelector: (PortfolioHistoryPoint) -> Double,
    xForIndex: (Int) -> Float,
    yForValue: (Double) -> Float
): Path {
    val path = Path()
    if (points.isEmpty()) return path
    var prevX = xForIndex(0)
    var prevY = yForValue(valueSelector(points[0]))
    path.moveTo(prevX, prevY)

    for (i in 1 until points.size) {
        val x = xForIndex(i)
        val y = yForValue(valueSelector(points[i]))
        val midX = (prevX + x) / 2f
        path.cubicTo(midX, prevY, midX, y, x, y)
        prevX = x
        prevY = y
    }
    return path
}

private fun formatAxisPointDate(epochMillis: Long, range: PortfolioRange): String {
    if (epochMillis <= 0L) return ""
    val pattern = when (range) {
        PortfolioRange.D7 -> "MMM d, HH:mm"
        PortfolioRange.D30 -> "MMM d"
        PortfolioRange.Y1 -> "MMM yyyy"
    }
    val sdf = SimpleDateFormat(pattern, Locale.US)
    return sdf.format(Date(epochMillis))
}

private fun formatCompactCurrency(value: Double): String = when {
    value >= 1_000_000.0 -> "$${"%.1f".format(value / 1_000_000.0)}M"
    value >= 10_000.0 -> "$${"%.1f".format(value / 1_000.0)}K"
    value >= 1_000.0 -> "$${"%,.0f".format(value)}"
    value >= 10.0 -> "$${"%.1f".format(value)}"
    else -> "$${"%.2f".format(value)}"
}
