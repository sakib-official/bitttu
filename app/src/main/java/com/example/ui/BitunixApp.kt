package com.example.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.firebase.ExchangeTradingRepository
import com.example.data.firebase.ExchangeWalletRepository
import com.example.data.model.KycStatus
import com.example.data.model.RequestStatus
import com.example.data.network.MarketDataRepository
import com.example.export.CsvExportScope
import com.example.notifications.ExchangeNotificationManager
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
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
import com.example.ui.screens.ProfileModalSheet
import com.example.ui.screens.TradeScreen
import com.example.ui.screens.TransferModalSheet
import com.example.ui.screens.WithdrawModalSheet
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ExchangeViewModel
import com.example.ui.viewmodel.MarketViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val MARKETS = "markets"
    const val TRADE = "trade"
    const val COPY = "copy"
    const val ASSETS = "assets"
    const val MARKET_DETAIL = "market_detail"
    const val KYC = "kyc"
    const val ADMIN = "admin"
    const val ALERTS = "alerts"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun BitunixApp(
    openAlertsSignal: Int = 0,
    deepLinkAlertSymbol: String? = null
) {
    val marketRepo = remember { MarketDataRepository() }
    val marketViewModel: MarketViewModel = viewModel(
        factory = viewModelFactory {
            initializer { MarketViewModel(marketRepo) }
        }
    )
    val tickers by marketViewModel.tickers.collectAsStateWithLifecycle()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(false) }
    LaunchedEffect(openAlertsSignal) {
        if (openAlertsSignal > 0 && currentUser == null) {
            isGuestMode = true
        }
    }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        if (isGuestMode) {
            GuestExchangeShell(
                marketViewModel = marketViewModel,
                openAlertsSignal = openAlertsSignal,
                deepLinkAlertSymbol = deepLinkAlertSymbol,
                onExitGuestMode = { isGuestMode = false },
                onSignedIn = {
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                }
            )
        } else {
            AuthScreen(
                previewTickers = tickers,
                onAuthSuccess = {
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                },
                onEnterGuestMode = { isGuestMode = true }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedExchangeShell(
                uid = user.uid,
                email = user.email ?: "",
                displayName = user.displayName ?: "Bitunix Trader",
                marketRepo = marketRepo,
                marketViewModel = marketViewModel,
                openAlertsSignal = openAlertsSignal,
                deepLinkAlertSymbol = deepLinkAlertSymbol
            )
        }
    }
}

