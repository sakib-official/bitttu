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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExchangeCatalog
import com.example.data.model.MarketTicker
import com.example.ui.components.CoinAvatarBadge
import com.example.ui.components.formatCompactUsd
import com.example.ui.components.formatPrice
import com.example.ui.components.formatSignedPercent
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceMedium
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MarketsScreen(
    tickers: List<MarketTicker>,
    favorites: List<String>,
    activeAlertCount: Int = 0,
    onOpenAlerts: () -> Unit = {},
    onToggleFavorite: (String) -> Unit,
    onTickerClick: (MarketTicker) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableIntStateOf(1) } // 0=Favorites, 1=Spot, 2=Futures
    var sortByChangeDesc by remember { mutableStateOf<Boolean?>(null) }

    val categories = listOf("Favorites", "Spot", "Futures")

    val filtered = remember(tickers, favorites, query, selectedCategory, sortByChangeDesc) {
        val base = tickers.filter { ticker ->
            val matchesQuery = query.isBlank() ||
                ticker.symbol.contains(query.trim(), ignoreCase = true) ||
                ticker.baseAsset.contains(query.trim(), ignoreCase = true)
            val matchesCategory = when (selectedCategory) {
                0 -> ticker.symbol in favorites
                else -> true
            }
            matchesQuery && matchesCategory
        }
        when (sortByChangeDesc) {
            true -> base.sortedByDescending { it.priceChangePercent }
            false -> base.sortedBy { it.priceChangePercent }
            null -> base
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Markets", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Surface(
                color = SurfaceDark,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (activeAlertCount > 0) NeonLime.copy(alpha = 0.6f) else HairlineBorder),
                modifier = Modifier
                    .clickable(onClick = onOpenAlerts)
                    .testTag("markets_alerts_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = "Price Alerts",
                        tint = NeonLime,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (activeAlertCount > 0) "Alerts ($activeAlertCount)" else "Price Alerts",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // Top 3 Market Pulse Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tickers.take(3).forEach { pulse ->
                val pulsePos = pulse.priceChangePercent >= 0
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onTickerClick(pulse) }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoinAvatarBadge(asset = pulse.baseAsset, size = 20.dp)
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = pulse.baseAsset,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatPrice(pulse.lastPrice),
                            style = MonoPriceMedium,
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = formatSignedPercent(pulse.priceChangePercent),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (pulsePos) BullishGreen else BearishRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search coin or name (e.g. BTC, Solana)") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("markets_search_input")
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEachIndexed { idx, title ->
                val selected = idx == selectedCategory
                Surface(
                    color = if (selected) SurfaceElevated else SurfaceDark,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (selected) NeonLime else HairlineBorder),
                    modifier = Modifier.clickable { selectedCategory = idx }
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) NeonLime else TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Pair / 24h Vol", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1.3f))
            Text("Last Price", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f))
            Text(
                text = when (sortByChangeDesc) {
                    true -> "24h % ▼"
                    false -> "24h % ▲"
                    null -> "24h %"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (sortByChangeDesc != null) NeonLime else TextMuted,
                modifier = Modifier
                    .clickable {
                        sortByChangeDesc = when (sortByChangeDesc) {
                            null -> true
                            true -> false
                            false -> null
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedCategory == 0) "No favorite pairs yet. Tap ★ on any coin." else "No matching pairs found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.symbol }) { ticker ->
                    val isFav = ticker.symbol in favorites
                    val isPos = ticker.priceChangePercent >= 0
                    Surface(
                        color = SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTickerClick(ticker) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onToggleFavorite(ticker.symbol) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "Toggle Favorite",
                                    tint = if (isFav) AmberWarning else TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            CoinAvatarBadge(asset = ticker.baseAsset, size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1.2f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(ticker.baseAsset, style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (selectedCategory == 2) " PERP" else "/USDT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selectedCategory == 2) NeonLime else TextSecondary
                                    )
                                }
                                val coinName = ExchangeCatalog.assetSpec(ticker.baseAsset).name
                                Text(
                                    text = "$coinName • ${formatCompactUsd(ticker.quoteVolume24h)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                                Text(formatPrice(ticker.lastPrice), style = MonoPriceMedium, color = TextPrimary)
                                if (selectedCategory == 2) {
                                    Text("Max ${ticker.maxLeverage}x", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(72.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isPos) BullishGreen else BearishRed)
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
            }
        }
    }
}
