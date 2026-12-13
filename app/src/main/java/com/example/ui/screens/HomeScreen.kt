package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ExchangeCatalog
import com.example.data.model.KycStatus
import com.example.data.model.MarketTicker
import com.example.ui.components.CoinAvatarBadge
import com.example.ui.components.KycStatusPill
import com.example.ui.components.MiniSparkline
import com.example.ui.components.formatCompactUsd
import com.example.ui.components.formatPrice
import com.example.ui.components.formatSignedPercent
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BearishRedBg
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenBg
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceLarge
import com.example.ui.theme.MonoPriceMedium
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    displayName: String,
    kycStatus: KycStatus,
    totalEquityUsdt: Double,
    hideBalances: Boolean,
    pendingAdminCount: Int,
    unreadAlertCount: Int = 0,
    tickers: List<MarketTicker>,
    isLiveConnected: Boolean,
    onToggleHideBalances: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenKyc: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenAlerts: () -> Unit = {},
    onOpenDeposit: () -> Unit,
    onOpenWithdraw: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenSpotTrade: () -> Unit,
    onOpenFuturesTrade: () -> Unit,
    onOpenCopyTrade: () -> Unit,
    onTickerClick: (MarketTicker) -> Unit
) {
    var selectedListTab by remember { mutableIntStateOf(0) }
    val listTabs = listOf("Hot", "Gainers", "Losers", "24h Vol")
    val btcPrice = tickers.firstOrNull { it.symbol == "BTCUSDT" }?.lastPrice ?: 95000.0
    val btcEquiv = if (btcPrice > 0.0) totalEquityUsdt / btcPrice else 0.0

    val displayedTickers = remember(tickers, selectedListTab) {
        when (selectedListTab) {
            1 -> tickers.sortedByDescending { it.priceChangePercent }
            2 -> tickers.sortedBy { it.priceChangePercent }
            3 -> tickers.sortedByDescending { it.quoteVolume24h }
            else -> tickers
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Utility Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onOpenProfile,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated)
                        .testTag("home_profile_button")
                ) {
                    Icon(Icons.Filled.Person, contentDescription = "Account Profile", tint = NeonLime)
                }

                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable(onClick = onOpenSearch)
                        .testTag("home_search_bar")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search markets", tint = TextSecondary, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Search pairs...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                KycStatusPill(status = kycStatus, onClick = onOpenKyc)

                IconButton(
                    onClick = onOpenAlerts,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated)
                        .testTag("home_alerts_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadAlertCount > 0) {
                                Badge(containerColor = NeonLime, contentColor = OnNeonLime) {
                                    Text(unreadAlertCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Notifications, contentDescription = "Price Alerts & Notifications", tint = TextPrimary)
                    }
                }

                IconButton(
                    onClick = onOpenAdmin,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated)
                        .testTag("home_admin_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (pendingAdminCount > 0) {
                                Badge(containerColor = NeonLime, contentColor = OnNeonLime) {
                                    Text(pendingAdminCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = "Admin Review", tint = TextPrimary)
                    }
                }
            }
        }

        // Balance Hero Card
        item {
            Surface(
                color = SurfaceDark,
                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    SurfaceElevated,
                                    SurfaceDark,
                                    ObsidianBg.copy(alpha = 0.95f)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CoinAvatarBadge(asset = "USDT", size = 20.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Total Est. Assets (USDT)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Spacer(Modifier.width(4.dp))
                                IconButton(
                                    onClick = onToggleHideBalances,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = if (hideBalances) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle balance visibility",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Surface(
                                color = if (isLiveConnected) BullishGreenBg else SurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isLiveConnected) BullishGreen.copy(alpha = 0.4f) else HairlineBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isLiveConnected) BullishGreen else TextSecondary)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (isLiveConnected) "LIVE" else "SYNCING",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLiveConnected) BullishGreen else TextSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (hideBalances) "******" else "$${"%,.2f".format(totalEquityUsdt)}",
                            style = MonoPriceLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (hideBalances) "≈ *** BTC" else "≈ ${"%.5f".format(btcEquiv)} BTC  •  $displayName",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenDeposit,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("home_deposit_button")
                            ) {
                                Text("Deposit", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenWithdraw,
                                border = BorderStroke(1.dp, HairlineBorder),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("home_withdraw_button")
                            ) {
                                Text("Withdraw", color = TextPrimary, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenTransfer,
                                border = BorderStroke(1.dp, HairlineBorder),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("home_transfer_button")
                            ) {
                                Text("Transfer", color = TextPrimary, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Strip (Bitunix signature shortcuts)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                QuickShortcutItem(Icons.Filled.ArrowDownward, "Deposit", onOpenDeposit)
                QuickShortcutItem(Icons.Filled.CandlestickChart, "Spot", onOpenSpotTrade)
                QuickShortcutItem(Icons.Filled.AccountBalanceWallet, "Futures", onOpenFuturesTrade)
                QuickShortcutItem(Icons.Filled.GroupAdd, "Copy", onOpenCopyTrade)
                QuickShortcutItem(Icons.Filled.VerifiedUser, "KYC", onOpenKyc)
                QuickShortcutItem(Icons.Filled.SwapHoriz, "Transfer", onOpenTransfer)
            }
        }

        // Top 3 Spotlight Coins with Vector Symbols
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tickers.take(3).forEach { spot ->
                    val isPos = spot.priceChangePercent >= 0
                    Surface(
                        color = SurfaceDark,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onTickerClick(spot) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CoinAvatarBadge(asset = spot.baseAsset, size = 22.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = spot.baseAsset,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "$${formatPrice(spot.lastPrice)}",
                                style = MonoPriceMedium,
                                color = TextPrimary,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatSignedPercent(spot.priceChangePercent),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPos) BullishGreen else BearishRed,
                                    fontWeight = FontWeight.Bold
                                )
                                MiniSparkline(
                                    points = spot.sparkline,
                                    isPositive = isPos,
                                    modifier = Modifier
                                        .width(34.dp)
                                        .height(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Featured Bitunix Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenCopyTrade)
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_exchange_1797080825924,
                    contentDescription = "Bitunix Futures & Copy Trading Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.92f), Color.Transparent)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(14.dp)
                ) {
                    Text("PERPETUALS & COPY TRADING", style = MaterialTheme.typography.labelSmall, color = NeonLime)
                    Spacer(Modifier.height(2.dp))
                    Text("Up to 125x Leverage • Mirror Elite Traders", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("Zero-fee Spot ↔ Futures transfer", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        // Market Tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listTabs.forEachIndexed { idx, label ->
                    val selected = idx == selectedListTab
                    Surface(
                        color = if (selected) SurfaceElevated else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                        border = if (selected) BorderStroke(1.dp, NeonLime.copy(alpha = 0.5f)) else null,
                        modifier = Modifier.clickable { selectedListTab = idx }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) NeonLime else TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Ticker rows
        items(displayedTickers, key = { it.symbol }) { ticker ->
            MarketTickerRow(ticker = ticker, onClick = { onTickerClick(ticker) })
        }
    }
}

@Composable
private fun QuickShortcutItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.size(46.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = NeonLime, modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
fun MarketTickerRow(
    ticker: MarketTicker,
    onClick: () -> Unit
) {
    val isPositive = ticker.priceChangePercent >= 0
    val coinName = ExchangeCatalog.assetSpec(ticker.baseAsset).name
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("ticker_row_${ticker.symbol}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoinAvatarBadge(asset = ticker.baseAsset, size = 38.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1.25f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ticker.baseAsset,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text("/USDT", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Text(
                    text = "$coinName • ${formatCompactUsd(ticker.quoteVolume24h)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1
                )
            }

            MiniSparkline(
                points = ticker.sparkline,
                isPositive = isPositive,
                modifier = Modifier
                    .width(54.dp)
                    .height(26.dp)
            )
            Spacer(Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(0.95f)) {
                Text(
                    text = formatPrice(ticker.lastPrice),
                    style = MonoPriceMedium,
                    color = TextPrimary
                )
                Text(
                    text = "$${formatPrice(ticker.lastPrice)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .width(74.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isPositive) BullishGreen else BearishRed)
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatSignedPercent(ticker.priceChangePercent),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
