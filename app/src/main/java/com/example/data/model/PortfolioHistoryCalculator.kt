package com.example.data.model

import kotlin.math.abs

enum class PortfolioRange(
    val label: String,
    val binanceInterval: String,
    val candleLimit: Int
) {
    D7("7D", "4h", 42),
    D30("30D", "1d", 30),
    Y1("1Y", "3d", 122)
}

data class PortfolioHistoryPoint(
    val timestampMillis: Long,
    val netWorthUsdt: Double,
    val btcBenchmarkIndexedUsdt: Double
)

data class PortfolioPerformanceSummary(
    val range: PortfolioRange,
    val points: List<PortfolioHistoryPoint>,
    val startValue: Double,
    val endValue: Double,
    val deltaUsdt: Double,
    val deltaPercent: Double,
    val btcDeltaPercent: Double,
    val periodHigh: Double,
    val periodLow: Double,
    val isMarketReferenceOnly: Boolean
)

object PortfolioHistoryCalculator {

    fun compute(
        range: PortfolioRange,
        totalEquityUsdt: Double,
        wallets: List<WalletBalance>,
        positions: List<FuturesPosition>,
        priceHistories: Map<String, List<Pair<Long, Double>>>,
        tickers: List<MarketTicker>
    ): PortfolioPerformanceSummary {
        val btcSeries = priceHistories["BTC"].orEmpty()
        if (btcSeries.isEmpty()) {
            val now = System.currentTimeMillis()
            val v = totalEquityUsdt.coerceAtLeast(0.0)
            return PortfolioPerformanceSummary(
                range = range,
                points = listOf(
                    PortfolioHistoryPoint(now - 86_400_000L, v, v),
                    PortfolioHistoryPoint(now, v, v)
                ),
                startValue = v,
                endValue = v,
                deltaUsdt = 0.0,
                deltaPercent = 0.0,
                btcDeltaPercent = 0.0,
                periodHigh = v,
                periodLow = v,
                isMarketReferenceOnly = totalEquityUsdt <= 0.01
            )
        }

        val btcStart = btcSeries.first().second.coerceAtLeast(1.0)
        val btcEnd = tickers.firstOrNull { it.symbol == "BTCUSDT" }?.lastPrice
            ?: btcSeries.last().second.coerceAtLeast(1.0)
        val btcDeltaPct = ((btcEnd - btcStart) / btcStart) * 100.0

        // Empty / Guest account -> show live BTC market index reference (zero fake balances)
        if (totalEquityUsdt <= 0.01) {
            val points = btcSeries.mapIndexed { idx, (ts, close) ->
                val price = if (idx == btcSeries.lastIndex) btcEnd else close
                PortfolioHistoryPoint(
                    timestampMillis = ts,
                    netWorthUsdt = price,
                    btcBenchmarkIndexedUsdt = price
                )
            }
            val high = points.maxOf { it.netWorthUsdt }
            val low = points.minOf { it.netWorthUsdt }
            return PortfolioPerformanceSummary(
                range = range,
                points = points,
                startValue = btcStart,
                endValue = btcEnd,
                deltaUsdt = btcEnd - btcStart,
                deltaPercent = btcDeltaPct,
                btcDeltaPercent = btcDeltaPct,
                periodHigh = high,
                periodLow = low,
                isMarketReferenceOnly = true
            )
        }

        val tickerMap = tickers.associateBy { it.baseAsset }
        val nonUsdtHoldings = wallets.filter { it.asset != "USDT" && it.totalAssetAmount > 1e-8 }

        val currentNonUsdtValue = nonUsdtHoldings.sumOf { w ->
            val currentPrice = tickerMap[w.asset]?.lastPrice
                ?: priceHistories[w.asset]?.lastOrNull()?.second
                ?: 0.0
            w.totalAssetAmount * currentPrice
        }
        val baseStableAndMarginEquity = (totalEquityUsdt - currentNonUsdtValue).coerceAtLeast(0.0)

        val closedPnlEvents = positions
            .filter { it.parsedStatus == PositionStatus.CLOSED && abs(it.realizedPnl) > 0.001 }
            .mapNotNull { pos ->
                val ts = (pos.updatedAt ?: pos.createdAt)?.toDate()?.time ?: return@mapNotNull null
                ts to pos.realizedPnl
            }

        val firstTs = btcSeries.first().first
        val lastIdx = btcSeries.lastIndex

        val rawPoints = btcSeries.mapIndexed { idx, (ts, btcPrice) ->
            if (idx == lastIdx) {
                ts to totalEquityUsdt
            } else {
                val progress = idx.toDouble() / lastIdx.coerceAtLeast(1).toDouble()
                val cryptoValueAtTs = nonUsdtHoldings.sumOf { w ->
                    val series = priceHistories[w.asset]
                    val histPrice = if (!series.isNullOrEmpty()) {
                        nearestPriceAt(series, ts, progress)
                    } else {
                        tickerMap[w.asset]?.lastPrice ?: 0.0
                    }
                    w.totalAssetAmount * histPrice
                }
                // Subtract realized PnL from positions closed strictly after `ts` (inside window)
                val postClosedPnl = closedPnlEvents
                    .filter { (eventTs, _) -> eventTs in (ts + 1)..Long.MAX_VALUE && eventTs >= firstTs }
                    .sumOf { it.second }
                val adjustedStable = (baseStableAndMarginEquity - postClosedPnl).coerceAtLeast(0.0)
                ts to (adjustedStable + cryptoValueAtTs).coerceAtLeast(0.0)
            }
        }

        val startVal = rawPoints.first().second
        val indexedPoints = rawPoints.mapIndexed { idx, (ts, equity) ->
            val btcPrice = if (idx == lastIdx) btcEnd else btcSeries[idx].second
            val btcIndexed = if (startVal > 0.0) startVal * (btcPrice / btcStart) else btcPrice
            PortfolioHistoryPoint(
                timestampMillis = ts,
                netWorthUsdt = equity,
                btcBenchmarkIndexedUsdt = btcIndexed
            )
        }

        val endVal = indexedPoints.last().netWorthUsdt
        val delta = endVal - startVal
        val deltaPct = if (startVal > 0.01) (delta / startVal) * 100.0 else 0.0

        return PortfolioPerformanceSummary(
            range = range,
            points = indexedPoints,
            startValue = startVal,
            endValue = endVal,
            deltaUsdt = delta,
            deltaPercent = deltaPct,
            btcDeltaPercent = btcDeltaPct,
            periodHigh = indexedPoints.maxOf { it.netWorthUsdt },
            periodLow = indexedPoints.minOf { it.netWorthUsdt },
            isMarketReferenceOnly = false
        )
    }

    private fun nearestPriceAt(
        series: List<Pair<Long, Double>>,
        targetTs: Long,
        fallbackProgress: Double
    ): Double {
        if (series.isEmpty()) return 0.0
        val byTime = series.minByOrNull { abs(it.first - targetTs) }
        if (byTime != null && abs(byTime.first - targetTs) <= 4L * 86_400_000L) {
            return byTime.second
        }
        val idx = (fallbackProgress * series.lastIndex).toInt().coerceIn(0, series.lastIndex)
        return series[idx].second
    }
}
