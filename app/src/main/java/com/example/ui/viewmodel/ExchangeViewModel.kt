package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ExchangeTradingRepository
import com.example.data.firebase.ExchangeWalletRepository
import com.example.data.model.AlertConditionType
import com.example.data.model.AlertFrequency
import com.example.data.model.CopyMode
import com.example.data.model.CopySubscription
import com.example.data.model.DepositRequest
import com.example.data.model.ExchangeOrder
import com.example.data.model.ExternalAddress
import com.example.data.model.FuturesPosition
import com.example.data.model.KycDocumentType
import com.example.data.model.KycRequest
import com.example.data.model.LeadTrader
import com.example.data.model.MarginMode
import com.example.data.model.MarketTicker
import com.example.data.model.MarketType
import com.example.data.model.OrderSide
import com.example.data.model.OrderStatus
import com.example.data.model.OrderType
import com.example.data.model.PositionStatus
import com.example.data.model.PriceAlert
import com.example.data.model.UserProfile
import com.example.data.model.WalletBalance
import com.example.data.model.WithdrawalRequest
import com.example.data.network.MarketDataRepository
import com.example.notifications.ExchangeNotificationManager
import com.example.notifications.PriceAlertEvaluator
import com.example.notifications.PriceAlertJobService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class ExchangeViewModel(
    private val appContext: Application,
    private val walletRepo: ExchangeWalletRepository,
    private val tradingRepo: ExchangeTradingRepository,
    private val marketRepo: MarketDataRepository,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String
) : ViewModel() {

    val isGlobalAdmin: Boolean = walletRepo.isPlatformAdmin()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _hideBalances = MutableStateFlow(false)
    val hideBalances: StateFlow<Boolean> = _hideBalances.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    val userProfile: StateFlow<UiState<UserProfile?>> = walletRepo.observeUserProfile(currentUserId)
        .toUiState("profile")

    val wallets: StateFlow<UiState<List<WalletBalance>>> = walletRepo.observeWallets(currentUserId)
        .toUiState("wallets")

    val addressBook: StateFlow<UiState<List<ExternalAddress>>> = walletRepo.observeAddressBook(currentUserId)
        .toUiState("address book")

    val priceAlerts: StateFlow<UiState<List<PriceAlert>>> = walletRepo.observePriceAlerts(currentUserId)
        .toUiState("price alerts")

    val orders: StateFlow<UiState<List<ExchangeOrder>>> = tradingRepo.observeOrders(currentUserId)
        .toUiState("orders")

    val positions: StateFlow<UiState<List<FuturesPosition>>> = tradingRepo.observePositions(currentUserId)
        .toUiState("positions")

    val copySubscriptions: StateFlow<UiState<List<CopySubscription>>> = tradingRepo.observeCopySubscriptions(currentUserId)
        .toUiState("copy trades")

    val kycRequests: StateFlow<UiState<List<KycRequest>>> = walletRepo.observeKycRequests(currentUserId, isGlobalAdmin)
        .toUiState("KYC requests")

    val depositRequests: StateFlow<UiState<List<DepositRequest>>> = walletRepo.observeDepositRequests(currentUserId, isGlobalAdmin)
        .toUiState("deposit requests")

    val withdrawalRequests: StateFlow<UiState<List<WithdrawalRequest>>> = walletRepo.observeWithdrawalRequests(currentUserId, isGlobalAdmin)
        .toUiState("withdrawal requests")

    private val settledIds = mutableSetOf<String>()
    private val alertCooldownMap = mutableMapOf<String, Long>()

    init {
        ExchangeNotificationManager.init(appContext)
        viewModelScope.launch {
            walletRepo.ensureUserInitialized(currentUserId, userEmail, userDisplayName)
                .onFailure { _toastMessage.tryEmit(it.message ?: "Account initialization failed") }
        }
        observeAutoExecution()
        observePriceAlertsMonitor()
    }

    private fun observeAutoExecution() {
        viewModelScope.launch {
            combine(marketRepo.tickers, orders, positions) { tickerList, orderState, posState ->
                Triple(tickerList, orderState, posState)
            }.collect { (tickerList, orderState, posState) ->
                val priceMap = tickerList.associateBy { it.symbol }
                if (orderState is UiState.Success) {
                    orderState.data.filter {
                        it.parsedMarketType == MarketType.SPOT && it.parsedStatus == OrderStatus.OPEN
                    }.forEach { order ->
                        val mark = priceMap[order.symbol]?.lastPrice ?: return@forEach
                        val shouldFill = (order.parsedSide == OrderSide.BUY && mark <= order.price) ||
                            (order.parsedSide == OrderSide.SELL && mark >= order.price)
                        if (shouldFill && settledIds.add("ord_${order.id}")) {
                            tradingRepo.fillOpenSpotLimitOrder(currentUserId, order, mark)
                                .onSuccess {
                                    val msg = "Limit order filled: ${order.symbol} @ $mark"
                                    _toastMessage.tryEmit(msg)
                                    ExchangeNotificationManager.postExchangeEventNotification(
                                        context = appContext,
                                        title = "Spot Limit Filled",
                                        body = msg,
                                        symbol = order.symbol,
                                        category = "ORDER"
                                    )
                                }
                                .onFailure { settledIds.remove("ord_${order.id}") }
                        }
                    }
                }
                if (posState is UiState.Success) {
                    posState.data.filter { it.parsedStatus == PositionStatus.OPEN }.forEach { pos ->
                        val mark = priceMap[pos.symbol]?.lastPrice ?: return@forEach
                        val tpHit = pos.tpPrice != null && ((pos.parsedSide == OrderSide.LONG && mark >= pos.tpPrice) ||
                            (pos.parsedSide == OrderSide.SHORT && mark <= pos.tpPrice))
                        val slHit = pos.slPrice != null && ((pos.parsedSide == OrderSide.LONG && mark <= pos.slPrice) ||
                            (pos.parsedSide == OrderSide.SHORT && mark >= pos.slPrice))
                        val liqPrice = pos.estimatedLiquidationPrice()
                        val liqHit = (pos.parsedSide == OrderSide.LONG && mark <= liqPrice) ||
                            (pos.parsedSide == OrderSide.SHORT && mark >= liqPrice)
                        if ((tpHit || slHit || liqHit) && settledIds.add("pos_${pos.id}")) {
                            val reason = when {
                                tpHit -> "Take Profit"
                                slHit -> "Stop Loss"
                                else -> "Liquidation"
                            }
                            tradingRepo.closeFuturesPosition(currentUserId, pos, mark)
                                .onSuccess {
                                    val msg = "$reason triggered for ${pos.symbol} @ $mark"
                                    _toastMessage.tryEmit(msg)
                                    ExchangeNotificationManager.postExchangeEventNotification(
                                        context = appContext,
                                        title = "$reason Executed",
                                        body = msg,
                                        symbol = pos.symbol,
                                        category = "ORDER"
                                    )
                                }
                                .onFailure { settledIds.remove("pos_${pos.id}") }
                        }
                    }
                }
            }
        }
    }

    private fun observePriceAlertsMonitor() {
        viewModelScope.launch {
            priceAlerts.collect { state ->
                if (state is UiState.Success) {
                    ExchangeNotificationManager.syncCachedAlerts(appContext, state.data)
                    if (state.data.any { it.enabled }) {
                        PriceAlertJobService.schedule(appContext)
                    } else {
                        PriceAlertJobService.cancel(appContext)
                    }
                }
            }
        }
        viewModelScope.launch {
            combine(marketRepo.tickers, priceAlerts) { tickerList, alertState ->
                tickerList to alertState
            }.collect { (tickerList, alertState) ->
                if (alertState !is UiState.Success) return@collect
                val priceMap = tickerList.associateBy { it.symbol }
                val now = System.currentTimeMillis()
                alertState.data.filter { it.enabled }.forEach { alert ->
                    val ticker = priceMap[alert.symbol] ?: return@forEach
                    val lastFire = maxOf(
                        alertCooldownMap[alert.id] ?: 0L,
                        alert.lastTriggeredAt?.toDate()?.time ?: 0L
                    )
                    val cooldownPassed = if (alert.parsedFrequency == AlertFrequency.ONCE) {
                        (alertCooldownMap[alert.id] ?: 0L) == 0L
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
                        alertCooldownMap[alert.id] = now
                        ExchangeNotificationManager.postPriceAlertNotification(
                            context = appContext,
                            baseAsset = alert.baseAsset,
                            symbol = alert.symbol,
                            condition = alert.parsedCondition,
                            targetValue = alert.targetValue,
                            triggeredPrice = ticker.lastPrice,
                            changePercent = ticker.priceChangePercent,
                            note = alert.note
                        )
                        _toastMessage.tryEmit(
                            "Alert Triggered: ${alert.baseAsset}/USDT (${PriceAlertEvaluator.formatConditionDescription(alert.parsedCondition, alert.targetValue)})"
                        )
                        walletRepo.recordPriceAlertTriggered(currentUserId, alert, ticker.lastPrice)
                            .onFailure {
                                if (alert.parsedFrequency == AlertFrequency.ONCE) {
                                    alertCooldownMap.remove(alert.id)
                                }
                            }
                    }
                }
            }
        }
    }

    fun toggleBalanceVisibility() {
        _hideBalances.value = !_hideBalances.value
    }

    fun toggleFavorite(symbol: String) {
        val current = (userProfile.value as? UiState.Success)?.data?.favoriteSymbols ?: emptyList()
        viewModelScope.launch {
            walletRepo.toggleFavoriteSymbol(currentUserId, symbol, current)
                .onFailure { _toastMessage.tryEmit(it.message ?: "Failed to update favorite") }
        }
    }

    fun setWithdrawalPin(pin: String, onSuccess: () -> Unit = {}) {
        runAction("Security PIN saved") {
            walletRepo.setWithdrawalPin(currentUserId, pin)
                .onSuccess { onSuccess() }
        }
    }

    fun verifyPin(pin: String): Boolean {
        val hash = (userProfile.value as? UiState.Success)?.data?.pinHash
        return walletRepo.verifyPin(pin, hash)
    }

    fun transferFunds(asset: String, amount: Double, spotToFutures: Boolean, onSuccess: () -> Unit = {}) {
        val dir = if (spotToFutures) "Spot -> Futures" else "Futures -> Spot"
        runAction("Transferred $amount $asset ($dir)") {
            walletRepo.internalTransfer(currentUserId, asset, amount, spotToFutures)
                .onSuccess { onSuccess() }
        }
    }

    fun placeSpotOrder(
        symbol: String,
        side: OrderSide,
        orderType: OrderType,
        limitPrice: Double,
        marketPrice: Double,
        quantity: Double,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            tradingRepo.placeSpotOrder(currentUserId, symbol, side, orderType, limitPrice, marketPrice, quantity)
                .onSuccess { status ->
                    val label = if (status == OrderStatus.FILLED) "Order filled" else "Limit order placed"
                    _toastMessage.tryEmit("$label: ${side.name} $symbol")
                    onDone()
                }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Order failed") }
            _isBusy.value = false
        }
    }

    fun cancelOrder(order: ExchangeOrder) {
        runAction("Order cancelled") {
            tradingRepo.cancelOrder(currentUserId, order)
        }
    }

    fun placeFuturesOrder(
        symbol: String,
        side: OrderSide,
        orderType: OrderType,
        marginMode: MarginMode,
        leverage: Int,
        limitPrice: Double,
        markPrice: Double,
        quantity: Double,
        tpPrice: Double?,
        slPrice: Double?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            tradingRepo.placeFuturesOrder(
                currentUserId, symbol, side, orderType, marginMode, leverage, limitPrice, markPrice, quantity, tpPrice, slPrice
            ).onSuccess { status ->
                val label = if (status == OrderStatus.FILLED) "Position opened" else "Futures limit order placed"
                _toastMessage.tryEmit("$label: ${side.name} ${leverage}x $symbol")
                onDone()
            }.onFailure { _toastMessage.tryEmit(it.message ?: "Futures order failed") }
            _isBusy.value = false
        }
    }

    fun closePosition(position: FuturesPosition, markPrice: Double) {
        viewModelScope.launch {
            _isBusy.value = true
            tradingRepo.closeFuturesPosition(currentUserId, position, markPrice)
                .onSuccess { pnl ->
                    val sign = if (pnl >= 0) "+" else ""
                    _toastMessage.tryEmit("Closed ${position.symbol} (${sign}${"%.2f".format(pnl)} USDT)")
                }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Failed to close position") }
            _isBusy.value = false
        }
    }

    fun updatePositionTpSl(positionId: String, tp: Double?, sl: Double?, onDone: () -> Unit = {}) {
        runAction("TP/SL updated") {
            tradingRepo.updatePositionTpSl(currentUserId, positionId, tp, sl)
                .onSuccess { onDone() }
        }
    }

    fun startCopyTrade(
        trader: LeadTrader,
        copyMode: CopyMode,
        amountPerOrder: Double,
        allocatedMargin: Double,
        stopLossPercent: Double,
        onDone: () -> Unit = {}
    ) {
        runAction("Now copying ${trader.name}") {
            tradingRepo.startCopyTrade(currentUserId, trader, copyMode, amountPerOrder, allocatedMargin, stopLossPercent)
                .onSuccess { onDone() }
        }
    }

    fun stopCopyTrade(sub: CopySubscription) {
        runAction("Stopped copying ${sub.traderName}") {
            tradingRepo.stopCopyTrade(currentUserId, sub)
        }
    }

    fun addExternalAddress(
        label: String,
        asset: String,
        network: String,
        address: String,
        memoTag: String?,
        whitelisted: Boolean,
        onDone: () -> Unit = {}
    ) {
        runAction("Address saved to Address Book") {
            walletRepo.addExternalAddress(currentUserId, label, asset, network, address, memoTag, whitelisted)
                .onSuccess { onDone() }
        }
    }

    fun deleteExternalAddress(addressId: String) {
        runAction("Address removed") {
            walletRepo.deleteExternalAddress(currentUserId, addressId)
        }
    }

    fun submitKyc(
        fullName: String,
        country: String,
        docType: KycDocumentType,
        docNumber: String,
        frontLabel: String,
        backLabel: String?,
        selfieLabel: String,
        onDone: () -> Unit = {}
    ) {
        runAction("KYC submitted for manual review") {
            walletRepo.submitKycRequest(
                currentUserId, userEmail, fullName, country, docType, docNumber, frontLabel, backLabel, selfieLabel
            ).onSuccess { onDone() }
        }
    }

    fun submitDeposit(
        asset: String,
        network: String,
        amount: Double,
        txId: String,
        receiptLabel: String?,
        onDone: () -> Unit = {}
    ) {
        runAction("Deposit request submitted (Pending review)") {
            walletRepo.submitDepositRequest(currentUserId, userEmail, asset, network, amount, txId, receiptLabel)
                .onSuccess { onDone() }
        }
    }

    fun submitWithdrawal(
        asset: String,
        network: String,
        destinationAddress: String,
        destinationLabel: String,
        amount: Double,
        networkFee: Double,
        onDone: () -> Unit = {}
    ) {
        runAction("Withdrawal submitted (Funds locked pending review)") {
            walletRepo.submitWithdrawalRequest(
                currentUserId, userEmail, asset, network, destinationAddress, destinationLabel, amount, networkFee
            ).onSuccess { onDone() }
        }
    }

    fun createPriceAlert(
        symbol: String,
        baseAsset: String,
        conditionType: AlertConditionType,
        targetValue: Double,
        frequency: AlertFrequency,
        note: String?,
        onDone: () -> Unit = {}
    ) {
        runAction("Price alert created for $baseAsset/USDT") {
            walletRepo.createPriceAlert(
                currentUserId, symbol, baseAsset, conditionType, targetValue, frequency, note
            ).onSuccess { onDone() }
        }
    }

    fun togglePriceAlert(alert: PriceAlert, enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) alertCooldownMap.remove(alert.id)
            walletRepo.togglePriceAlert(currentUserId, alert.id, enabled)
                .onFailure { _toastMessage.tryEmit(it.message ?: "Failed to update alert") }
        }
    }

    fun deletePriceAlert(alertId: String) {
        runAction("Price alert deleted") {
            alertCooldownMap.remove(alertId)
            walletRepo.deletePriceAlert(currentUserId, alertId)
        }
    }

    fun reviewKyc(request: KycRequest, approve: Boolean, note: String) {
        val msg = if (approve) "KYC approved" else "KYC rejected"
        runAction(msg) {
            walletRepo.reviewKycRequest(request, approve, note).onSuccess {
                ExchangeNotificationManager.postExchangeEventNotification(
                    context = appContext,
                    title = "KYC Review Update",
                    body = "$msg (${request.fullName})",
                    category = "ACCOUNT"
                )
            }
        }
    }

    fun reviewDeposit(request: DepositRequest, approve: Boolean, note: String) {
        val msg = if (approve) "Deposit approved & credited" else "Deposit rejected"
        runAction(msg) {
            walletRepo.reviewDepositRequest(request, approve, note).onSuccess {
                ExchangeNotificationManager.postExchangeEventNotification(
                    context = appContext,
                    title = "Deposit Update",
                    body = "$msg: ${request.amount} ${request.asset}",
                    symbol = if (request.asset == "USDT") null else "${request.asset}USDT",
                    category = "ACCOUNT"
                )
            }
        }
    }

    fun reviewWithdrawal(request: WithdrawalRequest, approve: Boolean, note: String) {
        val msg = if (approve) "Withdrawal approved" else "Withdrawal rejected & refunded"
        runAction(msg) {
            walletRepo.reviewWithdrawalRequest(request, approve, note).onSuccess {
                ExchangeNotificationManager.postExchangeEventNotification(
                    context = appContext,
                    title = "Withdrawal Update",
                    body = "$msg: ${request.amount} ${request.asset}",
                    symbol = if (request.asset == "USDT") null else "${request.asset}USDT",
                    category = "ACCOUNT"
                )
            }
        }
    }

    fun computeTotalUsdtEquity(tickers: List<MarketTicker>): Double {
        val walletList = (wallets.value as? UiState.Success)?.data ?: return 0.0
        val priceMap = tickers.associateBy { it.baseAsset }
        val walletEquity = walletList.sumOf { w ->
            val price = if (w.asset == "USDT") 1.0 else (priceMap[w.asset]?.lastPrice ?: 0.0)
            w.totalAssetAmount * price
        }
        val openPositions = (positions.value as? UiState.Success)?.data
            ?.filter { it.parsedStatus == PositionStatus.OPEN } ?: emptyList()
        val fullTickerMap = tickers.associateBy { it.symbol }
        val positionsEquity = openPositions.sumOf { pos ->
            val mark = fullTickerMap[pos.symbol]?.lastPrice ?: pos.entryPrice
            (pos.margin + pos.unrealizedPnl(mark)).coerceAtLeast(0.0)
        }
        val activeCopyMargin = (copySubscriptions.value as? UiState.Success)?.data
            ?.filter { it.status == "ACTIVE" }
            ?.sumOf { (it.allocatedMargin + it.realizedPnl).coerceAtLeast(0.0) } ?: 0.0
        return walletEquity + positionsEquity + activeCopyMargin
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Any>) {
        viewModelScope.launch {
            _isBusy.value = true
            block()
                .onSuccess { _toastMessage.tryEmit(successMessage) }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Action failed") }
            _isBusy.value = false
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiState.Loading
            )

    companion object {
        private const val TAG = "ExchangeVM"
    }
}
