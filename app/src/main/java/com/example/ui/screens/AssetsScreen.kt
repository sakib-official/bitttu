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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DepositRequest
import com.example.data.model.ExchangeCatalog
import com.example.data.model.ExternalAddress
import com.example.data.model.FuturesPosition
import com.example.data.model.MarketTicker
import com.example.data.model.PortfolioHistoryCalculator
import com.example.data.model.PortfolioRange
import com.example.data.model.WalletBalance
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.CoinAvatarBadge
import com.example.ui.components.PortfolioDonutChart
import com.example.ui.components.PortfolioPerformanceCard
import com.example.ui.components.RequestStatusBadge
import com.example.ui.components.formatQuantity
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoPriceLarge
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

@Composable
fun AssetsScreen(
    totalEquityUsdt: Double,
    hideBalances: Boolean,
    wallets: List<WalletBalance>,
    tickers: List<MarketTicker>,
    addressBook: List<ExternalAddress>,
    deposits: List<DepositRequest>,
    withdrawals: List<WithdrawalRequest>,
    positions: List<FuturesPosition> = emptyList(),
    portfolioRange: PortfolioRange = PortfolioRange.D7,
    portfolioPriceHistories: Map<String, List<Pair<Long, Double>>> = emptyMap(),
    isPortfolioHistoryLoading: Boolean = false,
    onSelectPortfolioRange: (PortfolioRange) -> Unit = {},
    onRequestPortfolioHistory: (Set<String>, PortfolioRange) -> Unit = { _, _ -> },
    onOpenDeposit: () -> Unit,
    onOpenWithdraw: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenKyc: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenExportCsv: () -> Unit = {},
    onAddAddress: (String, String, String, String, String?, Boolean) -> Unit,
    onDeleteAddress: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Overview, 1=Spot, 2=Futures, 3=AddressBook
    var hideZero by remember { mutableStateOf(false) }
    var showAddAddressDialog by remember { mutableStateOf(false) }

    val heldAssetSymbols = remember(wallets) {
        wallets.filter { it.totalAssetAmount > 1e-8 && it.asset != "USDT" }
            .map { it.asset }
            .toSet()
    }
    LaunchedEffect(heldAssetSymbols, portfolioRange) {
        onRequestPortfolioHistory(heldAssetSymbols, portfolioRange)
    }

    val performanceSummary = remember(
        portfolioRange,
        totalEquityUsdt,
        wallets,
        positions,
        portfolioPriceHistories,
        tickers
    ) {
        PortfolioHistoryCalculator.compute(
            range = portfolioRange,
            totalEquityUsdt = totalEquityUsdt,
            wallets = wallets,
            positions = positions,
            priceHistories = portfolioPriceHistories,
            tickers = tickers
        )
    }

    val tabs = listOf("Overview", "Spot", "Futures", "Address Book")
    val priceByBase = remember(tickers) { tickers.associateBy { it.baseAsset } }

    val allAssetRows = remember(wallets, priceByBase) {
        val walletMap = wallets.associateBy { it.asset }
        ExchangeCatalog.supportedAssets.map { spec ->
            val w = walletMap[spec.symbol] ?: WalletBalance(asset = spec.symbol)
            val usdPrice = if (spec.symbol == "USDT") 1.0 else (priceByBase[spec.symbol]?.lastPrice ?: 0.0)
            Triple(spec, w, usdPrice)
        }
    }

    val spotTotalUsd = allAssetRows.sumOf { (_, w, p) -> (w.spotAvailable + w.spotFrozen) * p }
    val futuresTotalUsd = allAssetRows.sumOf { (_, w, p) -> (w.futuresAvailable + w.futuresFrozen) * p }

    val donutSlices = remember(allAssetRows) {
        allAssetRows.mapNotNull { (spec, w, p) ->
            val usd = w.totalAssetAmount * p
            if (usd > 0.01) spec.accentColor to usd.toFloat() else null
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Assets", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenExportCsv,
                        modifier = Modifier.testTag("assets_export_csv_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FileDownload,
                            contentDescription = "Export History CSV",
                            tint = NeonLime
                        )
                    }
                    TextButton(onClick = onOpenKyc) { Text("KYC", color = NeonLime) }
                    TextButton(onClick = onOpenAdmin) { Text("Admin Review", color = TextSecondary) }
                }
            }
        }

        // Sub-tabs
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEachIndexed { idx, title ->
                    val active = idx == selectedTab
                    Surface(
                        color = if (active) SurfaceElevated else SurfaceDark,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (active) NeonLime else HairlineBorder),
                        modifier = Modifier.clickable { selectedTab = idx }
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) NeonLime else TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (selectedTab == 0) {
            item {
                Surface(
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.22f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(SurfaceElevated, SurfaceDark, ObsidianBg)
                                )
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CoinAvatarBadge("USDT", size = 18.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Total Balance", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (hideBalances) "******" else "$${"%,.2f".format(totalEquityUsdt)}",
                                    style = MonoPriceLarge,
                                    color = TextPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text("Spot: ${if (hideBalances) "***" else "$${"%,.2f".format(spotTotalUsd)}"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text("Futures: ${if (hideBalances) "***" else "$${"%,.2f".format(futuresTotalUsd)}"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            PortfolioDonutChart(
                                slices = donutSlices,
                                centerLabel = "Assets",
                                centerValue = "${donutSlices.size}",
                                modifier = Modifier.size(92.dp)
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenDeposit,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) { Text("Deposit", fontWeight = FontWeight.Bold, maxLines = 1) }
                            OutlinedButton(
                                onClick = onOpenWithdraw,
                                border = BorderStroke(1.dp, HairlineBorder),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) { Text("Withdraw", color = TextPrimary, maxLines = 1) }
                            OutlinedButton(
                                onClick = onOpenTransfer,
                                border = BorderStroke(1.dp, HairlineBorder),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) { Text("Transfer", color = TextPrimary, maxLines = 1) }
                        }
                    }
                }
            }

            item {
                PortfolioPerformanceCard(
                    summary = performanceSummary,
                    selectedRange = portfolioRange,
                    isLoading = isPortfolioHistoryLoading,
                    hideBalances = hideBalances,
                    onSelectRange = onSelectPortfolioRange,
                    onDepositClick = onOpenDeposit
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Manual Deposits & Withdrawals",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .clickable(onClick = onOpenExportCsv)
                            .testTag("assets_export_csv_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileDownload,
                                contentDescription = null,
                                tint = NeonLime,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Export CSV",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonLime,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (deposits.isEmpty() && withdrawals.isEmpty()) {
                item {
                    Surface(
                        color = SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No manual deposits or withdrawals yet. Use Deposit to submit a TXID and approve it in Admin Review.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(deposits.take(6), key = { "dep_${it.id}" }) { dep ->
                    Surface(
                        color = SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                CoinAvatarBadge(dep.asset, size = 30.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Deposit +${formatQuantity(dep.amount)} ${dep.asset} (${dep.network})", style = MaterialTheme.typography.titleSmall, color = BullishGreen)
                                    Text("TXID: ${dep.txId}", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            RequestStatusBadge(dep.parsedStatus)
                        }
                    }
                }
                items(withdrawals.take(6), key = { "wdr_${it.id}" }) { wdr ->
                    Surface(
                        color = SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                CoinAvatarBadge(wdr.asset, size = 30.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Withdraw -${formatQuantity(wdr.amount)} ${wdr.asset} (${wdr.network})", style = MaterialTheme.typography.titleSmall, color = BearishRed)
                                    Text("To: ${wdr.destinationLabel}", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            RequestStatusBadge(wdr.parsedStatus)
                        }
                    }
                }
            }
        } else if (selectedTab == 1 || selectedTab == 2) {
            val isFutures = selectedTab == 2
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isFutures) "Futures Margin Assets" else "Spot Account Balances",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide 0", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = hideZero,
                            onCheckedChange = { hideZero = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = OnNeonLime, checkedTrackColor = NeonLime)
                        )
                    }
                }
            }

            val rows = allAssetRows.filter { (_, w, _) ->
                if (!hideZero) true else if (isFutures) (w.futuresAvailable + w.futuresFrozen) > 0.0 else (w.spotAvailable + w.spotFrozen) > 0.0
            }.let { list ->
                if (isFutures) list.filter { it.first.symbol == "USDT" } else list
            }

            items(rows, key = { it.first.symbol }) { (spec, w, usdPrice) ->
                val avail = if (isFutures) w.futuresAvailable else w.spotAvailable
                val frozen = if (isFutures) w.futuresFrozen else w.spotFrozen
                val total = avail + frozen
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoinAvatarBadge(spec.symbol, 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(spec.symbol, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(spec.name, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (hideBalances) "****" else formatQuantity(total),
                                style = MonoPriceMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (hideBalances) "≈ ***" else "Avail ${formatQuantity(avail)} • Frozen ${formatQuantity(frozen)} ($${"%.2f".format(total * usdPrice)})",
                                style = MonoPriceSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        } else {
            // Address Book Tab
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("External Address Book", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Save & whitelist external withdrawal wallets", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Button(
                        onClick = { showAddAddressDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("add_address_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (addressBook.isEmpty()) {
                item {
                    Surface(
                        color = SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No saved external wallets yet. Add a Ledger, MetaMask, or TronLink address.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(addressBook, key = { it.id }) { addr ->
                    Surface(
                        color = SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                CoinAvatarBadge(addr.asset, size = 32.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(addr.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Surface(color = SurfaceElevated, shape = RoundedCornerShape(4.dp)) {
                                            Text("${addr.asset} • ${addr.network}", style = MaterialTheme.typography.labelSmall, color = NeonLime, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                        if (addr.whitelisted) {
                                            Icon(Icons.Filled.Verified, contentDescription = "Whitelisted", tint = BullishGreen, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(addr.address, style = MonoPriceSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = { onDeleteAddress(addr.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete address", tint = BearishRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddAddressDialog) {
        var label by remember { mutableStateOf("") }
        var selectedAsset by remember { mutableStateOf("USDT") }
        var selectedNetwork by remember { mutableStateOf("TRC20") }
        var address by remember { mutableStateOf("") }
        var memo by remember { mutableStateOf("") }
        var whitelisted by remember { mutableStateOf(true) }

        val assetSpec = ExchangeCatalog.assetSpec(selectedAsset)

        AlertDialog(
            onDismissRequest = { showAddAddressDialog = false },
            containerColor = SurfaceDark,
            title = { Text("Add External Wallet", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Wallet Label (e.g. MetaMask)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("USDT", "BTC", "ETH", "SOL").forEach { a ->
                            val sel = a == selectedAsset
                            Surface(
                                color = if (sel) SurfaceElevated else ObsidianBg,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (sel) NeonLime else HairlineBorder),
                                modifier = Modifier.clickable {
                                    selectedAsset = a
                                    selectedNetwork = ExchangeCatalog.assetSpec(a).networks.first().network
                                }
                            ) {
                                Text(a, color = if (sel) NeonLime else TextSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        assetSpec.networks.forEach { n ->
                            val sel = n.network == selectedNetwork
                            Surface(
                                color = if (sel) SurfaceElevated else ObsidianBg,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (sel) NeonLime else HairlineBorder),
                                modifier = Modifier.clickable { selectedNetwork = n.network }
                            ) {
                                Text(n.network, color = if (sel) NeonLime else TextSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                    }
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Destination Address") }, singleLine = true)
                    OutlinedTextField(value = memo, onValueChange = { memo = it }, label = { Text("Memo / Tag (Optional)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = whitelisted,
                            onCheckedChange = { whitelisted = it },
                            colors = CheckboxDefaults.colors(checkedColor = NeonLime, checkmarkColor = OnNeonLime)
                        )
                        Text("Mark as Whitelisted", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddAddress(label, selectedAsset, selectedNetwork, address, memo.ifBlank { null }, whitelisted)
                        showAddAddressDialog = false
                    },
                    enabled = label.isNotBlank() && address.trim().length >= 8,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAddressDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}
