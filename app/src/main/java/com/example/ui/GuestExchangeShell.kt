package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AlertFrequency
import com.example.data.model.KycStatus
import com.example.data.model.PriceAlert
import com.example.export.CsvExportScope
import com.example.notifications.ExchangeNotificationManager
import com.example.notifications.PriceAlertEvaluator
import com.example.notifications.PriceAlertJobService
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.screens.AdminReviewScreen
import com.example.ui.screens.AssetsScreen
import com.example.ui.screens.CopyTradingScreen
import com.example.ui.screens.CreatePriceAlertSheet
import com.example.ui.screens.DepositModalSheet
import com.example.ui.screens.ExportCsvModalSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KycScreen
import com.example.ui.screens.MarketDetailScreen
import com.example.ui.screens.MarketsScreen
import com.example.ui.screens.PriceAlertsScreen
import com.example.ui.screens.TradeScreen
import com.example.ui.screens.TransferModalSheet
import com.example.ui.screens.WithdrawModalSheet
import com.example.ui.theme.BearishRed
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MarketViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.util.UUID

private data class GuestNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Unauthenticated guest preview shell.
 * Connects strictly to public market feeds (MarketViewModel) and NEVER instantiates Firestore.
 */
@Composable
fun GuestExchangeShell(
    marketViewModel: MarketViewModel,
    openAlertsSignal: Int = 0,
    deepLinkAlertSymbol: String? = null,
    onExitGuestMode: () -> Unit,
    onSignedIn: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val tickers by marketViewModel.tickers.collectAsStateWithLifecycle()
    val isLiveConnected by marketViewModel.isLiveConnected.collectAsStateWithLifecycle()
    val selectedTicker by marketViewModel.selectedTicker.collectAsStateWithLifecycle()
    val selectedInterval by marketViewModel.selectedInterval.collectAsStateWithLifecycle()
    val candles by marketViewModel.candles.collectAsStateWithLifecycle()
    val orderBook by marketViewModel.orderBook.collectAsStateWithLifecycle()
    val recentTrades by marketViewModel.recentTrades.collectAsStateWithLifecycle()
    val portfolioRange by marketViewModel.portfolioRange.collectAsStateWithLifecycle()
    val portfolioPriceHistories by marketViewModel.portfolioPriceHistories.collectAsStateWithLifecycle()
    val isPortfolioHistoryLoading by marketViewModel.isPortfolioHistoryLoading.collectAsStateWithLifecycle()
    val notificationPrefs by ExchangeNotificationManager.preferences.collectAsStateWithLifecycle()
    val notificationHistory by ExchangeNotificationManager.history.collectAsStateWithLifecycle()

    var guestFavorites by remember { mutableStateOf(listOf("BTCUSDT", "ETHUSDT", "SOLUSDT")) }
    var guestAlerts by remember { mutableStateOf<List<PriceAlert>>(emptyList()) }
    var createAlertSymbol by remember { mutableStateOf<String?>(null) }
    var hideBalances by remember { mutableStateOf(false) }
    var isFuturesTradeMode by remember { mutableStateOf(false) }
    var showDepositSheet by remember { mutableStateOf(false) }
    var showWithdrawSheet by remember { mutableStateOf(false) }
    var showTransferSheet by remember { mutableStateOf(false) }
    var signInPromptAction by remember { mutableStateOf<String?>(null) }
    var exportCsvInitialScope by remember { mutableStateOf<CsvExportScope?>(null) }

    val activeAlertCount = remember(guestAlerts) { guestAlerts.count { it.enabled } }
    val unreadNotifCount = remember(notificationHistory) { notificationHistory.count { !it.read } }

    LaunchedEffect(openAlertsSignal) {
        if (openAlertsSignal > 0) {
            if (!deepLinkAlertSymbol.isNullOrBlank()) {
                marketViewModel.selectSymbol(deepLinkAlertSymbol)
            }
            navController.navigate(Routes.ALERTS) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(guestAlerts) {
        ExchangeNotificationManager.syncCachedAlerts(context, guestAlerts)
        if (guestAlerts.any { it.enabled }) {
            PriceAlertJobService.schedule(context)
        } else {
            PriceAlertJobService.cancel(context)
        }
    }

    LaunchedEffect(tickers, guestAlerts) {
        if (guestAlerts.none { it.enabled }) return@LaunchedEffect
        val priceMap = tickers.associateBy { it.symbol }
        val now = System.currentTimeMillis()
        var changed = false
        val updated = guestAlerts.map { alert ->
            if (!alert.enabled) return@map alert
            val ticker = priceMap[alert.symbol] ?: return@map alert
            val lastFire = alert.lastTriggeredAt?.toDate()?.time ?: 0L
            val cooldownPassed = if (alert.parsedFrequency == AlertFrequency.ONCE) {
                alert.triggerCount == 0
            } else {
                now - lastFire >= PriceAlertEvaluator.RECURRING_COOLDOWN_MS
            }
            if (cooldownPassed && PriceAlertEvaluator.isConditionMet(
                    condition = alert.parsedCondition,
                    targetValue = alert.targetValue,
                    lastPrice = ticker.lastPrice,
                    changePercent = ticker.priceChangePercent
                )
            ) {
                changed = true
                ExchangeNotificationManager.postPriceAlertNotification(
                    context = context,
                    baseAsset = alert.baseAsset,
                    symbol = alert.symbol,
                    condition = alert.parsedCondition,
                    targetValue = alert.targetValue,
                    triggeredPrice = ticker.lastPrice,
                    changePercent = ticker.priceChangePercent,
                    note = alert.note
                )
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Alert Triggered: ${alert.baseAsset}/USDT (${PriceAlertEvaluator.formatConditionDescription(alert.parsedCondition, alert.targetValue)})"
                    )
                }
                alert.copy(
                    enabled = alert.parsedFrequency == AlertFrequency.RECURRING,
                    triggerCount = alert.triggerCount + 1,
                    lastTriggeredPrice = ticker.lastPrice,
                    lastTriggeredAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
            } else {
                alert
            }
        }
        if (changed) {
            guestAlerts = updated
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomTabs = remember {
        listOf(
            GuestNavTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            GuestNavTab(Routes.MARKETS, "Markets", Icons.Filled.ShowChart, Icons.Outlined.ShowChart, "nav_markets"),
            GuestNavTab(Routes.TRADE, "Trade", Icons.Filled.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_trade"),
            GuestNavTab(Routes.COPY, "Copy", Icons.Filled.Group, Icons.Outlined.Group, "nav_copy"),
            GuestNavTab(Routes.ASSETS, "Assets", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_assets")
        )
    }
    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (showBottomBar) {
                Column(modifier = Modifier.background(SurfaceElevated)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = NeonLime.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "GUEST PREVIEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonLime,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Live market feed",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { signInPromptAction = "unlock live trading, wallets, and KYC" },
                                modifier = Modifier.testTag("guest_banner_sign_in")
                            ) {
                                Text("Sign In", color = NeonLime, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = onExitGuestMode,
                                modifier = Modifier.testTag("guest_banner_exit")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Back to welcome screen",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = HairlineBorder)
                }
            }
        },
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = HairlineBorder)
                    NavigationBar(
                        containerColor = SurfaceDark,
                        contentColor = TextPrimary
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonLime,
                                    selectedTextColor = NeonLime,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = SurfaceElevated
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        displayName = "Guest Trader",
                        kycStatus = KycStatus.UNVERIFIED,
                        totalEquityUsdt = 0.0,
                        hideBalances = hideBalances,
                        pendingAdminCount = 0,
                        unreadAlertCount = if (unreadNotifCount > 0) unreadNotifCount else activeAlertCount,
                        tickers = tickers,
                        isLiveConnected = isLiveConnected,
                        onToggleHideBalances = { hideBalances = !hideBalances },
                        onOpenProfile = { signInPromptAction = "manage your Bitunix profile and Security PIN" },
                        onOpenSearch = { navigateTab(Routes.MARKETS) },
                        onOpenKyc = { navController.navigate(Routes.KYC) },
                        onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                        onOpenAlerts = { navController.navigate(Routes.ALERTS) },
                        onOpenDeposit = { showDepositSheet = true },
                        onOpenWithdraw = { showWithdrawSheet = true },
                        onOpenTransfer = { showTransferSheet = true },
                        onOpenSpotTrade = {
                            isFuturesTradeMode = false
                            navigateTab(Routes.TRADE)
                        },
                        onOpenFuturesTrade = {
                            isFuturesTradeMode = true
                            navigateTab(Routes.TRADE)
                        },
                        onOpenCopyTrade = { navigateTab(Routes.COPY) },
                        onTickerClick = { ticker ->
                            marketViewModel.selectSymbol(ticker.symbol)
                            navController.navigate(Routes.MARKET_DETAIL)
                        }
                    )
                }

                composable(Routes.MARKETS) {
                    MarketsScreen(
                        tickers = tickers,
                        favorites = guestFavorites,
                        activeAlertCount = activeAlertCount,
                        onOpenAlerts = { navController.navigate(Routes.ALERTS) },
                        onToggleFavorite = { symbol ->
                            guestFavorites = if (symbol in guestFavorites) {
                                guestFavorites - symbol
                            } else {
                                guestFavorites + symbol
                            }
                        },
                        onTickerClick = { ticker ->
                            marketViewModel.selectSymbol(ticker.symbol)
                            navController.navigate(Routes.MARKET_DETAIL)
                        }
                    )
                }

                composable(Routes.TRADE) {
                    val activeTicker = selectedTicker ?: tickers.first()
                    TradeScreen(
                        isFuturesMode = isFuturesTradeMode,
                        onModeChange = { isFuturesTradeMode = it },
                        tickers = tickers,
                        selectedTicker = activeTicker,
                        orderBook = orderBook,
                        wallets = emptyList(),
                        orders = emptyList(),
                        positions = emptyList(),
                        isBusy = false,
                        onSelectPair = marketViewModel::selectSymbol,
                        onOpenKlineDetail = { navController.navigate(Routes.MARKET_DETAIL) },
                        onOpenTransfer = { showTransferSheet = true },
                        onOpenExportCsv = { exportCsvInitialScope = CsvExportScope.TRADES_ONLY },
                        onPlaceSpotOrder = { _, _, _, _ ->
                            signInPromptAction = "place Spot orders on ${activeTicker.symbol}"
                        },
                        onPlaceFuturesOrder = { _, _, _, _, _, _, _, _ ->
                            signInPromptAction = "open Perpetual Futures positions on ${activeTicker.symbol}"
                        },
                        onCancelOrder = {
                            signInPromptAction = "manage open orders"
                        },
                        onClosePosition = { _, _ ->
                            signInPromptAction = "close positions"
                        },
                        onUpdateTpSl = { _, _, _ ->
                            signInPromptAction = "update TP/SL targets"
                        }
                    )
                }

                composable(Routes.COPY) {
                    CopyTradingScreen(
                        futuresAvailableUsdt = 0.0,
                        subscriptions = emptyList(),
                        isBusy = false,
                        onStartCopy = { trader, _, _, _, _ ->
                            signInPromptAction = "copy ${trader.name}"
                        },
                        onStopCopy = {
                            signInPromptAction = "manage copy trading subscriptions"
                        },
                        onOpenTransfer = { showTransferSheet = true }
                    )
                }

                composable(Routes.ASSETS) {
                    AssetsScreen(
                        totalEquityUsdt = 0.0,
                        hideBalances = hideBalances,
                        wallets = emptyList(),
                        tickers = tickers,
                        addressBook = emptyList(),
                        deposits = emptyList(),
                        withdrawals = emptyList(),
                        positions = emptyList(),
                        portfolioRange = portfolioRange,
                        portfolioPriceHistories = portfolioPriceHistories,
                        isPortfolioHistoryLoading = isPortfolioHistoryLoading,
                        onSelectPortfolioRange = marketViewModel::selectPortfolioRange,
                        onRequestPortfolioHistory = marketViewModel::loadPortfolioHistory,
                        onOpenDeposit = { showDepositSheet = true },
                        onOpenWithdraw = { showWithdrawSheet = true },
                        onOpenTransfer = { showTransferSheet = true },
                        onOpenKyc = { navController.navigate(Routes.KYC) },
                        onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                        onOpenExportCsv = { exportCsvInitialScope = CsvExportScope.TRANSACTIONS_ONLY },
                        onAddAddress = { _, _, _, _, _, _ ->
                            signInPromptAction = "save whitelisted withdrawal addresses"
                        },
                        onDeleteAddress = {
                            signInPromptAction = "manage saved addresses"
                        }
                    )
                }

                composable(Routes.MARKET_DETAIL) {
                    val activeTicker = selectedTicker ?: tickers.first()
                    val coinAlerts = guestAlerts.count { it.enabled && it.symbol == activeTicker.symbol }
                    MarketDetailScreen(
                        ticker = activeTicker,
                        candles = candles,
                        selectedInterval = selectedInterval,
                        orderBook = orderBook,
                        recentTrades = recentTrades,
                        isFavorite = activeTicker.symbol in guestFavorites,
                        activeCoinAlertCount = coinAlerts,
                        onSelectInterval = marketViewModel::selectInterval,
                        onToggleFavorite = {
                            guestFavorites = if (activeTicker.symbol in guestFavorites) {
                                guestFavorites - activeTicker.symbol
                            } else {
                                guestFavorites + activeTicker.symbol
                            }
                        },
                        onCreatePriceAlert = { createAlertSymbol = activeTicker.symbol },
                        onBack = { navController.popBackStack() },
                        onTradeBuyOrLong = { isFut ->
                            isFuturesTradeMode = isFut
                            navController.popBackStack()
                            navigateTab(Routes.TRADE)
                        },
                        onTradeSellOrShort = { isFut ->
                            isFuturesTradeMode = isFut
                            navController.popBackStack()
                            navigateTab(Routes.TRADE)
                        }
                    )
                }

                composable(Routes.KYC) {
                    KycScreen(
                        userProfile = null,
                        isBusy = false,
                        onBack = { navController.popBackStack() },
                        onSubmitKyc = { _, _, _, _, _, _, _ ->
                            signInPromptAction = "submit KYC verification documents"
                        }
                    )
                }

                composable(Routes.ADMIN) {
                    AdminReviewScreen(
                        isGlobalAdmin = false,
                        kycRequests = emptyList(),
                        depositRequests = emptyList(),
                        withdrawalRequests = emptyList(),
                        isBusy = false,
                        onBack = { navController.popBackStack() },
                        onReviewKyc = { _, _, _ ->
                            signInPromptAction = "review KYC submissions"
                        },
                        onReviewDeposit = { _, _, _ ->
                            signInPromptAction = "review deposit requests"
                        },
                        onReviewWithdrawal = { _, _, _ ->
                            signInPromptAction = "review withdrawal requests"
                        }
                    )
                }

                composable(Routes.ALERTS) {
                    PriceAlertsScreen(
                        alerts = guestAlerts,
                        tickers = tickers,
                        preferences = notificationPrefs,
                        notificationHistory = notificationHistory,
                        onBack = { navController.popBackStack() },
                        onCreateAlertClick = {
                            createAlertSymbol = selectedTicker?.symbol ?: tickers.firstOrNull()?.symbol ?: "BTCUSDT"
                        },
                        onToggleAlert = { target, enabled ->
                            guestAlerts = guestAlerts.map {
                                if (it.id == target.id) it.copy(enabled = enabled) else it
                            }
                        },
                        onDeleteAlert = { id ->
                            guestAlerts = guestAlerts.filterNot { it.id == id }
                            scope.launch { snackbarHostState.showSnackbar("Price alert deleted") }
                        },
                        onUpdatePreferences = { updated ->
                            ExchangeNotificationManager.updatePreferences(context, updated)
                        },
                        onSendTestPush = {
                            ExchangeNotificationManager.sendTestPushNotification(context, tickers.firstOrNull())
                            scope.launch { snackbarHostState.showSnackbar("Test push notification dispatched") }
                        },
                        onMarkAllRead = { ExchangeNotificationManager.markAllRead(context) },
                        onClearHistory = { ExchangeNotificationManager.clearHistory(context) },
                        onOpenTicker = { ticker ->
                            marketViewModel.selectSymbol(ticker.symbol)
                            navController.navigate(Routes.MARKET_DETAIL)
                        }
                    )
                }
            }
        }
    }

    if (showDepositSheet) {
        DepositModalSheet(
            uid = "guest_preview",
            isBusy = false,
            onDismiss = { showDepositSheet = false },
            onSubmitDeposit = { _, _, _, _, _ ->
                showDepositSheet = false
                signInPromptAction = "submit a manual deposit request"
            },
            onCopiedMessage = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }

    if (showWithdrawSheet) {
        WithdrawModalSheet(
            wallets = emptyList(),
            addressBook = emptyList(),
            hasPin = false,
            verifyPin = { false },
            onSetPin = { signInPromptAction = "configure your 6-digit Security PIN" },
            isBusy = false,
            onDismiss = { showWithdrawSheet = false },
            onSubmitWithdrawal = { _, _, _, _, _, _ ->
                showWithdrawSheet = false
                signInPromptAction = "submit a withdrawal request"
            }
        )
    }

    if (showTransferSheet) {
        TransferModalSheet(
            wallets = emptyList(),
            isBusy = false,
            onDismiss = { showTransferSheet = false },
            onSubmitTransfer = { _, _, _ ->
                showTransferSheet = false
                signInPromptAction = "transfer funds between Spot and Futures"
            }
        )
    }

    val alertSheetSym = createAlertSymbol
    if (alertSheetSym != null) {
        CreatePriceAlertSheet(
            tickers = tickers,
            initialSymbol = alertSheetSym,
            isBusy = false,
            onDismiss = { createAlertSymbol = null },
            onCreateAlert = { sym, base, cond, target, freq, note ->
                val newAlert = PriceAlert(
                    id = UUID.randomUUID().toString(),
                    symbol = sym,
                    baseAsset = base,
                    conditionType = cond.name,
                    targetValue = target,
                    frequency = freq.name,
                    note = note,
                    enabled = true,
                    triggerCount = 0,
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
                guestAlerts = listOf(newAlert) + guestAlerts
                createAlertSymbol = null
                scope.launch { snackbarHostState.showSnackbar("Price alert created for $base/USDT") }
            }
        )
    }

    val exportScope = exportCsvInitialScope
    if (exportScope != null) {
        ExportCsvModalSheet(
            deposits = emptyList(),
            withdrawals = emptyList(),
            orders = emptyList(),
            positions = emptyList(),
            initialScope = exportScope,
            isGuestMode = true,
            onDismiss = { exportCsvInitialScope = null },
            onExportComplete = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onRequestSignIn = {
                exportCsvInitialScope = null
                signInPromptAction = "export your cloud transaction and trade history as CSV"
            }
        )
    }

    val promptReason = signInPromptAction
    if (promptReason != null) {
        GuestSignInPromptSheet(
            actionDescription = promptReason,
            onDismiss = { signInPromptAction = null },
            onSignedIn = {
                signInPromptAction = null
                onSignedIn()
            },
            onReturnToWelcome = {
                signInPromptAction = null
                onExitGuestMode()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestSignInPromptSheet(
    actionDescription: String,
    onDismiss: () -> Unit,
    onSignedIn: () -> Unit,
    onReturnToWelcome: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceDark) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Sign in to Continue",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = "You're currently browsing in Guest Preview. Sign in with Google to $actionDescription with cloud-synced balances.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = BearishRed.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BearishRed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage ?: "",
                        color = BearishRed,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                onClick = {
                    errorMessage = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onSignedIn()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = { isLoading = false }
                    )
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonLime,
                    contentColor = OnNeonLime
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("guest_modal_google_sign_in")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = OnNeonLime,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign in with Google", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, HairlineBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Keep Browsing as Guest", color = TextPrimary)
            }

            TextButton(
                onClick = onReturnToWelcome,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Return to Welcome Screen", color = TextSecondary)
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}
