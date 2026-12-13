package com.example.data.network

import android.util.Log
import com.example.data.model.Candle
import com.example.data.model.ExchangeCatalog
import com.example.data.model.KlineInterval
import com.example.data.model.MarketTicker
import com.example.data.model.OrderBookLevel
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.PortfolioRange
import com.example.data.model.RecentTrade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class MarketDataRepository {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _tickers = MutableStateFlow(seedFallbackTickers())
    val tickers: StateFlow<List<MarketTicker>> = _tickers.asStateFlow()

    private val _isLiveConnected = MutableStateFlow(false)
    val isLiveConnected: StateFlow<Boolean> = _isLiveConnected.asStateFlow()

    private var webSocket: WebSocket? = null
    private val sparklineCache = mutableMapOf<String, MutableList<Double>>()
    private val historicalCloseCache = ConcurrentHashMap<String, Pair<Long, List<Pair<Long, Double>>>>()

    init {
        startMarketFeed()
    }

    private fun startMarketFeed() {
        scope.launch {
            fetch24hTickers()
            connectMiniTickerStream()
            while (isActive) {
                delay(8_000L)
                fetch24hTickers()
            }
        }
    }

    private suspend fun fetch24hTickers() = withContext(Dispatchers.IO) {
        try {
            val symbolsJson = JSONArray(ExchangeCatalog.majorPairs).toString()
            val encoded = URLEncoder.encode(symbolsJson, "UTF-8")
            val url = "https://data-api.binance.vision/api/v3/ticker/24hr?symbols=$encoded"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext
                val body = resp.body?.string() ?: return@withContext
                val arr = JSONArray(body)
                val map = _tickers.value.associateBy { it.symbol }.toMutableMap()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val symbol = obj.getString("symbol")
                    if (symbol !in ExchangeCatalog.majorPairs) continue
                    val last = obj.optString("lastPrice").toDoubleOrNull() ?: continue
                    val pct = obj.optString("priceChangePercent").toDoubleOrNull() ?: 0.0
                    val high = obj.optString("highPrice").toDoubleOrNull() ?: last
                    val low = obj.optString("lowPrice").toDoubleOrNull() ?: last
                    val vol = obj.optString("volume").toDoubleOrNull() ?: 0.0
                    val qVol = obj.optString("quoteVolume").toDoubleOrNull() ?: 0.0
                    val spark = updateSparkline(symbol, last, pct)
                    map[symbol] = MarketTicker(
                        symbol = symbol,
                        baseAsset = symbol.removeSuffix("USDT"),
                        quoteAsset = "USDT",
                        lastPrice = last,
                        priceChangePercent = pct,
                        high24h = high,
                        low24h = low,
                        volume24h = vol,
                        quoteVolume24h = qVol,
                        sparkline = spark,
                        maxLeverage = ExchangeCatalog.pairMaxLeverage[symbol] ?: 50
                    )
                }
                val ordered = ExchangeCatalog.majorPairs.mapNotNull { map[it] }
                if (ordered.isNotEmpty()) {
                    _tickers.value = ordered
                    _isLiveConnected.value = true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Ticker fetch failed, keeping last snapshot: ${e.message}")
        }
    }

    private fun connectMiniTickerStream() {
        try {
            webSocket?.cancel()
            val request = Request.Builder()
                .url("wss://data-stream.binance.vision/ws/!miniTicker@arr")
                .build()
            webSocket = client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _isLiveConnected.value = true
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    try {
                        val arr = JSONArray(text)
                        val map = _tickers.value.associateBy { it.symbol }.toMutableMap()
                        var changed = false
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val symbol = obj.optString("s")
                            if (symbol !in ExchangeCatalog.majorPairs) continue
                            val close = obj.optString("c").toDoubleOrNull() ?: continue
                            val open = obj.optString("o").toDoubleOrNull() ?: close
                            val high = obj.optString("h").toDoubleOrNull() ?: close
                            val low = obj.optString("l").toDoubleOrNull() ?: close
                            val vol = obj.optString("v").toDoubleOrNull() ?: 0.0
                            val qVol = obj.optString("q").toDoubleOrNull() ?: 0.0
                            val pct = if (open > 0.0) ((close - open) / open) * 100.0 else 0.0
                            val spark = updateSparkline(symbol, close, pct)
                            map[symbol] = MarketTicker(
                                symbol = symbol,
                                baseAsset = symbol.removeSuffix("USDT"),
                                quoteAsset = "USDT",
                                lastPrice = close,
                                priceChangePercent = pct,
                                high24h = high,
                                low24h = low,
                                volume24h = vol,
                                quoteVolume24h = qVol,
                                sparkline = spark,
                                maxLeverage = ExchangeCatalog.pairMaxLeverage[symbol] ?: 50
                            )
                            changed = true
                        }
                        if (changed) {
                            _tickers.value = ExchangeCatalog.majorPairs.mapNotNull { map[it] }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "WS parse warning: ${e.message}")
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _isLiveConnected.value = false
                    scope.launch {
                        delay(5_000L)
                        connectMiniTickerStream()
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    _isLiveConnected.value = false
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "WebSocket open failed: ${e.message}")
        }
    }

    fun observeCandles(symbol: String, interval: KlineInterval): Flow<List<Candle>> = flow {
        var first = true
        while (true) {
            val candles = fetchKlines(symbol, interval)
            if (candles.isNotEmpty()) {
                emit(candles)
            } else if (first) {
                emit(generateFallbackCandles(symbol))
            }
            first = false
            delay(3_000L)
        }
    }

    fun observeOrderBook(symbol: String): Flow<OrderBookSnapshot> = flow {
        var first = true
        while (true) {
            val book = fetchOrderBook(symbol)
            if (book != null) {
                emit(book)
            } else if (first) {
                emit(generateFallbackOrderBook(symbol))
            }
            first = false
            delay(1_500L)
        }
    }

    fun observeRecentTrades(symbol: String): Flow<List<RecentTrade>> = flow {
        while (true) {
            val trades = fetchRecentTrades(symbol)
            if (trades.isNotEmpty()) {
                emit(trades)
            }
            delay(2_500L)
        }
    }

    private suspend fun fetchKlines(symbol: String, interval: KlineInterval): List<Candle> =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://data-api.binance.vision/api/v3/klines?symbol=$symbol&interval=${interval.apiValue}&limit=90"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList()
                    val body = resp.body?.string() ?: return@withContext emptyList()
                    val arr = JSONArray(body)
                    val list = ArrayList<Candle>(arr.length())
                    for (i in 0 until arr.length()) {
                        val row = arr.getJSONArray(i)
                        list.add(
                            Candle(
                                openTime = row.getLong(0),
                                open = row.getString(1).toDouble(),
                                high = row.getString(2).toDouble(),
                                low = row.getString(3).toDouble(),
                                close = row.getString(4).toDouble(),
                                volume = row.getString(5).toDouble(),
                                closeTime = row.getLong(6)
                            )
                        )
                    }
                    list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Klines error for $symbol: ${e.message}")
                emptyList()
            }
        }

    suspend fun fetchPortfolioPriceHistories(
        baseAssets: Set<String>,
        range: PortfolioRange
    ): Map<String, List<Pair<Long, Double>>> = coroutineScope {
        val supportedBases = (baseAssets + "BTC")
            .filter { it != "USDT" && "${it}USDT" in ExchangeCatalog.majorPairs }
            .distinct()

        val deferred = supportedBases.map { base ->
            async(Dispatchers.IO) {
                base to fetchHistoricalCloseSeries("${base}USDT", range)
            }
        }
        deferred.awaitAll().toMap()
    }

    private suspend fun fetchHistoricalCloseSeries(
        symbol: String,
        range: PortfolioRange
    ): List<Pair<Long, Double>> = withContext(Dispatchers.IO) {
        val cacheKey = "${symbol}_${range.name}"
        val now = System.currentTimeMillis()
        val cached = historicalCloseCache[cacheKey]
        if (cached != null && now - cached.first < 5 * 60_000L && cached.second.isNotEmpty()) {
            return@withContext cached.second
        }
        try {
            val url = "https://data-api.binance.vision/api/v3/klines?symbol=$symbol&interval=${range.binanceInterval}&limit=${range.candleLimit}"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string()
                    if (!body.isNullOrBlank()) {
                        val arr = JSONArray(body)
                        val list = ArrayList<Pair<Long, Double>>(arr.length())
                        for (i in 0 until arr.length()) {
                            val row = arr.getJSONArray(i)
                            list.add(row.getLong(0) to row.getString(4).toDouble())
                        }
                        if (list.isNotEmpty()) {
                            historicalCloseCache[cacheKey] = now to list
                            return@withContext list
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Historical klines fallback for $symbol (${range.label}): ${e.message}")
        }
        generateFallbackCloseSeries(symbol, range)
    }

    private fun generateFallbackCloseSeries(
        symbol: String,
        range: PortfolioRange
    ): List<Pair<Long, Double>> {
        val latest = _tickers.value.firstOrNull { it.symbol == symbol }?.lastPrice ?: 95000.0
        val now = System.currentTimeMillis()
        val stepMs = when (range) {
            PortfolioRange.D7 -> 4L * 3_600_000L
            PortfolioRange.D30 -> 86_400_000L
            PortfolioRange.Y1 -> 3L * 86_400_000L
        }
        val count = range.candleLimit
        val drift = when (range) {
            PortfolioRange.D7 -> 0.96
            PortfolioRange.D30 -> 0.91
            PortfolioRange.Y1 -> 0.72
        }
        val startPrice = latest * drift
        return (0 until count).map { i ->
            val t = i.toDouble() / (count - 1).coerceAtLeast(1).toDouble()
            val wave = kotlin.math.sin(i * 0.45) * latest * 0.015 + kotlin.math.cos(i * 0.22) * latest * 0.01
            val price = if (i == count - 1) latest else (startPrice + (latest - startPrice) * t + wave).coerceAtLeast(latest * 0.3)
            (now - (count - 1 - i) * stepMs) to price
        }
    }

    private suspend fun fetchOrderBook(symbol: String): OrderBookSnapshot? =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://data-api.binance.vision/api/v3/depth?symbol=$symbol&limit=40"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext null
                    val body = resp.body?.string() ?: return@withContext null
                    val obj = JSONObject(body)
                    val rawAsks = obj.getJSONArray("asks")
                    val rawBids = obj.getJSONArray("bids")

                    val askPairs = mutableListOf<Pair<Double, Double>>()
                    for (i in 0 until minOf(25, rawAsks.length())) {
                        val row = rawAsks.getJSONArray(i)
                        askPairs.add(row.getString(0).toDouble() to row.getString(1).toDouble())
                    }
                    // Display highest ask at top, lowest ask right above spread
                    val sortedAsks = askPairs.sortedByDescending { it.first }
                    val maxAskCum = sortedAsks.sumOf { it.second }.coerceAtLeast(0.0001)
                    var runningAsk = 0.0
                    val askLevels = sortedAsks.reversed().map { (p, q) ->
                        runningAsk += q
                        OrderBookLevel(p, q, runningAsk, (runningAsk / maxAskCum).toFloat().coerceIn(0.04f, 1f))
                    }.reversed()

                    val bidPairs = mutableListOf<Pair<Double, Double>>()
                    for (i in 0 until minOf(25, rawBids.length())) {
                        val row = rawBids.getJSONArray(i)
                        bidPairs.add(row.getString(0).toDouble() to row.getString(1).toDouble())
                    }
                    val maxBidCum = bidPairs.sumOf { it.second }.coerceAtLeast(0.0001)
                    var runningBid = 0.0
                    val bidLevels = bidPairs.map { (p, q) ->
                        runningBid += q
                        OrderBookLevel(p, q, runningBid, (runningBid / maxBidCum).toFloat().coerceIn(0.04f, 1f))
                    }

                    OrderBookSnapshot(symbol = symbol, asks = askLevels, bids = bidLevels)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "OrderBook error for $symbol: ${e.message}")
                null
            }
        }

    private suspend fun fetchRecentTrades(symbol: String): List<RecentTrade> =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://data-api.binance.vision/api/v3/trades?symbol=$symbol&limit=20"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList()
                    val body = resp.body?.string() ?: return@withContext emptyList()
                    val arr = JSONArray(body)
                    val list = ArrayList<RecentTrade>(arr.length())
                    for (i in arr.length() - 1 downTo 0) {
                        val obj = arr.getJSONObject(i)
                        list.add(
                            RecentTrade(
                                id = obj.optLong("id").toString(),
                                price = obj.getString("price").toDouble(),
                                quantity = obj.getString("qty").toDouble(),
                                timeMillis = obj.optLong("time"),
                                isBuyerMaker = obj.optBoolean("isBuyerMaker")
                            )
                        )
                    }
                    list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }

    private fun updateSparkline(symbol: String, latest: Double, changePct: Double): List<Double> {
        val list = sparklineCache.getOrPut(symbol) {
            val base = latest / (1.0 + (changePct / 100.0)).coerceAtLeast(0.5)
            MutableList(12) { idx ->
                val t = idx / 11.0
                val wave = kotlin.math.sin(idx * 0.9) * abs(latest - base) * 0.18
                base + (latest - base) * t + wave
            }
        }
        if (list.lastOrNull() != latest) {
            list.add(latest)
            if (list.size > 20) list.removeAt(0)
        }
        return list.toList()
    }

    private fun generateFallbackCandles(symbol: String): List<Candle> {
        val last = _tickers.value.firstOrNull { it.symbol == symbol }?.lastPrice ?: 95000.0
        val now = System.currentTimeMillis()
        var cursor = last * 0.985
        return (0 until 45).map { idx ->
            val delta = kotlin.math.sin(idx * 0.65) * last * 0.0028 + last * 0.00035
            val open = cursor
            val close = (open + delta).coerceAtLeast(last * 0.5)
            val high = maxOf(open, close) + last * 0.0018
            val low = minOf(open, close) - last * 0.0016
            cursor = close
            Candle(
                openTime = now - (45 - idx) * 900_000L,
                open = open,
                high = high,
                low = low,
                close = if (idx == 44) last else close,
                volume = 42.0 + (idx % 9) * 14.5,
                closeTime = now - (44 - idx) * 900_000L
            )
        }
    }

    private fun generateFallbackOrderBook(symbol: String): OrderBookSnapshot {
        val mid = _tickers.value.firstOrNull { it.symbol == symbol }?.lastPrice ?: 95000.0
        val step = (mid * 0.00015).coerceAtLeast(0.0001)
        val askMaxCum = (1..20).sumOf { 0.25 * it }
        var askRunning = 0.0
        val asks = (1..20).map { i ->
            val q = 0.25 * i
            askRunning += q
            OrderBookLevel(mid + step * i, q, askRunning, (askRunning / askMaxCum).toFloat().coerceIn(0.05f, 1f))
        }.reversed()

        val bidMaxCum = (1..20).sumOf { 0.28 * it }
        var bidRunning = 0.0
        val bids = (1..20).map { i ->
            val q = 0.28 * i
            bidRunning += q
            OrderBookLevel(mid - step * i, q, bidRunning, (bidRunning / bidMaxCum).toFloat().coerceIn(0.05f, 1f))
        }
        return OrderBookSnapshot(symbol, asks, bids)
    }

    private fun seedFallbackTickers(): List<MarketTicker> = listOf(
        MarketTicker("BTCUSDT", "BTC", "USDT", 95420.50, 2.84, 96200.0, 92400.0, 24180.0, 2.28e9, listOf(92800.0, 93200.0, 94100.0, 93800.0, 94900.0, 95420.5), 125),
        MarketTicker("ETHUSDT", "ETH", "USDT", 3420.80, 3.45, 3490.0, 3290.0, 412000.0, 1.39e9, listOf(3300.0, 3330.0, 3315.0, 3380.0, 3405.0, 3420.8), 125),
        MarketTicker("SOLUSDT", "SOL", "USDT", 218.45, 5.12, 224.0, 206.1, 3120000.0, 6.7e8, listOf(207.0, 210.0, 209.5, 214.0, 216.2, 218.45), 100),
        MarketTicker("BNBUSDT", "BNB", "USDT", 698.30, 1.28, 709.0, 682.0, 285000.0, 1.98e8, listOf(688.0, 691.0, 694.0, 693.0, 696.0, 698.3), 75),
        MarketTicker("XRPUSDT", "XRP", "USDT", 2.3840, -1.42, 2.46, 2.31, 418000000.0, 9.9e8, listOf(2.44, 2.43, 2.41, 2.40, 2.39, 2.384), 75),
        MarketTicker("DOGEUSDT", "DOGE", "USDT", 0.3942, 4.18, 0.405, 0.376, 1250000000.0, 4.9e8, listOf(0.378, 0.382, 0.386, 0.384, 0.391, 0.3942), 50),
        MarketTicker("ADAUSDT", "ADA", "USDT", 1.084, -0.85, 1.12, 1.05, 195000000.0, 2.1e8, listOf(1.10, 1.095, 1.09, 1.088, 1.086, 1.084), 50),
        MarketTicker("AVAXUSDT", "AVAX", "USDT", 48.92, 2.15, 50.1, 47.4, 3900000.0, 1.9e8, listOf(47.8, 48.1, 48.0, 48.5, 48.7, 48.92), 50),
        MarketTicker("TONUSDT", "TON", "USDT", 6.24, 1.74, 6.38, 6.08, 18500000.0, 1.15e8, listOf(6.10, 6.14, 6.18, 6.19, 6.21, 6.24), 50),
        MarketTicker("SUIUSDT", "SUI", "USDT", 4.185, 6.42, 4.29, 3.89, 89000000.0, 3.65e8, listOf(3.91, 3.98, 4.04, 4.09, 4.14, 4.185), 50),
        MarketTicker("LINKUSDT", "LINK", "USDT", 24.65, 1.92, 25.3, 23.8, 7200000.0, 1.75e8, listOf(24.0, 24.1, 24.3, 24.4, 24.5, 24.65), 50),
        MarketTicker("LTCUSDT", "LTC", "USDT", 118.40, -0.54, 121.0, 116.2, 920000.0, 1.08e8, listOf(119.4, 119.1, 118.8, 118.9, 118.6, 118.4), 50)
    )

    companion object {
        private const val TAG = "MarketDataRepo"
    }
}