@Composable
private fun AuthenticatedExchangeShell(
    uid: String,
    email: String,
    displayName: String,
    marketRepo: MarketDataRepository,
    marketViewModel: MarketViewModel,
    openAlertsSignal: Int,
    deepLinkAlertSymbol: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val exchangeViewModel: ExchangeViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                ExchangeViewModel(
                    appContext = app,
                    walletRepo = ExchangeWalletRepository(db),
                    tradingRepo = ExchangeTradingRepository(db),
                    marketRepo = marketRepo,
                    currentUserId = uid,
                    userEmail = email,
                    userDisplayName = displayName
                )
            }
        }
    )

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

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

    val profileState by exchangeViewModel.userProfile.collectAsStateWithLifecycle()
    val walletsState by exchangeViewModel.wallets.collectAsStateWithLifecycle()
    val addressBookState by exchangeViewModel.addressBook.collectAsStateWithLifecycle()
    val priceAlertsState by exchangeViewModel.priceAlerts.collectAsStateWithLifecycle()
    val ordersState by exchangeViewModel.orders.collectAsStateWithLifecycle()
    val positionsState by exchangeViewModel.positions.collectAsStateWithLifecycle()
    val copySubsState by exchangeViewModel.copySubscriptions.collectAsStateWithLifecycle()
    val kycReqState by exchangeViewModel.kycRequests.collectAsStateWithLifecycle()
    val depReqState by exchangeViewModel.depositRequests.collectAsStateWithLifecycle()
    val wdrReqState by exchangeViewModel.withdrawalRequests.collectAsStateWithLifecycle()
    val isBusy by exchangeViewModel.isBusy.collectAsStateWithLifecycle()
    val hideBalances by exchangeViewModel.hideBalances.collectAsStateWithLifecycle()
    val notificationPrefs by ExchangeNotificationManager.preferences.collectAsStateWithLifecycle()
    val notificationHistory by ExchangeNotificationManager.history.collectAsStateWithLifecycle()

    LaunchedEffect(exchangeViewModel) {
        exchangeViewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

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

    val userProfile = (profileState as? UiState.Success)?.data
    val wallets = (walletsState as? UiState.Success)?.data ?: emptyList()
    val addressBook = (addressBookState as? UiState.Success)?.data ?: emptyList()
    val priceAlerts = (priceAlertsState as? UiState.Success)?.data ?: emptyList()
    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()
    val positions = (positionsState as? UiState.Success)?.data ?: emptyList()
    val copySubs = (copySubsState as? UiState.Success)?.data ?: emptyList()
    val kycReqs = (kycReqState as? UiState.Success)?.data ?: emptyList()
    val depReqs = (depReqState as? UiState.Success)?.data ?: emptyList()
    val wdrReqs = (wdrReqState as? UiState.Success)?.data ?: emptyList()

    val pendingAdminCount = remember(kycReqs, depReqs, wdrReqs) {
        kycReqs.count { it.parsedStatus == RequestStatus.PENDING } +
            depReqs.count { it.parsedStatus == RequestStatus.PENDING } +
            wdrReqs.count { it.parsedStatus == RequestStatus.PENDING }
    }
    val activeAlertCount = remember(priceAlerts) { priceAlerts.count { it.enabled } }
    val unreadNotifCount = remember(notificationHistory) { notificationHistory.count { !it.read } }

    val totalEquityUsdt = remember(wallets, positions, copySubs, tickers) {
        exchangeViewModel.computeTotalUsdtEquity(tickers)
    }

    var isFuturesTradeMode by remember { mutableStateOf(false) }
    var showDepositSheet by remember { mutableStateOf(false) }
    var showWithdrawSheet by remember { mutableStateOf(false) }
    var showTransferSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var createAlertSymbol by remember { mutableStateOf<String?>(null) }
    var exportCsvInitialScope by remember { mutableStateOf<CsvExportScope?>(null) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomTabs = remember {
        listOf(
            BottomNavTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            BottomNavTab(Routes.MARKETS, "Markets", Icons.Filled.ShowChart, Icons.Outlined.ShowChart, "nav_markets"),
            BottomNavTab(Routes.TRADE, "Trade", Icons.Filled.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_trade"),
            BottomNavTab(Routes.COPY, "Copy", Icons.Filled.Group, Icons.Outlined.Group, "nav_copy"),
            BottomNavTab(Routes.ASSETS, "Assets", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_assets")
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
                        displayName = userProfile?.displayName ?: displayName,
                        kycStatus = userProfile?.parsedKycStatus ?: KycStatus.UNVERIFIED,
                        totalEquityUsdt = totalEquityUsdt,
                        hideBalances = hideBalances,
                        pendingAdminCount = pendingAdminCount,
                        unreadAlertCount = if (unreadNotifCount > 0) unreadNotifCount else activeAlertCount,
                        tickers = tickers,
                        isLiveConnected = isLiveConnected,
                        onToggleHideBalances = exchangeViewModel::toggleBalanceVisibility,
                        onOpenProfile = { showProfileSheet = true },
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
                        favorites = userProfile?.favoriteSymbols ?: emptyList(),
                        activeAlertCount = activeAlertCount,
                        onOpenAlerts = { navController.navigate(Routes.ALERTS) },
                        onToggleFavorite = exchangeViewModel::toggleFavorite,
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
                        wallets = wallets,
                        orders = orders,
                        positions = positions,
                        isBusy = isBusy,
                        onSelectPair = marketViewModel::selectSymbol,
                        onOpenKlineDetail = { navController.navigate(Routes.MARKET_DETAIL) },
                        onOpenTransfer = { showTransferSheet = true },
                        onOpenExportCsv = { exportCsvInitialScope = CsvExportScope.TRADES_ONLY },
                        onPlaceSpotOrder = { side, orderType, limitPrice, qty ->
                            exchangeViewModel.placeSpotOrder(
                                symbol = activeTicker.symbol,
                                side = side,
                                orderType = orderType,
                                limitPrice = limitPrice,
                                marketPrice = activeTicker.lastPrice,
                                quantity = qty
                            )
                        },
                        onPlaceFuturesOrder = { side, orderType, marginMode, leverage, limitPrice, qty, tp, sl ->
                            exchangeViewModel.placeFuturesOrder(
                                symbol = activeTicker.symbol,
                                side = side,
                                orderType = orderType,
                                marginMode = marginMode,
                                leverage = leverage,
                                limitPrice = limitPrice,
                                markPrice = activeTicker.lastPrice,
                                quantity = qty,
                                tpPrice = tp,
                                slPrice = sl
                            )
                        },
                        onCancelOrder = exchangeViewModel::cancelOrder,
                        onClosePosition = exchangeViewModel::closePosition,
                        onUpdateTpSl = exchangeViewModel::updatePositionTpSl
                    )
                }

                composable(Routes.COPY) {
                    val futuresAvailUsdt = wallets.firstOrNull { it.asset == "USDT" }?.futuresAvailable ?: 0.0
                    CopyTradingScreen(
                        futuresAvailableUsdt = futuresAvailUsdt,
                        subscriptions = copySubs,
                        isBusy = isBusy,
                        onStartCopy = { trader, mode, perOrder, alloc, sl ->
                            exchangeViewModel.startCopyTrade(trader, mode, perOrder, alloc, sl)
                        },
                        onStopCopy = exchangeViewModel::stopCopyTrade,
                        onOpenTransfer = { showTransferSheet = true }
                    )
                }

                composable(Routes.ASSETS) {
                    AssetsScreen(
                        totalEquityUsdt = totalEquityUsdt,
                        hideBalances = hideBalances,
                        wallets = wallets,
                        tickers = tickers,
                        addressBook = addressBook,
                        deposits = depReqs,
                        withdrawals = wdrReqs,
                        positions = positions,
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
                        onAddAddress = { label, asset, net, addr, memo, whitelist ->
                            exchangeViewModel.addExternalAddress(label, asset, net, addr, memo, whitelist)
                        },
                        onDeleteAddress = exchangeViewModel::deleteExternalAddress
                    )
                }

                composable(Routes.MARKET_DETAIL) {
                    val activeTicker = selectedTicker ?: tickers.first()
                    val favs = userProfile?.favoriteSymbols ?: emptyList()
                    val coinAlerts = priceAlerts.count { it.enabled && it.symbol == activeTicker.symbol }
                    MarketDetailScreen(
                        ticker = activeTicker,
                        candles = candles,
                        selectedInterval = selectedInterval,
                        orderBook = orderBook,
                        recentTrades = recentTrades,
                        isFavorite = activeTicker.symbol in favs,
                        activeCoinAlertCount = coinAlerts,
                        onSelectInterval = marketViewModel::selectInterval,
                        onToggleFavorite = { exchangeViewModel.toggleFavorite(activeTicker.symbol) },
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
                        userProfile = userProfile,
                        isBusy = isBusy,
                        onBack = { navController.popBackStack() },
                        onSubmitKyc = { name, country, docType, docNum, front, back, selfie ->
                            exchangeViewModel.submitKyc(
                                name, country, docType, docNum, front, back, selfie
                            ) { navController.popBackStack() }
                        }
                    )
                }

                composable(Routes.ADMIN) {
                    AdminReviewScreen(
                        isGlobalAdmin = exchangeViewModel.isGlobalAdmin,
                        kycRequests = kycReqs,
                        depositRequests = depReqs,
                        withdrawalRequests = wdrReqs,
                        isBusy = isBusy,
                        onBack = { navController.popBackStack() },
                        onReviewKyc = exchangeViewModel::reviewKyc,
                        onReviewDeposit = exchangeViewModel::reviewDeposit,
                        onReviewWithdrawal = exchangeViewModel::reviewWithdrawal
                    )
                }

                composable(Routes.ALERTS) {
                    PriceAlertsScreen(
                        alerts = priceAlerts,
                        tickers = tickers,
                        preferences = notificationPrefs,
                        notificationHistory = notificationHistory,
                        onBack = { navController.popBackStack() },
                        onCreateAlertClick = {
                            createAlertSymbol = selectedTicker?.symbol ?: tickers.firstOrNull()?.symbol ?: "BTCUSDT"
                        },
                        onToggleAlert = exchangeViewModel::togglePriceAlert,
                        onDeleteAlert = exchangeViewModel::deletePriceAlert,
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
            uid = uid,
            isBusy = isBusy,
            onDismiss = { showDepositSheet = false },
            onSubmitDeposit = { asset, net, amt, txId, receipt ->
                exchangeViewModel.submitDeposit(asset, net, amt, txId, receipt) {
                    showDepositSheet = false
                }
            },
            onCopiedMessage = { msg ->
                // Triggered synchronously without needing coroutine launch
            }
        )
    }

    if (showWithdrawSheet) {
        WithdrawModalSheet(
            wallets = wallets,
            addressBook = addressBook,
            hasPin = userProfile?.hasWithdrawalPin == true,
            verifyPin = exchangeViewModel::verifyPin,
            onSetPin = { pin -> exchangeViewModel.setWithdrawalPin(pin) },
            isBusy = isBusy,
            onDismiss = { showWithdrawSheet = false },
            onSubmitWithdrawal = { asset, net, addr, label, amt, fee ->
                exchangeViewModel.submitWithdrawal(asset, net, addr, label, amt, fee) {
                    showWithdrawSheet = false
                }
            }
        )
    }

    if (showTransferSheet) {
        TransferModalSheet(
            wallets = wallets,
            isBusy = isBusy,
            onDismiss = { showTransferSheet = false },
            onSubmitTransfer = { asset, amt, spotToFutures ->
                exchangeViewModel.transferFunds(asset, amt, spotToFutures) {
                    showTransferSheet = false
                }
            }
        )
    }

    if (showProfileSheet) {
        ProfileModalSheet(
            userProfile = userProfile,
            userEmail = email,
            isGlobalAdmin = exchangeViewModel.isGlobalAdmin,
            pendingAdminCount = pendingAdminCount,
            activeAlertCount = activeAlertCount,
            onDismiss = { showProfileSheet = false },
            onOpenKyc = { navController.navigate(Routes.KYC) },
            onOpenAdmin = { navController.navigate(Routes.ADMIN) },
            onOpenAlerts = { navController.navigate(Routes.ALERTS) },
            onOpenExportCsv = { exportCsvInitialScope = CsvExportScope.ALL_HISTORY },
            onSavePin = { pin -> exchangeViewModel.setWithdrawalPin(pin) },
            onSignOut = { signOutUser(credentialManager, scope) }
        )
    }

    val alertSheetSym = createAlertSymbol
    if (alertSheetSym != null) {
        CreatePriceAlertSheet(
            tickers = tickers,
            initialSymbol = alertSheetSym,
            isBusy = isBusy,
            onDismiss = { createAlertSymbol = null },
            onCreateAlert = { sym, base, cond, target, freq, note ->
                exchangeViewModel.createPriceAlert(sym, base, cond, target, freq, note) {
                    createAlertSymbol = null
                }
            }
        )
    }

    val exportScope = exportCsvInitialScope
    if (exportScope != null) {
        ExportCsvModalSheet(
            deposits = depReqs,
            withdrawals = wdrReqs,
            orders = orders,
            positions = positions,
            initialScope = exportScope,
            isGuestMode = false,
            onDismiss = { exportCsvInitialScope = null },
            onExportComplete = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }
}
