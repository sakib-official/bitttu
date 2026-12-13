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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OrderBookSnapshot
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BearishRedBg
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenBg
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

private data class DepthCurvePoint(
    val price: Double,
    val cumulativeQty: Double,
    val levelQty: Double,
    val isBid: Boolean
)

@Composable
fun DepthChartPanel(
    orderBook: OrderBookSnapshot?,
    baseAsset: String,
    lastPrice: Double,
    onPriceSelected: ((Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val depthModel = remember(orderBook, lastPrice) {
        val rawBids = orderBook?.bids.orEmpty().filter { it.price > 0.0 && it.quantity > 0.0 }
        val rawAsks = orderBook?.asks.orEmpty().filter { it.price > 0.0 && it.quantity > 0.0 }

        // Bids sorted from best (highest) outward to lowest price to accumulate, then reversed left->right
        val sortedBidsDesc = rawBids.sortedByDescending { it.price }
        var cumBid = 0.0
        val bidsAccumDesc = sortedBidsDesc.map { lvl ->
            cumBid += lvl.quantity
            DepthCurvePoint(
                price = lvl.price,
                cumulativeQty = cumBid,
                levelQty = lvl.quantity,
                isBid = true
            )
        }
        val bidPointsAsc = bidsAccumDesc.reversed()

        // Asks sorted from best (lowest) outward to highest price
        val sortedAsksAsc = rawAsks.sortedBy { it.price }
        var cumAsk = 0.0
        val askPointsAsc = sortedAsksAsc.map { lvl ->
            cumAsk += lvl.quantity
            DepthCurvePoint(
                price = lvl.price,
                cumulativeQty = cumAsk,
                levelQty = lvl.quantity,
                isBid = false
            )
        }

        val bestBid = sortedBidsDesc.firstOrNull()?.price ?: lastPrice
        val bestAsk = sortedAsksAsc.firstOrNull()?.price ?: lastPrice
        val midPrice = if (bestBid > 0.0 && bestAsk > 0.0) (bestBid + bestAsk) / 2.0 else lastPrice
        val spread = (bestAsk - bestBid).coerceAtLeast(0.0)
        val spreadPct = if (midPrice > 0.0) (spread / midPrice) * 100.0 else 0.0

        val minBidPrice = bidPointsAsc.firstOrNull()?.price ?: (midPrice * 0.995)
        val maxAskPrice = askPointsAsc.lastOrNull()?.price ?: (midPrice * 1.005)
        val maxSpan = maxOf(
            abs(midPrice - minBidPrice),
            abs(maxAskPrice - midPrice),
            midPrice * 0.001,
            1e-6
        )
        val maxCumQty = maxOf(cumBid, cumAsk, 0.0001)
        val totalVol = (cumBid + cumAsk).coerceAtLeast(0.0001)
        val bidRatio = (cumBid / totalVol).toFloat().coerceIn(0.05f, 0.95f)

        DepthChartComputed(
            bidPoints = bidPointsAsc,
            askPoints = askPointsAsc,
            allPoints = bidPointsAsc + askPointsAsc,
            midPrice = midPrice,
            minAxisPrice = midPrice - maxSpan,
            maxAxisPrice = midPrice + maxSpan,
            maxSpan = maxSpan,
            maxCumQty = maxCumQty,
            totalBidQty = cumBid,
            totalAskQty = cumAsk,
            bidRatio = bidRatio,
            spread = spread,
            spreadPct = spreadPct
        )
    }

    var inspectedPoint by remember(orderBook?.symbol) { mutableStateOf<DepthCurvePoint?>(null) }

    val bidBrush = remember {
        Brush.verticalGradient(
            listOf(BullishGreen.copy(alpha = 0.36f), BullishGreen.copy(alpha = 0.03f))
        )
    }
    val askBrush = remember {
        Brush.verticalGradient(
            listOf(BearishRed.copy(alpha = 0.36f), BearishRed.copy(alpha = 0.03f))
        )
    }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }

    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("depth_chart_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Liquidity Imbalance Header & Spread
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Bids ${(depthModel.bidRatio * 100f).let { "%.1f".format(it) }}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = BullishGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${formatQuantity(depthModel.totalBidQty)} $baseAsset",
                        style = MonoPriceSmall,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, HairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Spread", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontSize = 10.sp)
                        Text(
                            text = "${formatPrice(depthModel.spread)} (${"%.2f".format(depthModel.spreadPct)}%)",
                            style = MonoPriceSmall,
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Asks ${((1f - depthModel.bidRatio) * 100f).let { "%.1f".format(it) }}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = BearishRed,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${formatQuantity(depthModel.totalAskQty)} $baseAsset",
                        style = MonoPriceSmall,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            // Liquidity Ratio Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ObsidianBg)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(depthModel.bidRatio)
                        .background(BullishGreen)
                )
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f - depthModel.bidRatio)
                        .background(BearishRed)
                )
            }

            // Selected / Crosshair Inspection HUD
            val activeInspect = inspectedPoint
            if (activeInspect != null) {
                val sideBg = if (activeInspect.isBid) BullishGreenBg else BearishRedBg
                val sideFg = if (activeInspect.isBid) BullishGreen else BearishRed
                val distPct = if (depthModel.midPrice > 0.0) {
                    ((activeInspect.price - depthModel.midPrice) / depthModel.midPrice) * 100.0
                } else 0.0
                Surface(
                    color = ObsidianBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, sideFg.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(color = sideBg, shape = RoundedCornerShape(5.dp)) {
                                Text(
                                    text = if (activeInspect.isBid) "BID" else "ASK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sideFg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "$${formatPrice(activeInspect.price)} (${formatSignedPercent(distPct)})",
                                    style = MonoPriceSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Depth: ${formatQuantity(activeInspect.cumulativeQty)} $baseAsset • ${formatCompactUsd(activeInspect.cumulativeQty * activeInspect.price)}",
                                    style = MonoPriceSmall,
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        if (onPriceSelected != null) {
                            Surface(
                                color = SurfaceElevated,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.65f)),
                                modifier = Modifier.clickable { onPriceSelected(activeInspect.price) }
                            ) {
                                Text(
                                    text = "Use Price",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonLime,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Drag or tap across the depth curve to inspect cumulative bid/ask liquidity",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            // Depth Staircase Chart Canvas
            if (depthModel.bidPoints.isEmpty() && depthModel.askPoints.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Syncing live order book depth...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg)
                        .padding(top = 10.dp, bottom = 6.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(depthModel) {
                                fun pickPointAtX(xPos: Float) {
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val ratio = (xPos / w).coerceIn(0f, 1f)
                                    val targetPrice = depthModel.minAxisPrice + ratio * (2.0 * depthModel.maxSpan)
                                    val nearest = depthModel.allPoints.minByOrNull { abs(it.price - targetPrice) }
                                    inspectedPoint = nearest
                                }
                                detectTapGestures { offset ->
                                    pickPointAtX(offset.x)
                                }
                            }
                            .pointerInput(depthModel) {
                                fun pickPointAtX(xPos: Float) {
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val ratio = (xPos / w).coerceIn(0f, 1f)
                                    val targetPrice = depthModel.minAxisPrice + ratio * (2.0 * depthModel.maxSpan)
                                    val nearest = depthModel.allPoints.minByOrNull { abs(it.price - targetPrice) }
                                    inspectedPoint = nearest
                                }
                                detectDragGestures(
                                    onDragStart = { offset -> pickPointAtX(offset.x) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        pickPointAtX(change.position.x)
                                    }
                                )
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val bottomY = h
                        val topPad = 6f
                        val usableH = (bottomY - topPad).coerceAtLeast(1f)

                        fun priceToX(p: Double): Float {
                            val norm = ((p - depthModel.minAxisPrice) / (2.0 * depthModel.maxSpan)).coerceIn(0.0, 1.0)
                            return (norm * w).toFloat()
                        }

                        fun qtyToY(q: Double): Float {
                            val norm = (q / depthModel.maxCumQty).coerceIn(0.0, 1.0)
                            return (bottomY - norm * usableH).toFloat()
                        }

                        // Horizontal Gridlines
                        for (i in 1..3) {
                            val gy = topPad + usableH * (i / 4f)
                            drawLine(
                                color = HairlineBorder.copy(alpha = 0.6f),
                                start = Offset(0f, gy),
                                end = Offset(w, gy),
                                strokeWidth = 1f
                            )
                        }

                        // Center Mid-Price Line
                        val midX = w / 2f
                        drawLine(
                            color = TextMuted.copy(alpha = 0.65f),
                            start = Offset(midX, 0f),
                            end = Offset(midX, bottomY),
                            strokeWidth = 1.5f,
                            pathEffect = dashEffect
                        )

                        // Bid Staircase Curve (Left Side)
                        if (depthModel.bidPoints.isNotEmpty()) {
                            val bidStroke = Path()
                            val bidFill = Path()
                            val first = depthModel.bidPoints.first()
                            val startX = 0f
                            val firstY = qtyToY(first.cumulativeQty)

                            bidStroke.moveTo(startX, firstY)
                            bidFill.moveTo(startX, bottomY)
                            bidFill.lineTo(startX, firstY)

                            var prevY = firstY
                            depthModel.bidPoints.forEach { pt ->
                                val px = priceToX(pt.price)
                                val py = qtyToY(pt.cumulativeQty)
                                bidStroke.lineTo(px, prevY)
                                bidStroke.lineTo(px, py)
                                bidFill.lineTo(px, prevY)
                                bidFill.lineTo(px, py)
                                prevY = py
                            }
                            val lastBidX = priceToX(depthModel.bidPoints.last().price)
                            bidStroke.lineTo(lastBidX, bottomY)
                            bidFill.lineTo(lastBidX, bottomY)
                            bidFill.close()

                            drawPath(bidFill, brush = bidBrush)
                            drawPath(
                                bidStroke,
                                color = BullishGreen,
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        // Ask Staircase Curve (Right Side)
                        if (depthModel.askPoints.isNotEmpty()) {
                            val askStroke = Path()
                            val askFill = Path()
                            val first = depthModel.askPoints.first()
                            val firstX = priceToX(first.price)
                            val firstY = qtyToY(first.cumulativeQty)

                            askStroke.moveTo(firstX, bottomY)
                            askStroke.lineTo(firstX, firstY)
                            askFill.moveTo(firstX, bottomY)
                            askFill.lineTo(firstX, firstY)

                            var prevY = firstY
                            depthModel.askPoints.forEach { pt ->
                                val px = priceToX(pt.price)
                                val py = qtyToY(pt.cumulativeQty)
                                askStroke.lineTo(px, prevY)
                                askStroke.lineTo(px, py)
                                askFill.lineTo(px, prevY)
                                askFill.lineTo(px, py)
                                prevY = py
                            }
                            askStroke.lineTo(w, prevY)
                            askFill.lineTo(w, prevY)
                            askFill.lineTo(w, bottomY)
                            askFill.close()

                            drawPath(askFill, brush = askBrush)
                            drawPath(
                                askStroke,
                                color = BearishRed,
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        // Inspected Crosshair Dot
                        inspectedPoint?.let { pt ->
                            val cx = priceToX(pt.price)
                            val cy = qtyToY(pt.cumulativeQty)
                            val dotColor = if (pt.isBid) BullishGreen else BearishRed
                            drawLine(
                                color = dotColor.copy(alpha = 0.55f),
                                start = Offset(cx, 0f),
                                end = Offset(cx, bottomY),
                                strokeWidth = 1.5f,
                                pathEffect = dashEffect
                            )
                            drawCircle(color = dotColor.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(color = dotColor, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
                        }
                    }

                    // Y-Axis Max Depth Tag
                    Text(
                        text = "Max ${formatQuantity(depthModel.maxCumQty)} $baseAsset",
                        style = MonoPriceSmall,
                        fontSize = 10.sp,
                        color = TextMuted,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 8.dp, top = 2.dp)
                    )
                }

                // Price X-Axis Footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatPrice(depthModel.minAxisPrice),
                        style = MonoPriceSmall,
                        fontSize = 10.sp,
                        color = BullishGreen
                    )
                    Text(
                        text = "Mid ${formatPrice(depthModel.midPrice)}",
                        style = MonoPriceSmall,
                        fontSize = 10.sp,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = formatPrice(depthModel.maxAxisPrice),
                        style = MonoPriceSmall,
                        fontSize = 10.sp,
                        color = BearishRed
                    )
                }
            }
        }
    }
}

private data class DepthChartComputed(
    val bidPoints: List<DepthCurvePoint>,
    val askPoints: List<DepthCurvePoint>,
    val allPoints: List<DepthCurvePoint>,
    val midPrice: Double,
    val minAxisPrice: Double,
    val maxAxisPrice: Double,
    val maxSpan: Double,
    val maxCumQty: Double,
    val totalBidQty: Double,
    val totalAskQty: Double,
    val bidRatio: Float,
    val spread: Double,
    val spreadPct: Double
)
