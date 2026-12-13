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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CopyMode
import com.example.data.model.CopyStatus
import com.example.data.model.CopySubscription
import com.example.data.model.ExchangeCatalog
import com.example.data.model.LeadTrader
import com.example.ui.components.CoinAvatarBadge
import com.example.ui.components.formatCompactUsd
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceMedium
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopyTradingScreen(
    futuresAvailableUsdt: Double,
    subscriptions: List<CopySubscription>,
    isBusy: Boolean,
    onStartCopy: (LeadTrader, CopyMode, Double, Double, Double) -> Unit,
    onStopCopy: (CopySubscription) -> Unit,
    onOpenTransfer: () -> Unit
) {
    var filterIndex by remember { mutableIntStateOf(0) } // 0=All, 1=Top ROI, 2=High Win Rate, 3=Low MDD
    var selectedTrader by remember { mutableStateOf<LeadTrader?>(null) }

    val activeSubs = remember(subscriptions) {
        subscriptions.filter { it.parsedStatus == CopyStatus.ACTIVE }
    }
    val totalAllocated = activeSubs.sumOf { it.allocatedMargin }

    val sortedTraders = remember(filterIndex) {
        when (filterIndex) {
            1 -> ExchangeCatalog.leadTraders.sortedByDescending { it.roi30dPercent }
            2 -> ExchangeCatalog.leadTraders.sortedByDescending { it.winRatePercent }
            3 -> ExchangeCatalog.leadTraders.sortedBy { it.maxDrawdownPercent }
            else -> ExchangeCatalog.leadTraders
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Copy Trading", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text("Automatically mirror Bitunix Futures lead traders", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }

        // My Copy Overview Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, HairlineBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Allocated Copy Margin", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("${"%,.2f".format(totalAllocated)} USDT", style = MonoPriceMedium, color = TextPrimary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Futures Available", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("${"%,.2f".format(futuresAvailableUsdt)} USDT", style = MonoPriceMedium, color = NeonLime)
                        }
                    }

                    if (activeSubs.isNotEmpty()) {
                        HorizontalDivider(color = HairlineBorder)
                        Text("Active Following (${activeSubs.size})", style = MaterialTheme.typography.labelMedium, color = NeonLime)
                        activeSubs.forEach { sub ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(sub.traderName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(
                                        "${sub.parsedCopyMode.label} • Margin ${"%.0f".format(sub.allocatedMargin)} USDT",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onStopCopy(sub) },
                                    border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.6f))
                                ) {
                                    Text("Stop", color = BearishRed, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Filter Pills
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All Traders", "Top ROI", "Win Rate", "Low MDD").forEachIndexed { idx, label ->
                    val selected = idx == filterIndex
                    Surface(
                        color = if (selected) SurfaceElevated else SurfaceDark,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) NeonLime else HairlineBorder),
                        modifier = Modifier.clickable { filterIndex = idx }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) NeonLime else TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        items(sortedTraders, key = { it.id }) { trader ->
            val alreadyFollowing = activeSubs.any { it.traderId == trader.id }
            LeadTraderCard(
                trader = trader,
                isFollowing = alreadyFollowing,
                onCopyClick = { selectedTrader = trader }
            )
        }
    }

    selectedTrader?.let { trader ->
        var copyMode by remember { mutableStateOf(CopyMode.FIXED_AMOUNT) }
        var perOrderInput by remember { mutableStateOf("50") }
        var totalMarginInput by remember { mutableStateOf("200") }
        var slPercentInput by remember { mutableStateOf("30") }

        ModalBottomSheet(
            onDismissRequest = { selectedTrader = null },
            containerColor = SurfaceDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Copy ${trader.name}", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    "Profit Share: ${trader.profitSharePercent}% • Futures Avail: ${"%.2f".format(futuresAvailableUsdt)} USDT",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CopyMode.entries.forEach { mode ->
                        val active = mode == copyMode
                        Surface(
                            color = if (active) SurfaceElevated else ObsidianBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) NeonLime else HairlineBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { copyMode = mode }
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) NeonLime else TextSecondary,
                                modifier = Modifier.padding(vertical = 10.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = perOrderInput,
                    onValueChange = { perOrderInput = it },
                    label = { Text(if (copyMode == CopyMode.FIXED_AMOUNT) "Amount per Order (USDT)" else "Multiplier Ratio") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = totalMarginInput,
                    onValueChange = { totalMarginInput = it },
                    label = { Text("Total Copy Allocation (USDT)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = slPercentInput,
                    onValueChange = { slPercentInput = it },
                    label = { Text("Max Stop Loss (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (futuresAvailableUsdt < (totalMarginInput.toDoubleOrNull() ?: 0.0)) {
                    TextButton(onClick = {
                        selectedTrader = null
                        onOpenTransfer()
                    }) {
                        Text("Need more Futures USDT? Transfer from Spot →", color = NeonLime)
                    }
                }

                Button(
                    onClick = {
                        val perOrd = perOrderInput.toDoubleOrNull() ?: 0.0
                        val alloc = totalMarginInput.toDoubleOrNull() ?: 0.0
                        val sl = slPercentInput.toDoubleOrNull() ?: 30.0
                        onStartCopy(trader, copyMode, perOrd, alloc, sl)
                        selectedTrader = null
                    },
                    enabled = !isBusy && (totalMarginInput.toDoubleOrNull() ?: 0.0) > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Confirm Copy Trade", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun LeadTraderCard(
    trader: LeadTrader,
    isFollowing: Boolean,
    onCopyClick: () -> Unit
) {
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(trader.badgeColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(trader.name.take(2).uppercase(), color = trader.badgeColor, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(trader.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(trader.tag, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Filled.Group, contentDescription = null, tint = TextMuted, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("${trader.followers}/${trader.maxFollowers}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }

                Button(
                    onClick = onCopyClick,
                    enabled = !isFollowing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFollowing) SurfaceElevated else NeonLime,
                        contentColor = if (isFollowing) TextSecondary else OnNeonLime
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("copy_trader_${trader.id}")
                ) {
                    Text(if (isFollowing) "Copying" else "Copy", fontWeight = FontWeight.Bold)
                }
            }

            HorizontalDivider(color = HairlineBorder)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("30D ROI", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text("+${"%.1f".format(trader.roi30dPercent)}%", style = MonoPriceMedium, color = BullishGreen)
                }
                Column {
                    Text("Win Rate", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text("${"%.1f".format(trader.winRatePercent)}%", style = MonoPriceSmall, color = TextPrimary)
                }
                Column {
                    Text("Max MDD", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text("${"%.1f".format(trader.maxDrawdownPercent)}%", style = MonoPriceSmall, color = BearishRed)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Sharpe / AUM", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text("${trader.sharpeRatio} • ${formatCompactUsd(trader.aumUsdt)}", style = MonoPriceSmall, color = TextPrimary)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Pairs:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                trader.primaryPairs.forEach { pair ->
                    val base = pair.removeSuffix("USDT")
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, HairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoinAvatarBadge(asset = base, size = 14.dp)
                            Spacer(Modifier.width(4.dp))
                            Text(base, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}
