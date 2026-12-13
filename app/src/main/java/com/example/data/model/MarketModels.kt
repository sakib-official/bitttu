package com.example.data.model

import androidx.compose.ui.graphics.Color

data class MarketTicker(
    val symbol: String,
    val baseAsset: String,
    val quoteAsset: String = "USDT",
    val lastPrice: Double,
    val priceChangePercent: Double,
    val high24h: Double,
    val low24h: Double,
    val volume24h: Double,
    val quoteVolume24h: Double,
    val sparkline: List<Double> = emptyList(),
    val maxLeverage: Int = 100
)

data class Candle(
    val openTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closeTime: Long
)

data class OrderBookLevel(
    val price: Double,
    val quantity: Double,
    val total: Double,
    val depthRatio: Float
)

data class OrderBookSnapshot(
    val symbol: String,
    val asks: List<OrderBookLevel>,
    val bids: List<OrderBookLevel>
)

data class RecentTrade(
    val id: String,
    val price: Double,
    val quantity: Double,
    val timeMillis: Long,
    val isBuyerMaker: Boolean
)

enum class KlineInterval(val apiValue: String, val label: String) {
    M1("1m", "1m"),
    M5("5m", "5m"),
    M15("15m", "15m"),
    H1("1h", "1H"),
    H4("4h", "4H"),
    D1("1d", "1D")
}

data class LeadTrader(
    val id: String,
    val name: String,
    val tag: String,
    val roi30dPercent: Double,
    val pnl30dUsdt: Double,
    val winRatePercent: Double,
    val maxDrawdownPercent: Double,
    val sharpeRatio: Double,
    val followers: Int,
    val maxFollowers: Int,
    val aumUsdt: Double,
    val profitSharePercent: Int,
    val primaryPairs: List<String>,
    val badgeColor: Color
)

data class CoinNetworkSpec(
    val network: String,
    val label: String,
    val withdrawalFee: Double,
    val minWithdraw: Double,
    val confirmations: Int,
    val addressPrefix: String
)

data class SupportedAsset(
    val symbol: String,
    val name: String,
    val accentColor: Color,
    val networks: List<CoinNetworkSpec>
)

object ExchangeCatalog {
    val majorPairs = listOf(
        "BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT",
        "DOGEUSDT", "ADAUSDT", "AVAXUSDT", "TONUSDT", "SUIUSDT",
        "LINKUSDT", "LTCUSDT"
    )

    val pairMaxLeverage = mapOf(
        "BTCUSDT" to 125,
        "ETHUSDT" to 125,
        "SOLUSDT" to 100,
        "BNBUSDT" to 75,
        "XRPUSDT" to 75,
        "DOGEUSDT" to 50,
        "ADAUSDT" to 50,
        "AVAXUSDT" to 50,
        "TONUSDT" to 50,
        "SUIUSDT" to 50,
        "LINKUSDT" to 50,
        "LTCUSDT" to 50
    )

    val supportedAssets = listOf(
        SupportedAsset(
            symbol = "USDT",
            name = "Tether",
            accentColor = Color(0xFF26A17B),
            networks = listOf(
                CoinNetworkSpec("TRC20", "Tron (TRC20)", 1.0, 10.0, 20, "T"),
                CoinNetworkSpec("ERC20", "Ethereum (ERC20)", 5.0, 20.0, 12, "0x"),
                CoinNetworkSpec("BEP20", "BNB Smart Chain (BEP20)", 0.5, 10.0, 15, "0x"),
                CoinNetworkSpec("SOL", "Solana (SPL)", 0.8, 10.0, 32, "So")
            )
        ),
        SupportedAsset(
            symbol = "BTC",
            name = "Bitcoin",
            accentColor = Color(0xFFF7931A),
            networks = listOf(
                CoinNetworkSpec("BTC", "Bitcoin", 0.0002, 0.0005, 2, "bc1q"),
                CoinNetworkSpec("BEP20", "BNB Smart Chain (BEP20)", 0.00001, 0.0002, 15, "0x")
            )
        ),
        SupportedAsset(
            symbol = "ETH",
            name = "Ethereum",
            accentColor = Color(0xFF627EEA),
            networks = listOf(
                CoinNetworkSpec("ERC20", "Ethereum (ERC20)", 0.002, 0.01, 12, "0x"),
                CoinNetworkSpec("ARBITRUM", "Arbitrum One", 0.0002, 0.005, 12, "0x"),
                CoinNetworkSpec("BEP20", "BNB Smart Chain (BEP20)", 0.0001, 0.005, 15, "0x")
            )
        ),
        SupportedAsset(
            symbol = "SOL",
            name = "Solana",
            accentColor = Color(0xFF9945FF),
            networks = listOf(
                CoinNetworkSpec("SOL", "Solana", 0.01, 0.05, 32, "7xK")
            )
        ),
        SupportedAsset(
            symbol = "BNB",
            name = "BNB",
            accentColor = Color(0xFFF0B90B),
            networks = listOf(
                CoinNetworkSpec("BEP20", "BNB Smart Chain (BEP20)", 0.0005, 0.01, 15, "0x")
            )
        ),
        SupportedAsset(
            symbol = "XRP",
            name = "Ripple",
            accentColor = Color(0xFF00AAE4),
            networks = listOf(
                CoinNetworkSpec("XRP", "XRP Ledger", 0.25, 2.0, 1, "r")
            )
        ),
        SupportedAsset(
            symbol = "DOGE",
            name = "Dogecoin",
            accentColor = Color(0xFFC2A633),
            networks = listOf(
                CoinNetworkSpec("DOGE", "Dogecoin", 4.0, 20.0, 6, "D")
            )
        ),
        SupportedAsset(
            symbol = "ADA",
            name = "Cardano",
            accentColor = Color(0xFF0033AD),
            networks = listOf(
                CoinNetworkSpec("ADA", "Cardano", 1.0, 5.0, 15, "addr1")
            )
        ),
        SupportedAsset(
            symbol = "AVAX",
            name = "Avalanche",
            accentColor = Color(0xFFE84142),
            networks = listOf(
                CoinNetworkSpec("AVAXC", "AVAX C-Chain", 0.01, 0.1, 12, "0x")
            )
        ),
        SupportedAsset(
            symbol = "TON",
            name = "Toncoin",
            accentColor = Color(0xFF0098EA),
            networks = listOf(
                CoinNetworkSpec("TON", "TON Network", 0.02, 0.5, 10, "UQ")
            )
        ),
        SupportedAsset(
            symbol = "SUI",
            name = "Sui",
            accentColor = Color(0xFF4DA2FF),
            networks = listOf(
                CoinNetworkSpec("SUI", "Sui Network", 0.05, 1.0, 10, "0x")
            )
        ),
        SupportedAsset(
            symbol = "LINK",
            name = "Chainlink",
            accentColor = Color(0xFF2A5ADA),
            networks = listOf(
                CoinNetworkSpec("ERC20", "Ethereum (ERC20)", 0.25, 1.0, 12, "0x")
            )
        ),
        SupportedAsset(
            symbol = "LTC",
            name = "Litecoin",
            accentColor = Color(0xFF345D9D),
            networks = listOf(
                CoinNetworkSpec("LTC", "Litecoin", 0.001, 0.01, 6, "ltc1")
            )
        )
    )

