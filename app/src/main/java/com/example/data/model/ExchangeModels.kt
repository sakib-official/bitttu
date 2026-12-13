package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class KycStatus {
    UNVERIFIED, PENDING, VERIFIED, REJECTED;

    companion object {
        fun fromRaw(raw: String?): KycStatus =
            entries.firstOrNull { it.name == raw } ?: UNVERIFIED
    }
}

enum class RequestStatus {
    PENDING, APPROVED, REJECTED;

    companion object {
        fun fromRaw(raw: String?): RequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class KycDocumentType(val label: String) {
    PASSPORT("Passport"),
    NATIONAL_ID("National ID"),
    DRIVERS_LICENSE("Driver's License");

    companion object {
        fun fromRaw(raw: String?): KycDocumentType =
            entries.firstOrNull { it.name == raw } ?: PASSPORT
    }
}

enum class MarketType {
    SPOT, FUTURES;

    companion object {
        fun fromRaw(raw: String?): MarketType =
            entries.firstOrNull { it.name == raw } ?: SPOT
    }
}

enum class OrderSide {
    BUY, SELL, LONG, SHORT;

    companion object {
        fun fromRaw(raw: String?): OrderSide =
            entries.firstOrNull { it.name == raw } ?: BUY
    }
}

enum class OrderType {
    LIMIT, MARKET;

    companion object {
        fun fromRaw(raw: String?): OrderType =
            entries.firstOrNull { it.name == raw } ?: LIMIT
    }
}

enum class MarginMode {
    CROSS, ISOLATED;

    companion object {
        fun fromRaw(raw: String?): MarginMode =
            entries.firstOrNull { it.name == raw } ?: CROSS
    }
}

enum class OrderStatus {
    OPEN, FILLED, CANCELLED;

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class PositionStatus {
    OPEN, CLOSED;

    companion object {
        fun fromRaw(raw: String?): PositionStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class CopyMode(val label: String) {
    FIXED_AMOUNT("Fixed Amount"),
    FIXED_RATIO("Fixed Ratio");

    companion object {
        fun fromRaw(raw: String?): CopyMode =
            entries.firstOrNull { it.name == raw } ?: FIXED_AMOUNT
    }
}

enum class CopyStatus {
    ACTIVE, STOPPED;

    companion object {
        fun fromRaw(raw: String?): CopyStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val kycStatus: String = KycStatus.UNVERIFIED.name,
    val kycRejectionReason: String? = null,
    val pinHash: String? = null,
    val favoriteSymbols: List<String> = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT"),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedKycStatus: KycStatus get() = KycStatus.fromRaw(kycStatus)
    val hasWithdrawalPin: Boolean get() = !pinHash.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class WalletBalance(
    @DocumentId val id: String = "",
    val asset: String = "USDT",
    val spotAvailable: Double = 0.0,
    val spotFrozen: Double = 0.0,
    val futuresAvailable: Double = 0.0,
    val futuresFrozen: Double = 0.0,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalAssetAmount: Double
        get() = spotAvailable + spotFrozen + futuresAvailable + futuresFrozen
}

@Keep
@IgnoreExtraProperties
data class ExternalAddress(
    @DocumentId val id: String = "",
    val label: String = "",
    val asset: String = "USDT",
    val network: String = "TRC20",
    val address: String = "",
    val memoTag: String? = null,
    val whitelisted: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExchangeOrder(
    @DocumentId val id: String = "",
    val marketType: String = MarketType.SPOT.name,
    val symbol: String = "BTCUSDT",
    val side: String = OrderSide.BUY.name,
    val orderType: String = OrderType.LIMIT.name,
    val price: Double = 0.0,
    val quantity: Double = 0.0,
    val filledQty: Double = 0.0,
    val leverage: Int = 1,
    val marginMode: String = MarginMode.CROSS.name,
    val tpPrice: Double? = null,
    val slPrice: Double? = null,
    val status: String = OrderStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedMarketType: MarketType get() = MarketType.fromRaw(marketType)
    val parsedSide: OrderSide get() = OrderSide.fromRaw(side)
    val parsedOrderType: OrderType get() = OrderType.fromRaw(orderType)
    val parsedStatus: OrderStatus get() = OrderStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class FuturesPosition(
    @DocumentId val id: String = "",
    val symbol: String = "BTCUSDT",
    val side: String = OrderSide.LONG.name,
    val marginMode: String = MarginMode.ISOLATED.name,
    val leverage: Int = 10,
    val entryPrice: Double = 0.0,
    val size: Double = 0.0,
    val margin: Double = 0.0,
    val tpPrice: Double? = null,
    val slPrice: Double? = null,
    val status: String = PositionStatus.OPEN.name,
    val realizedPnl: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedSide: OrderSide get() = OrderSide.fromRaw(side)
    val parsedMarginMode: MarginMode get() = MarginMode.fromRaw(marginMode)
    val parsedStatus: PositionStatus get() = PositionStatus.fromRaw(status)

    fun unrealizedPnl(markPrice: Double): Double {
        if (markPrice <= 0.0 || entryPrice <= 0.0) return 0.0
        return if (parsedSide == OrderSide.LONG) {
            (markPrice - entryPrice) * size
        } else {
            (entryPrice - markPrice) * size
        }
    }

    fun roePercent(markPrice: Double): Double {
        if (margin <= 0.0) return 0.0
        return (unrealizedPnl(markPrice) / margin) * 100.0
    }

    fun estimatedLiquidationPrice(): Double {
        if (entryPrice <= 0.0 || leverage <= 0) return 0.0
        val maintenanceBuffer = 0.9 / leverage.toDouble()
        return if (parsedSide == OrderSide.LONG) {
            (entryPrice * (1.0 - maintenanceBuffer)).coerceAtLeast(0.0)
        } else {
            entryPrice * (1.0 + maintenanceBuffer)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CopySubscription(
    @DocumentId val id: String = "",
    val traderId: String = "",
    val traderName: String = "",
    val copyMode: String = CopyMode.FIXED_AMOUNT.name,
    val amountPerOrder: Double = 50.0,
    val stopLossPercent: Double = 30.0,
    val allocatedMargin: Double = 100.0,
    val realizedPnl: Double = 0.0,
    val status: String = CopyStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCopyMode: CopyMode get() = CopyMode.fromRaw(copyMode)
    val parsedStatus: CopyStatus get() = CopyStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class KycRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val fullName: String = "",
    val country: String = "",
    val documentType: String = KycDocumentType.PASSPORT.name,
    val documentNumber: String = "",
    val frontDocLabel: String = "",
    val backDocLabel: String? = null,
    val selfieLabel: String = "",
    val status: String = RequestStatus.PENDING.name,
    val reviewNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RequestStatus get() = RequestStatus.fromRaw(status)
    val parsedDocType: KycDocumentType get() = KycDocumentType.fromRaw(documentType)
}

@Keep
@IgnoreExtraProperties
data class DepositRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val asset: String = "USDT",
    val network: String = "TRC20",
    val depositAddress: String = "",
    val amount: Double = 0.0,
    val txId: String = "",
    val receiptLabel: String? = null,
    val status: String = RequestStatus.PENDING.name,
    val reviewNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RequestStatus get() = RequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val asset: String = "USDT",
    val network: String = "TRC20",
    val destinationAddress: String = "",
    val destinationLabel: String = "",
    val amount: Double = 0.0,
    val networkFee: Double = 0.0,
    val netAmount: Double = 0.0,
    val status: String = RequestStatus.PENDING.name,
    val reviewNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RequestStatus get() = RequestStatus.fromRaw(status)
}

enum class AlertConditionType(val label: String, val shortTag: String) {
    PRICE_ABOVE("Price Rises Above", "ABOVE"),
    PRICE_BELOW("Price Drops Below", "BELOW"),
    CHANGE_UP_PERCENT("24h Gain Reaches", "24H +"),
    CHANGE_DOWN_PERCENT("24h Drop Reaches", "24H -");

    companion object {
        fun fromRaw(raw: String?): AlertConditionType =
            entries.firstOrNull { it.name == raw } ?: PRICE_ABOVE
    }
}

enum class AlertFrequency(val label: String) {
    ONCE("Notify Once"),
    RECURRING("Every Time (5m cooldown)");

    companion object {
        fun fromRaw(raw: String?): AlertFrequency =
            entries.firstOrNull { it.name == raw } ?: ONCE
    }
}

@Keep
@IgnoreExtraProperties
data class PriceAlert(
    @DocumentId val id: String = "",
    val symbol: String = "BTCUSDT",
    val baseAsset: String = "BTC",
    val conditionType: String = AlertConditionType.PRICE_ABOVE.name,
    val targetValue: Double = 0.0,
    val frequency: String = AlertFrequency.ONCE.name,
    val note: String? = null,
    val enabled: Boolean = true,
    val triggerCount: Int = 0,
    val lastTriggeredPrice: Double? = null,
    val lastTriggeredAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCondition: AlertConditionType get() = AlertConditionType.fromRaw(conditionType)
    val parsedFrequency: AlertFrequency get() = AlertFrequency.fromRaw(frequency)
}

data class NotificationPreferences(
    val masterPushEnabled: Boolean = true,
    val priceAlertsEnabled: Boolean = true,
    val orderExecutionsEnabled: Boolean = true,
    val accountUpdatesEnabled: Boolean = true
)

data class ExchangeNotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val symbol: String?,
    val category: String, // PRICE_ALERT, ORDER, ACCOUNT
    val timestampMillis: Long,
    val read: Boolean = false
)

