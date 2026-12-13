package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Candle
import com.example.data.model.KlineInterval
import com.example.data.model.MarketTicker
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.PortfolioRange
import com.example.data.model.RecentTrade
import com.example.data.network.MarketDataRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MarketViewModel(
    private val marketRepository: MarketDataRepository = MarketDataRepository()
) : ViewModel() {

    val tickers: StateFlow<List<MarketTicker>> = marketRepository.tickers
    val isLiveConnected: StateFlow<Boolean> = marketRepository.isLiveConnected

    private val _selectedSymbol = MutableStateFlow("BTCUSDT")
    val selectedSymbol: StateFlow<String> = _selectedSymbol.asStateFlow()

    private val _selectedInterval = MutableStateFlow(KlineInterval.M15)
    val selectedInterval: StateFlow<KlineInterval> = _selectedInterval.asStateFlow()

    private val _portfolioRange = MutableStateFlow(PortfolioRange.D7)
    val portfolioRange: StateFlow<PortfolioRange> = _portfolioRange.asStateFlow()

    private val _portfolioPriceHistories = MutableStateFlow<Map<String, List<Pair<Long, Double>>>>(emptyMap())
    val portfolioPriceHistories: StateFlow<Map<String, List<Pair<Long, Double>>>> = _portfolioPriceHistories.asStateFlow()

    private val _isPortfolioHistoryLoading = MutableStateFlow(false)
    val isPortfolioHistoryLoading: StateFlow<Boolean> = _isPortfolioHistoryLoading.asStateFlow()

    private var portfolioFetchJob: Job? = null

    val selectedTicker: StateFlow<MarketTicker?> = combine(tickers, selectedSymbol) { list, sym ->
        list.firstOrNull { it.symbol == sym } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val candles: StateFlow<List<Candle>> = combine(selectedSymbol, selectedInterval) { sym, interval ->
        sym to interval
    }.flatMapLatest { (sym, interval) ->
        marketRepository.observeCandles(sym, interval)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val orderBook: StateFlow<OrderBookSnapshot?> = selectedSymbol
        .flatMapLatest { sym -> marketRepository.observeOrderBook(sym) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val recentTrades: StateFlow<List<RecentTrade>> = selectedSymbol
        .flatMapLatest { sym -> marketRepository.observeRecentTrades(sym) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun selectSymbol(symbol: String) {
        _selectedSymbol.value = symbol
    }

    fun selectInterval(interval: KlineInterval) {
        _selectedInterval.value = interval
    }

    fun selectPortfolioRange(range: PortfolioRange) {
        _portfolioRange.value = range
    }

    fun loadPortfolioHistory(baseAssets: Set<String>, range: PortfolioRange = _portfolioRange.value) {
        portfolioFetchJob?.cancel()
        portfolioFetchJob = viewModelScope.launch {
            _isPortfolioHistoryLoading.value = true
            try {
                val histories = marketRepository.fetchPortfolioPriceHistories(baseAssets, range)
                _portfolioPriceHistories.value = histories
            } finally {
                _isPortfolioHistoryLoading.value = false
            }
        }
    }
}