    fun assetSpec(symbol: String): SupportedAsset =
        supportedAssets.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
            ?: supportedAssets.first()

    fun deterministicDepositAddress(uid: String, asset: String, network: String): String {
        val seed = (uid + ":" + asset + ":" + network).hashCode().toUInt().toString(16).padStart(8, '0')
        val seed2 = (network + ":" + uid + ":" + asset).hashCode().toUInt().toString(16).padStart(8, '0')
        return when (network) {
            "TRC20" -> "TBitunix${seed.uppercase()}${seed2.uppercase()}9xKmPq2"
            "BTC" -> "bc1qbitunix${seed}${seed2}7v9m4k"
            "SOL" -> "SoBitunix${seed}${seed2}H9vKp2Qm"
            "XRP" -> "rBitunix${seed}${seed2}XrpVault"
            "ADA" -> "addr1qbitunix${seed}${seed2}cardano99"
            "TON" -> "UQBtx_${seed}_${seed2}_TonVault"
            else -> "0xBitunix${seed}${seed2}4a8F92cE10"
        }
    }

    val leadTraders = listOf(
        LeadTrader(
            id = "trader_apex_quant",
            name = "ApexQuant_BTC",
            tag = "High-Freq Trend",
            roi30dPercent = 184.6,
            pnl30dUsdt = 142890.0,
            winRatePercent = 78.4,
            maxDrawdownPercent = 6.2,
            sharpeRatio = 3.42,
            followers = 1420,
            maxFollowers = 1500,
            aumUsdt = 1850000.0,
            profitSharePercent = 10,
            primaryPairs = listOf("BTCUSDT", "ETHUSDT"),
            badgeColor = Color(0xFFB9F641)
        ),
        LeadTrader(
            id = "trader_sol_viper",
            name = "SolanaViper",
            tag = "Breakout Momentum",
            roi30dPercent = 246.3,
            pnl30dUsdt = 89410.0,
            winRatePercent = 71.2,
            maxDrawdownPercent = 11.8,
            sharpeRatio = 2.85,
            followers = 980,
            maxFollowers = 1200,
            aumUsdt = 740000.0,
            profitSharePercent = 12,
            primaryPairs = listOf("SOLUSDT", "SUIUSDT", "AVAXUSDT"),
            badgeColor = Color(0xFF00C087)
        ),
        LeadTrader(
            id = "trader_delta_neutral",
            name = "DeltaShield_MM",
            tag = "Low-Drawdown Scalp",
            roi30dPercent = 62.8,
            pnl30dUsdt = 214500.0,
            winRatePercent = 88.9,
            maxDrawdownPercent = 2.4,
            sharpeRatio = 4.18,
            followers = 1910,
            maxFollowers = 2000,
            aumUsdt = 3200000.0,
            profitSharePercent = 10,
            primaryPairs = listOf("BTCUSDT", "ETHUSDT", "BNBUSDT"),
            badgeColor = Color(0xFF3B82F6)
        ),
        LeadTrader(
            id = "trader_obsidian_macro",
            name = "ObsidianMacro",
            tag = "Swing Perpetuals",
            roi30dPercent = 118.4,
            pnl30dUsdt = 64200.0,
            winRatePercent = 69.5,
            maxDrawdownPercent = 8.9,
            sharpeRatio = 2.61,
            followers = 612,
            maxFollowers = 1000,
            aumUsdt = 512000.0,
            profitSharePercent = 10,
            primaryPairs = listOf("BTCUSDT", "XRPUSDT", "TONUSDT"),
            badgeColor = Color(0xFFF0B90B)
        )
    )
}
