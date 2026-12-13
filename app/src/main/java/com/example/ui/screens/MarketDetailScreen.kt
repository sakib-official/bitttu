package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Candle
import com.example.data.model.ExchangeCatalog
import com.example.data.model.KlineInterval
import com.example.data.model.MarketTicker
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.RecentTrade
import com.example.ui.components.CoinAvatarBadge
import com.example.ui.components.DepthChartPanel
import com.example.ui.components.OrderBookPanel
import com.example.ui.components.UltraKlineChart
import com.example.ui.components.formatCompactUsd
import com.example.ui.components.formatPrice
import com.example.ui.components.formatQuantity
import com.example.ui.components.formatSignedPercent
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceLarge
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MarketDetailScreen(
    ticker: MarketTicker,
    candles: List<Candle>,
    selectedInterval: KlineInterval,
    orderBook: OrderBookSnapshot?,
    recentTrades: List<RecentTrade>,
    isFavorite: Boolean,
    activeCoinAlertCount: Int = 0,
    onSelectInterval: (KlineInterval) -> Unit,
    onToggleFavorite: () -> Unit,
    onCreatePriceAlert: () -> Unit = {},
    onBack: () -> Unit,
    onTradeBuyOrLong: (isFutures: Boolean) -> Unit,
    onTradeSellOrShort: (isFutures: Boolean) -> Unit
) {
    BackHandler(onBack = onBack)

    var subTab by remember { mutableIntStateOf(0) } // 0=Order Book, 1=Recent Trades
    val isPos = ticker.priceChangePercent >= 0
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                CoinAvatarBadge(asset = ticker.baseAsset, size = 34.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("${ticker.baseAsset}/USDT", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    val coinName = ExchangeCatalog.assetSpec(ticker.baseAsset).name
                    Text("$coinName • Perpetual Max ${ticker.maxLeverage}x", style = MaterialTheme.typography.labelSmall, color = NeonLime)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCreatePriceAlert) {
                    BadgedBox(
                        badge = {
                            if (activeCoinAlertCount > 0) {
                                Badge(containerColor = NeonLime, contentColor = com.example.ui.theme.OnNeonLime) {
                                    Text(activeCoinAlertCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (activeCoinAlertCount > 0) Icons.Filled.NotificationsActive else Icons.Filled.AddAlert,
                            contentDescription = "Set Price Alert",
                            tint = if (activeCoinAlertCount > 0) NeonLime else TextPrimary
                        )
                    }
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) AmberWarning else TextSecondary
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            // Price & 24h Stats Header
            Surface(
                color = SurfaceDark,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = formatPrice(ticker.lastPrice),
                            style = MonoPriceLarge,
                            color = if (isPos) BullishGreen else BearishRed
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("$${formatPrice(ticker.lastPrice)}  ", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Surface(
                                color = if (isPos) com.example.ui.theme.BullishGreenBg else com.example.ui.theme.BearishRedBg,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = formatSignedPercent(ticker.priceChangePercent),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPos) BullishGreen else BearishRed,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        StatMini("24h High", formatPrice(ticker.high24h))
                        StatMini("24h Low", formatPrice(ticker.low24h))
                        StatMini("24h Vol", formatCompactUsd(ticker.quoteVolume24h))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Interval selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KlineInterval.entries.forEach { interval ->
                    val selected = interval == selectedInterval
                    Surface(
                        color = if (selected) SurfaceElevated else Color.Transparent,
                        shape = RoundedCornerShape(6.dp),
                        border = if (selected) BorderStroke(1.dp, NeonLime.copy(alpha = 0.6f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectInterval(interval) }
                    ) {
                        Text(
                            text = interval.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) NeonLime else TextSecondary,
                            modifier = Modifier.padding(vertical = 6.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            UltraKlineChart(
                candles = candles,
                currentPrice = ticker.lastPrice
            )

            Spacer(Modifier.height(12.dp))

            // Order Book / Depth Chart / Recent Trades Tabs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Order Book", "Depth Chart", "Market Trades").forEachIndexed { idx, label ->
                    val active = idx == subTab
                    Surface(
                        color = if (active) SurfaceElevated else SurfaceDark,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (active) NeonLime else HairlineBorder),
                        modifier = Modifier.clickable { subTab = idx }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (active) NeonLime else TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (subTab == 0) {
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OrderBookPanel(
                        orderBook = orderBook,
                        lastPrice = ticker.lastPrice,
                        isPositive = isPos,
                        rowsPerSide = 6,
                        onPriceClick = {},
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else if (subTab == 1) {
                DepthChartPanel(
                    orderBook = orderBook,
                    baseAsset = ticker.baseAsset,
                    lastPrice = ticker.lastPrice
                )
            } else {
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Time", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text("Price(USDT)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text("Amount", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        recentTrades.take(15).forEach { trade ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(timeFormatter.format(Date(trade.timeMillis)), style = MonoPriceSmall, color = TextSecondary)
                                Text(
                                    text = formatPrice(trade.price),
                                    style = MonoPriceSmall,
                                    color = if (trade.isBuyerMaker) BearishRed else BullishGreen
                                )
                                Text(formatQuantity(trade.quantity), style = MonoPriceSmall, color = TextPrimary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Bottom Trade CTA Bar
        Surface(
            color = SurfaceDark,
            border = BorderStroke(1.dp, HairlineBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onTradeBuyOrLong(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = BullishGreen, contentColor = TextPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text("Buy Spot", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onTradeBuyOrLong(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = com.example.ui.theme.OnNeonLime),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text("Futures", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onTradeSellOrShort(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = BearishRed, contentColor = TextPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text("Sell", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatMini(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = MonoPriceSmall, color = TextPrimary)
    }
}
