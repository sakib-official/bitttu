package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ExchangeCatalog
import com.example.data.model.ExchangeOrder
import com.example.data.model.FuturesPosition
import com.example.data.model.MarginMode
import com.example.data.model.MarketTicker
import com.example.data.model.MarketType
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.OrderSide
import com.example.data.model.OrderStatus
import com.example.data.model.OrderType
import com.example.data.model.PositionStatus
import com.example.data.model.WalletBalance
import com.example.ui.components.CoinAvatarBadge
import com.example.ui.components.DepthChartPanel
import com.example.ui.components.OrderBookPanel
import com.example.ui.components.formatPrice
import com.example.ui.components.formatQuantity
import com.example.ui.components.formatSignedPercent
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BearishRedBg
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenBg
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
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeScreen(
    isFuturesMode: Boolean,
    onModeChange: (Boolean) -> Unit,
    tickers: List<MarketTicker>,
    selectedTicker: MarketTicker,
    orderBook: OrderBookSnapshot?,
    wallets: List<WalletBalance>,
    orders: List<ExchangeOrder>,
    positions: List<FuturesPosition>,
    isBusy: Boolean,
    onSelectPair: (String) -> Unit,
    onOpenKlineDetail: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenExportCsv: () -> Unit = {},
    onPlaceSpotOrder: (OrderSide, OrderType, Double, Double) -> Unit,
    onPlaceFuturesOrder: (OrderSide, OrderType, MarginMode, Int, Double, Double, Double?, Double?) -> Unit,
    onCancelOrder: (ExchangeOrder) -> Unit,
    onClosePosition: (FuturesPosition, Double) -> Unit,
    onUpdateTpSl: (String, Double?, Double?) -> Unit
) {
    var isBuyOrLong by remember { mutableStateOf(true) }
    var orderType by remember { mutableStateOf(OrderType.LIMIT) }
    var marginMode by remember { mutableStateOf(MarginMode.ISOLATED) }
    var leverage by remember(selectedTicker.symbol) { mutableIntStateOf(minOf(20, selectedTicker.maxLeverage)) }

    var priceInput by remember(selectedTicker.symbol) { mutableStateOf(formatPriceRaw(selectedTicker.lastPrice)) }
    var qtyInput by remember(selectedTicker.symbol) { mutableStateOf("") }
    var tpInput by remember { mutableStateOf("") }
    var slInput by remember { mutableStateOf("") }

    var showPairPicker by remember { mutableStateOf(false) }
    var showLeverageSheet by remember { mutableStateOf(false) }
    var tpSlDialogPos by remember { mutableStateOf<FuturesPosition?>(null) }
    var bottomTab by remember(isFuturesMode) { mutableIntStateOf(0) } // 0=Positions(Futures)/OpenOrders(Spot), etc.

    // Keep market price refreshed if user has Market order selected
    LaunchedEffect(selectedTicker.lastPrice, orderType) {
        if (orderType == OrderType.MARKET) {
            priceInput = formatPriceRaw(selectedTicker.lastPrice)
        }
    }

    val baseAsset = selectedTicker.baseAsset
    val usdtWallet = wallets.firstOrNull { it.asset == "USDT" }
    val baseWallet = wallets.firstOrNull { it.asset == baseAsset }

    val availableBalance = when {
        isFuturesMode -> usdtWallet?.futuresAvailable ?: 0.0
        isBuyOrLong -> usdtWallet?.spotAvailable ?: 0.0
        else -> baseWallet?.spotAvailable ?: 0.0
    }

    val openOrders = remember(orders, isFuturesMode) {
        val targetType = if (isFuturesMode) MarketType.FUTURES else MarketType.SPOT
        orders.filter { it.parsedMarketType == targetType && it.parsedStatus == OrderStatus.OPEN }
    }
    val historyOrders = remember(orders, isFuturesMode) {
        val targetType = if (isFuturesMode) MarketType.FUTURES else MarketType.SPOT
        orders.filter { it.parsedMarketType == targetType && it.parsedStatus != OrderStatus.OPEN }
    }
    val openPositions = remember(positions) {
        positions.filter { it.parsedStatus == PositionStatus.OPEN }
    }

    val tickerMap = remember(tickers) { tickers.associateBy { it.symbol } }
    val parsedPrice = if (orderType == OrderType.MARKET) selectedTicker.lastPrice else (priceInput.toDoubleOrNull() ?: selectedTicker.lastPrice)
    val parsedQty = qtyInput.toDoubleOrNull() ?: 0.0
    val estimatedCost = parsedPrice * parsedQty
    val requiredMargin = if (isFuturesMode && leverage > 0) estimatedCost / leverage.toDouble() else estimatedCost

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Spot / Futures Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = if (!isFuturesMode) SurfaceElevated else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        border = if (!isFuturesMode) BorderStroke(1.dp, NeonLime) else null,
                        modifier = Modifier
                            .clickable { onModeChange(false) }
                            .testTag("trade_mode_spot")
                    ) {
                        Text(
                            "Spot",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (!isFuturesMode) NeonLime else TextSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                    Surface(
                        color = if (isFuturesMode) SurfaceElevated else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        border = if (isFuturesMode) BorderStroke(1.dp, NeonLime) else null,
                        modifier = Modifier
                            .clickable { onModeChange(true) }
                            .testTag("trade_mode_futures")
                    ) {
                        Text(
                            "Futures",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isFuturesMode) NeonLime else TextSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenExportCsv,
                        modifier = Modifier.testTag("trade_export_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FileDownload,
                            contentDescription = "Export Trade History CSV",
                            tint = TextSecondary
                        )
                    }
                    IconButton(onClick = onOpenKlineDetail) {
                        Icon(Icons.Filled.CandlestickChart, contentDescription = "Open K-Line Chart", tint = NeonLime)
                    }
                }
            }
        }

        // Pair Header + Futures Leverage Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showPairPicker = true }
                        .padding(vertical = 4.dp)
                ) {
                    CoinAvatarBadge(selectedTicker.baseAsset, size = 30.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isFuturesMode) "${selectedTicker.baseAsset}USDT Perp" else "${selectedTicker.baseAsset}/USDT",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Switch pair", tint = TextSecondary)
                    Spacer(Modifier.width(6.dp))
                    val isPos = selectedTicker.priceChangePercent >= 0
                    Surface(
                        color = if (isPos) BullishGreenBg else BearishRedBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = formatSignedPercent(selectedTicker.priceChangePercent),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPos) BullishGreen else BearishRed,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                if (isFuturesMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = SurfaceDark,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.clickable {
                                marginMode = if (marginMode == MarginMode.ISOLATED) MarginMode.CROSS else MarginMode.ISOLATED
                            }
                        ) {
                            Text(
                                text = marginMode.name.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.6f)),
                            modifier = Modifier.clickable { showLeverageSheet = true }
                        ) {
                            Text(
                                text = "${leverage}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonLime,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Main Split Pane: Order Entry (Left) + Order Book (Right)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Left Order Entry
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.weight(1.22f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Buy / Sell or Long / Short Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(SurfaceElevated)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isBuyOrLong) BullishGreen else Color.Transparent)
                                    .clickable { isBuyOrLong = true }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isFuturesMode) "Long" else "Buy",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isBuyOrLong) TextPrimary else TextSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (!isBuyOrLong) BearishRed else Color.Transparent)
                                    .clickable { isBuyOrLong = false }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isFuturesMode) "Short" else "Sell",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (!isBuyOrLong) TextPrimary else TextSecondary
                                )
                            }
                        }

                        // Limit / Market switch
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OrderType.entries.forEach { ot ->
                                val selected = ot == orderType
                                Surface(
                                    color = if (selected) SurfaceElevated else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, if (selected) NeonLime.copy(alpha = 0.7f) else HairlineBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { orderType = ot }
                                ) {
                                    Text(
                                        text = ot.name.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) NeonLime else TextSecondary,
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }

                        // Price field
                        OutlinedTextField(
                            value = if (orderType == OrderType.MARKET) "Market Price" else priceInput,
                            onValueChange = { if (orderType == OrderType.LIMIT) priceInput = it },
                            enabled = orderType == OrderType.LIMIT,
                            label = { Text("Price (USDT)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MonoPriceSmall.copy(color = TextPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Amount field
                        OutlinedTextField(
                            value = qtyInput,
                            onValueChange = { qtyInput = it },
                            label = { Text("Amount ($baseAsset)") },
                            placeholder = { Text("0.00") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MonoPriceSmall.copy(color = TextPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("trade_amount_input")
                        )

                        // Quick % allocation chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(25, 50, 75, 100).forEach { pct ->
                                Surface(
                                    color = SurfaceElevated,
                                    shape = RoundedCornerShape(5.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            val factor = pct / 100.0
                                            val calcQty = when {
                                                isFuturesMode && parsedPrice > 0.0 -> (availableBalance * factor * leverage * 0.995) / parsedPrice
                                                isBuyOrLong && parsedPrice > 0.0 -> (availableBalance * factor * 0.998) / parsedPrice
                                                else -> availableBalance * factor
                                            }
                                            qtyInput = if (calcQty > 0) "%.5f".format(calcQty) else ""
                                        }
                                ) {
                                    Text(
                                        text = "$pct%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(vertical = 5.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }

                        if (isFuturesMode) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = tpInput,
                                    onValueChange = { tpInput = it },
                                    label = { Text("TP") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = MonoPriceSmall.copy(color = BullishGreen),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = slInput,
                                    onValueChange = { slInput = it },
                                    label = { Text("SL") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = MonoPriceSmall.copy(color = BearishRed),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Available + Transfer link
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val unit = if (!isFuturesMode && !isBuyOrLong) baseAsset else "USDT"
                            Text(
                                text = "Avail: ${formatQuantity(availableBalance)} $unit",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            IconButton(onClick = onOpenTransfer, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = "Transfer", tint = NeonLime, modifier = Modifier.size(16.dp))
                            }
                        }

                        Text(
                            text = if (isFuturesMode) "Est. Margin: ${"%.2f".format(requiredMargin)} USDT"
                            else "Total: ${"%.2f".format(estimatedCost)} USDT",
                            style = MonoPriceSmall,
                            color = TextSecondary
                        )

                        // Execute CTA
                        val ctaColor = if (isBuyOrLong) BullishGreen else BearishRed
                        val ctaLabel = when {
                            isFuturesMode && isBuyOrLong -> "Open Long ${leverage}x"
                            isFuturesMode && !isBuyOrLong -> "Open Short ${leverage}x"
                            isBuyOrLong -> "Buy $baseAsset"
                            else -> "Sell $baseAsset"
                        }
                        Button(
                            onClick = {
                                val qty = qtyInput.toDoubleOrNull() ?: 0.0
                                val limitP = priceInput.toDoubleOrNull() ?: selectedTicker.lastPrice
                                if (isFuturesMode) {
                                    val side = if (isBuyOrLong) OrderSide.LONG else OrderSide.SHORT
                                    onPlaceFuturesOrder(
                                        side, orderType, marginMode, leverage, limitP, qty,
                                        tpInput.toDoubleOrNull(), slInput.toDoubleOrNull()
                                    )
                                } else {
                                    val side = if (isBuyOrLong) OrderSide.BUY else OrderSide.SELL
                                    onPlaceSpotOrder(side, orderType, limitP, qty)
                                }
                            },
                            enabled = !isBusy && parsedQty > 0.0,
                            colors = ButtonDefaults.buttonColors(containerColor = ctaColor, contentColor = TextPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("trade_submit_button")
                        ) {
                            Text(ctaLabel, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Right Live Order Book
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.weight(0.95f)
                ) {
                    OrderBookPanel(
                        orderBook = orderBook,
                        lastPrice = selectedTicker.lastPrice,
                        isPositive = selectedTicker.priceChangePercent >= 0,
                        rowsPerSide = 7,
                        onPriceClick = { p ->
                            orderType = OrderType.LIMIT
                            priceInput = formatPriceRaw(p)
                        },
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }

        // Bottom Orders / Positions / Depth Chart Tabs
        item {
            val tabTitles = if (isFuturesMode) {
                listOf("Positions (${openPositions.size})", "Open Orders (${openOrders.size})", "History", "Depth Chart")
            } else {
                listOf("Open Orders (${openOrders.size})", "History (${historyOrders.size})", "Depth Chart")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabTitles.forEachIndexed { idx, label ->
                    val active = idx == bottomTab
                    val isDepthTab = label == "Depth Chart"
                    Surface(
                        color = if (active) SurfaceElevated else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                        border = if (active) BorderStroke(1.dp, NeonLime.copy(alpha = 0.6f)) else null,
                        modifier = Modifier
                            .clickable { bottomTab = idx }
                            .then(if (isDepthTab) Modifier.testTag("trade_tab_depth_chart") else Modifier)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (active) NeonLime else TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        val isDepthSelected = (isFuturesMode && bottomTab == 3) || (!isFuturesMode && bottomTab == 2)
        if (isDepthSelected) {
            item {
                DepthChartPanel(
                    orderBook = orderBook,
                    baseAsset = baseAsset,
                    lastPrice = selectedTicker.lastPrice,
                    onPriceSelected = { p ->
                        orderType = OrderType.LIMIT
                        priceInput = formatPriceRaw(p)
                    }
                )
            }
        } else if (isFuturesMode && bottomTab == 0) {
            if (openPositions.isEmpty()) {
                item { EmptyOrderState("No open Futures positions. Transfer USDT to Futures and open Long or Short.") }
            } else {
                items(openPositions, key = { it.id }) { pos ->
                    val mark = tickerMap[pos.symbol]?.lastPrice ?: pos.entryPrice
                    FuturesPositionCard(
                        position = pos,
                        markPrice = mark,
                        onEditTpSl = { tpSlDialogPos = pos },
                        onClose = { onClosePosition(pos, mark) }
                    )
                }
            }
        } else {
            val showOpen = (!isFuturesMode && bottomTab == 0) || (isFuturesMode && bottomTab == 1)
            val list = if (showOpen) openOrders else historyOrders
            if (!showOpen) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFuturesMode) "Futures Order History" else "Spot Order History",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Surface(
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.55f)),
                            modifier = Modifier.clickable(onClick = onOpenExportCsv)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FileDownload,
                                    contentDescription = null,
                                    tint = NeonLime,
                                    modifier = Modifier.size(14.dp)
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
            }
            if (list.isEmpty()) {
                item { EmptyOrderState(if (showOpen) "No open orders." else "No completed order history yet.") }
            } else {
                items(list, key = { it.id }) { order ->
                    OrderHistoryCard(order = order, onCancel = { onCancelOrder(order) })
                }
            }
        }
    }

    if (showPairPicker) {
        ModalBottomSheet(
            onDismissRequest = { showPairPicker = false },
            containerColor = SurfaceDark
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Trading Pair", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                tickers.forEach { t ->
                    val isPos = t.priceChangePercent >= 0
                    val coinName = ExchangeCatalog.assetSpec(t.baseAsset).name
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSelectPair(t.symbol)
                                showPairPicker = false
                            }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoinAvatarBadge(t.baseAsset, 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("${t.baseAsset}/USDT", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(coinName, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatPrice(t.lastPrice), style = MonoPriceMedium, color = TextPrimary)
                            Text(
                                text = formatSignedPercent(t.priceChangePercent),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPos) BullishGreen else BearishRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showLeverageSheet) {
        var sliderVal by remember { mutableFloatStateOf(leverage.toFloat()) }
        AlertDialog(
            onDismissRequest = { showLeverageSheet = false },
            containerColor = SurfaceDark,
            title = { Text("Adjust Leverage (${sliderVal.roundToInt()}x)", color = TextPrimary) },
            text = {
                Column {
                    Slider(
                        value = sliderVal,
                        onValueChange = { sliderVal = it },
                        valueRange = 1f..selectedTicker.maxLeverage.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = NeonLime, activeTrackColor = NeonLime)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf(5, 10, 20, 50, selectedTicker.maxLeverage).distinct().forEach { preset ->
                            Surface(
                                color = SurfaceElevated,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable { sliderVal = preset.toFloat() }
                            ) {
                                Text("${preset}x", color = TextPrimary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        leverage = sliderVal.roundToInt().coerceIn(1, selectedTicker.maxLeverage)
                        showLeverageSheet = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showLeverageSheet = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    tpSlDialogPos?.let { pos ->
        var editTp by remember(pos.id) { mutableStateOf(pos.tpPrice?.let { formatPriceRaw(it) } ?: "") }
        var editSl by remember(pos.id) { mutableStateOf(pos.slPrice?.let { formatPriceRaw(it) } ?: "") }
        AlertDialog(
            onDismissRequest = { tpSlDialogPos = null },
            containerColor = SurfaceDark,
            title = { Text("Edit TP / SL (${pos.symbol})", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editTp,
                        onValueChange = { editTp = it },
                        label = { Text("Take Profit Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editSl,
                        onValueChange = { editSl = it },
                        label = { Text("Stop Loss Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateTpSl(pos.id, editTp.toDoubleOrNull(), editSl.toDoubleOrNull())
                        tpSlDialogPos = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { tpSlDialogPos = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun FuturesPositionCard(
    position: FuturesPosition,
    markPrice: Double,
    onEditTpSl: () -> Unit,
    onClose: () -> Unit
) {
    val pnl = position.unrealizedPnl(markPrice)
    val roe = position.roePercent(markPrice)
    val isProfit = pnl >= 0
    val isLong = position.parsedSide == OrderSide.LONG

    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CoinAvatarBadge(position.symbol.removeSuffix("USDT"), size = 22.dp)
                    Surface(color = if (isLong) BullishGreenBg else BearishRedBg, shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = if (isLong) "LONG" else "SHORT",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLong) BullishGreen else BearishRed,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(position.symbol, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("${position.marginMode} ${position.leverage}x", style = MaterialTheme.typography.labelSmall, color = NeonLime)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${if (isProfit) "+" else ""}${"%.2f".format(pnl)} USDT",
                        style = MonoPriceMedium,
                        color = if (isProfit) BullishGreen else BearishRed
                    )
                    Text(
                        text = "ROE ${if (isProfit) "+" else ""}${"%.2f".format(roe)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isProfit) BullishGreen else BearishRed
                    )
                }
            }

            HorizontalDivider(color = HairlineBorder)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                PosStat("Size", formatQuantity(position.size))
                PosStat("Entry", formatPrice(position.entryPrice))
                PosStat("Mark", formatPrice(markPrice))
                PosStat("Liq.", formatPrice(position.estimatedLiquidationPrice()))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onEditTpSl,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("TP/SL", color = TextPrimary)
                }
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated, contentColor = NeonLime),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Close Market", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun OrderHistoryCard(order: ExchangeOrder, onCancel: () -> Unit) {
    val isBuy = order.parsedSide == OrderSide.BUY || order.parsedSide == OrderSide.LONG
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoinAvatarBadge(order.symbol.removeSuffix("USDT"), size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = order.side,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isBuy) BullishGreen else BearishRed,
                            fontWeight = FontWeight.Bold
                        )
                        Text(order.symbol, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("${order.orderType} • ${order.status}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Price: ${formatPrice(order.price)}  •  Qty: ${formatQuantity(order.quantity)}",
                        style = MonoPriceSmall,
                        color = TextSecondary
                    )
                }
            }
            if (order.parsedStatus == OrderStatus.OPEN) {
                OutlinedButton(onClick = onCancel, border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.6f))) {
                    Text("Cancel", color = BearishRed, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun PosStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = MonoPriceSmall, color = TextPrimary)
    }
}

@Composable
private fun EmptyOrderState(text: String) {
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(18.dp)
        )
    }
}

private fun formatPriceRaw(price: Double): String = when {
    price >= 100.0 -> "%.2f".format(price)
    price >= 1.0 -> "%.4f".format(price)
    else -> "%.5f".format(price)
}
