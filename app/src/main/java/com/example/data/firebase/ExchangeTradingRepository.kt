package com.example.data.firebase

import com.example.data.model.CopyMode
import com.example.data.model.CopyStatus
import com.example.data.model.CopySubscription
import com.example.data.model.ExchangeOrder
import com.example.data.model.FuturesPosition
import com.example.data.model.LeadTrader
import com.example.data.model.MarginMode
import com.example.data.model.MarketType
import com.example.data.model.OrderSide
import com.example.data.model.OrderStatus
import com.example.data.model.OrderType
import com.example.data.model.PositionStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ExchangeTradingRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before trading.")

    fun observeOrders(uid: String): Flow<List<ExchangeOrder>> = flow {
        check(requireUserId() == uid)
        val path = "users/$uid/orders"
        emitAll(
            db.collection("users").document(uid).collection("orders")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ExchangeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observePositions(uid: String): Flow<List<FuturesPosition>> = flow {
        check(requireUserId() == uid)
        val path = "users/$uid/positions"
        emitAll(
            db.collection("users").document(uid).collection("positions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FuturesPosition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observeCopySubscriptions(uid: String): Flow<List<CopySubscription>> = flow {
        check(requireUserId() == uid)
        val path = "users/$uid/copy_trades"
        emitAll(
            db.collection("users").document(uid).collection("copy_trades")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CopySubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    suspend fun placeSpotOrder(
        uid: String,
        symbol: String,
        side: OrderSide,
        orderType: OrderType,
        limitPrice: Double,
        marketPrice: Double,
        quantity: Double
    ): Result<OrderStatus> {
        val path = "users/$uid/orders"
        return try {
            check(requireUserId() == uid)
            require(side == OrderSide.BUY || side == OrderSide.SELL)
            require(quantity > 0.0) { "Order quantity must be greater than 0." }
            val effectivePrice = if (orderType == OrderType.MARKET) marketPrice else limitPrice
            require(effectivePrice > 0.0) { "Price must be greater than 0." }

            val baseAsset = symbol.removeSuffix("USDT")
            val quoteAsset = "USDT"
            val isImmediateFill = orderType == OrderType.MARKET ||
                (side == OrderSide.BUY && limitPrice >= marketPrice) ||
                (side == OrderSide.SELL && limitPrice <= marketPrice)
            val fillPrice = if (orderType == OrderType.MARKET) marketPrice else minOf(limitPrice, marketPrice)
                .let { if (side == OrderSide.SELL) maxOf(limitPrice, marketPrice) else it }
            val execPrice = if (isImmediateFill) {
                if (orderType == OrderType.MARKET) marketPrice else marketPrice
            } else limitPrice

            val userRef = db.collection("users").document(uid)
            val usdtRef = userRef.collection("wallets").document(quoteAsset)
            val baseRef = userRef.collection("wallets").document(baseAsset)
            val orderRef = userRef.collection("orders").document()

            val resultStatus = db.runTransaction { tx ->
                val usdtSnap = tx.get(usdtRef)
                val baseSnap = tx.get(baseRef)

                val usdtAvail = usdtSnap.getDouble("spotAvailable") ?: 0.0
                val usdtFrozen = usdtSnap.getDouble("spotFrozen") ?: 0.0
                val usdtFutAvail = usdtSnap.getDouble("futuresAvailable") ?: 0.0
                val usdtFutFrozen = usdtSnap.getDouble("futuresFrozen") ?: 0.0

                val baseAvail = baseSnap.getDouble("spotAvailable") ?: 0.0
                val baseFrozen = baseSnap.getDouble("spotFrozen") ?: 0.0
                val baseFutAvail = baseSnap.getDouble("futuresAvailable") ?: 0.0
                val baseFutFrozen = baseSnap.getDouble("futuresFrozen") ?: 0.0

                val costUsdt = execPrice * quantity
                val feeRate = 0.001 // 0.1% spot fee

                if (side == OrderSide.BUY) {
                    require(usdtAvail >= costUsdt) { "Insufficient Spot USDT balance (need ${"%.2f".format(costUsdt)} USDT)." }
                    if (isImmediateFill) {
                        val receivedBase = quantity * (1.0 - feeRate)
                        writeWallet(tx, usdtRef, usdtSnap.exists(), quoteAsset, usdtAvail - costUsdt, usdtFrozen, usdtFutAvail, usdtFutFrozen)
                        writeWallet(tx, baseRef, baseSnap.exists(), baseAsset, baseAvail + receivedBase, baseFrozen, baseFutAvail, baseFutFrozen)
                    } else {
                        writeWallet(tx, usdtRef, usdtSnap.exists(), quoteAsset, usdtAvail - costUsdt, usdtFrozen + costUsdt, usdtFutAvail, usdtFutFrozen)
                    }
                } else {
                    require(baseAvail >= quantity) { "Insufficient Spot $baseAsset balance." }
                    if (isImmediateFill) {
                        val receivedUsdt = costUsdt * (1.0 - feeRate)
                        writeWallet(tx, baseRef, baseSnap.exists(), baseAsset, baseAvail - quantity, baseFrozen, baseFutAvail, baseFutFrozen)
                        writeWallet(tx, usdtRef, usdtSnap.exists(), quoteAsset, usdtAvail + receivedUsdt, usdtFrozen, usdtFutAvail, usdtFutFrozen)
                    } else {
                        writeWallet(tx, baseRef, baseSnap.exists(), baseAsset, baseAvail - quantity, baseFrozen + quantity, baseFutAvail, baseFutFrozen)
                    }
                }

                val status = if (isImmediateFill) OrderStatus.FILLED else OrderStatus.OPEN
                tx.set(
                    orderRef,
                    mapOf(
                        "marketType" to MarketType.SPOT.name,
                        "symbol" to symbol,
                        "side" to side.name,
                        "orderType" to orderType.name,
                        "price" to execPrice,
                        "quantity" to quantity,
                        "filledQty" to if (isImmediateFill) quantity else 0.0,
                        "leverage" to 1,
                        "marginMode" to MarginMode.CROSS.name,
                        "status" to status.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                status
            }.await()

            Result.success(resultStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun fillOpenSpotLimitOrder(uid: String, order: ExchangeOrder, fillPrice: Double): Result<Unit> {
        val path = "users/$uid/orders/${order.id}"
        return try {
            check(requireUserId() == uid)
            if (order.parsedMarketType != MarketType.SPOT || order.parsedStatus != OrderStatus.OPEN) {
                return Result.success(Unit)
            }
            val baseAsset = order.symbol.removeSuffix("USDT")
            val userRef = db.collection("users").document(uid)
            val orderRef = userRef.collection("orders").document(order.id)
            val usdtRef = userRef.collection("wallets").document("USDT")
            val baseRef = userRef.collection("wallets").document(baseAsset)

            db.runTransaction { tx ->
                val ordSnap = tx.get(orderRef)
                if (ordSnap.getString("status") != OrderStatus.OPEN.name) return@runTransaction null
                val usdtSnap = tx.get(usdtRef)
                val baseSnap = tx.get(baseRef)

                val usdtAvail = usdtSnap.getDouble("spotAvailable") ?: 0.0
                val usdtFrozen = usdtSnap.getDouble("spotFrozen") ?: 0.0
                val usdtFutAvail = usdtSnap.getDouble("futuresAvailable") ?: 0.0
                val usdtFutFrozen = usdtSnap.getDouble("futuresFrozen") ?: 0.0

                val baseAvail = baseSnap.getDouble("spotAvailable") ?: 0.0
                val baseFrozen = baseSnap.getDouble("spotFrozen") ?: 0.0
                val baseFutAvail = baseSnap.getDouble("futuresAvailable") ?: 0.0
                val baseFutFrozen = baseSnap.getDouble("futuresFrozen") ?: 0.0

                val feeRate = 0.001
                if (order.parsedSide == OrderSide.BUY) {
                    val lockedUsdt = order.price * order.quantity
                    val release = minOf(usdtFrozen, lockedUsdt)
                    val receivedBase = order.quantity * (1.0 - feeRate)
                    writeWallet(tx, usdtRef, usdtSnap.exists(), "USDT", usdtAvail, usdtFrozen - release, usdtFutAvail, usdtFutFrozen)
                    writeWallet(tx, baseRef, baseSnap.exists(), baseAsset, baseAvail + receivedBase, baseFrozen, baseFutAvail, baseFutFrozen)
                } else {
                    val release = minOf(baseFrozen, order.quantity)
                    val receivedUsdt = fillPrice * order.quantity * (1.0 - feeRate)
                    writeWallet(tx, baseRef, baseSnap.exists(), baseAsset, baseAvail, baseFrozen - release, baseFutAvail, baseFutFrozen)
                    writeWallet(tx, usdtRef, usdtSnap.exists(), "USDT", usdtAvail + receivedUsdt, usdtFrozen, usdtFutAvail, usdtFutFrozen)
                }
                tx.update(
                    orderRef,
                    mapOf(
                        "filledQty" to order.quantity,
                        "status" to OrderStatus.FILLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelOrder(uid: String, order: ExchangeOrder): Result<Unit> {
        val path = "users/$uid/orders/${order.id}"
        return try {
            check(requireUserId() == uid)
            val userRef = db.collection("users").document(uid)
            val orderRef = userRef.collection("orders").document(order.id)
            val baseAsset = order.symbol.removeSuffix("USDT")
            val usdtRef = userRef.collection("wallets").document("USDT")
            val baseRef = userRef.collection("wallets").document(baseAsset)

            db.runTransaction { tx ->
                val ordSnap = tx.get(orderRef)
                require(ordSnap.getString("status") == OrderStatus.OPEN.name) { "Order is no longer open." }

                val usdtSnap = tx.get(usdtRef)
                val baseSnap = tx.get(baseRef)

                if (order.parsedMarketType == MarketType.SPOT) {
                    if (order.parsedSide == OrderSide.BUY) {
                        val locked = order.price * order.quantity
                        val avail = usdtSnap.getDouble("spotAvailable") ?: 0.0
                        val frozen = usdtSnap.getDouble("spotFrozen") ?: 0.0
                        val release = minOf(frozen, locked)
                        tx.update(
                            usdtRef,
                            mapOf(
                                "spotAvailable" to (avail + release),
                                "spotFrozen" to (frozen - release),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        val avail = baseSnap.getDouble("spotAvailable") ?: 0.0
                        val frozen = baseSnap.getDouble("spotFrozen") ?: 0.0
                        val release = minOf(frozen, order.quantity)
                        tx.update(
                            baseRef,
                            mapOf(
                                "spotAvailable" to (avail + release),
                                "spotFrozen" to (frozen - release),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else {
                    val lockedMargin = (order.price * order.quantity) / order.leverage.coerceAtLeast(1)
                    val avail = usdtSnap.getDouble("futuresAvailable") ?: 0.0
                    val frozen = usdtSnap.getDouble("futuresFrozen") ?: 0.0
                    val release = minOf(frozen, lockedMargin)
                    tx.update(
                        usdtRef,
                        mapOf(
                            "futuresAvailable" to (avail + release),
                            "futuresFrozen" to (frozen - release),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    orderRef,
                    mapOf(
                        "status" to OrderStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun placeFuturesOrder(
        uid: String,
        symbol: String,
        side: OrderSide,
        orderType: OrderType,
        marginMode: MarginMode,
        leverage: Int,
        limitPrice: Double,
        markPrice: Double,
        quantity: Double,
        tpPrice: Double?,
        slPrice: Double?
    ): Result<OrderStatus> {
        val path = "users/$uid/positions"
        return try {
            check(requireUserId() == uid)
            require(side == OrderSide.LONG || side == OrderSide.SHORT)
            require(quantity > 0.0) { "Position size must be greater than 0." }
            require(leverage in 1..200)
            val execPrice = if (orderType == OrderType.MARKET) markPrice else limitPrice
            require(execPrice > 0.0)

            val isImmediateFill = orderType == OrderType.MARKET ||
                (side == OrderSide.LONG && limitPrice >= markPrice) ||
                (side == OrderSide.SHORT && limitPrice <= markPrice)
            val entryPrice = if (isImmediateFill) markPrice else limitPrice
            val initialMargin = (entryPrice * quantity) / leverage.toDouble()
            val fee = entryPrice * quantity * 0.0005 // 0.05% taker/maker fee
            val totalRequired = initialMargin + fee

            val userRef = db.collection("users").document(uid)
            val usdtRef = userRef.collection("wallets").document("USDT")
            val orderRef = userRef.collection("orders").document()
            val posRef = userRef.collection("positions").document()

            val resultStatus = db.runTransaction { tx ->
                val usdtSnap = tx.get(usdtRef)
                val futAvail = usdtSnap.getDouble("futuresAvailable") ?: 0.0
                val futFrozen = usdtSnap.getDouble("futuresFrozen") ?: 0.0
                val spotAvail = usdtSnap.getDouble("spotAvailable") ?: 0.0
                val spotFrozen = usdtSnap.getDouble("spotFrozen") ?: 0.0

                require(futAvail >= totalRequired) {
                    "Insufficient Futures USDT margin (need ${"%.2f".format(totalRequired)} USDT). Transfer from Spot first."
                }

                if (isImmediateFill) {
                    writeWallet(tx, usdtRef, usdtSnap.exists(), "USDT", spotAvail, spotFrozen, futAvail - totalRequired, futFrozen)
                    val posPayload = mutableMapOf<String, Any>(
                        "symbol" to symbol,
                        "side" to side.name,
                        "marginMode" to marginMode.name,
                        "leverage" to leverage,
                        "entryPrice" to entryPrice,
                        "size" to quantity,
                        "margin" to initialMargin,
                        "status" to PositionStatus.OPEN.name,
                        "realizedPnl" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (tpPrice != null && tpPrice > 0.0) posPayload["tpPrice"] = tpPrice
                    if (slPrice != null && slPrice > 0.0) posPayload["slPrice"] = slPrice
                    tx.set(posRef, posPayload)
                } else {
                    writeWallet(tx, usdtRef, usdtSnap.exists(), "USDT", spotAvail, spotFrozen, futAvail - initialMargin, futFrozen + initialMargin)
                }

                val orderStatus = if (isImmediateFill) OrderStatus.FILLED else OrderStatus.OPEN
                val orderPayload = mutableMapOf<String, Any>(
                    "marketType" to MarketType.FUTURES.name,
                    "symbol" to symbol,
                    "side" to side.name,
                    "orderType" to orderType.name,
                    "price" to entryPrice,
                    "quantity" to quantity,
                    "filledQty" to if (isImmediateFill) quantity else 0.0,
                    "leverage" to leverage,
                    "marginMode" to marginMode.name,
                    "status" to orderStatus.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (tpPrice != null && tpPrice > 0.0) orderPayload["tpPrice"] = tpPrice
                if (slPrice != null && slPrice > 0.0) orderPayload["slPrice"] = slPrice
                tx.set(orderRef, orderPayload)
                orderStatus
            }.await()

            Result.success(resultStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun closeFuturesPosition(uid: String, position: FuturesPosition, exitPrice: Double): Result<Double> {
        val path = "users/$uid/positions/${position.id}"
        return try {
            check(requireUserId() == uid)
            require(exitPrice > 0.0)
            val userRef = db.collection("users").document(uid)
            val posRef = userRef.collection("positions").document(position.id)
            val usdtRef = userRef.collection("wallets").document("USDT")

            val pnl = position.unrealizedPnl(exitPrice)
            val closeFee = exitPrice * position.size * 0.0005
            val netPnl = pnl - closeFee
            val returnedMargin = (position.margin + netPnl).coerceAtLeast(0.0)

            db.runTransaction { tx ->
                val posSnap = tx.get(posRef)
                require(posSnap.getString("status") == PositionStatus.OPEN.name) { "Position already closed." }
                val usdtSnap = tx.get(usdtRef)
                val futAvail = usdtSnap.getDouble("futuresAvailable") ?: 0.0

                tx.update(
                    usdtRef,
                    mapOf(
                        "futuresAvailable" to (futAvail + returnedMargin),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    posRef,
                    mapOf(
                        "status" to PositionStatus.CLOSED.name,
                        "realizedPnl" to netPnl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(netPnl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePositionTpSl(
        uid: String,
        positionId: String,
        tpPrice: Double?,
        slPrice: Double?
    ): Result<Unit> {
        val path = "users/$uid/positions/$positionId"
        return try {
            check(requireUserId() == uid)
            val posRef = db.collection("users").document(uid).collection("positions").document(positionId)
            val payload = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (tpPrice != null && tpPrice > 0.0) payload["tpPrice"] = tpPrice
            if (slPrice != null && slPrice > 0.0) payload["slPrice"] = slPrice
            posRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startCopyTrade(
        uid: String,
        trader: LeadTrader,
        copyMode: CopyMode,
        amountPerOrder: Double,
        allocatedMargin: Double,
        stopLossPercent: Double
    ): Result<Unit> {
        val path = "users/$uid/copy_trades"
        return try {
            check(requireUserId() == uid)
            require(amountPerOrder > 0.0 && allocatedMargin > 0.0) { "Margin must be positive." }
            require(stopLossPercent in 1.0..95.0) { "Stop loss must be 1%–95%." }

            val userRef = db.collection("users").document(uid)
            val usdtRef = userRef.collection("wallets").document("USDT")
            val copyRef = userRef.collection("copy_trades").document()

            db.runTransaction { tx ->
                val usdtSnap = tx.get(usdtRef)
                val futAvail = usdtSnap.getDouble("futuresAvailable") ?: 0.0
                require(futAvail >= allocatedMargin) {
                    "Insufficient Futures USDT balance (need ${"%.2f".format(allocatedMargin)} USDT)."
                }
                tx.update(
                    usdtRef,
                    mapOf(
                        "futuresAvailable" to (futAvail - allocatedMargin),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    copyRef,
                    mapOf(
                        "traderId" to trader.id,
                        "traderName" to trader.name,
                        "copyMode" to copyMode.name,
                        "amountPerOrder" to amountPerOrder,
                        "stopLossPercent" to stopLossPercent,
                        "allocatedMargin" to allocatedMargin,
                        "realizedPnl" to 0.0,
                        "status" to CopyStatus.ACTIVE.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun stopCopyTrade(uid: String, sub: CopySubscription): Result<Unit> {
        val path = "users/$uid/copy_trades/${sub.id}"
        return try {
            check(requireUserId() == uid)
            val userRef = db.collection("users").document(uid)
            val copyRef = userRef.collection("copy_trades").document(sub.id)
            val usdtRef = userRef.collection("wallets").document("USDT")

            db.runTransaction { tx ->
                val copySnap = tx.get(copyRef)
                require(copySnap.getString("status") == CopyStatus.ACTIVE.name) { "Copy trade already stopped." }
                val usdtSnap = tx.get(usdtRef)
                val futAvail = usdtSnap.getDouble("futuresAvailable") ?: 0.0
                val returnAmount = (sub.allocatedMargin + sub.realizedPnl).coerceAtLeast(0.0)

                tx.update(
                    usdtRef,
                    mapOf(
                        "futuresAvailable" to (futAvail + returnAmount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    copyRef,
                    mapOf(
                        "status" to CopyStatus.STOPPED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun writeWallet(
        tx: com.google.firebase.firestore.Transaction,
        ref: com.google.firebase.firestore.DocumentReference,
        exists: Boolean,
        asset: String,
        spotAvailable: Double,
        spotFrozen: Double,
        futuresAvailable: Double,
        futuresFrozen: Double
    ) {
        if (!exists) {
            tx.set(
                ref,
                mapOf(
                    "asset" to asset,
                    "spotAvailable" to spotAvailable.coerceAtLeast(0.0),
                    "spotFrozen" to spotFrozen.coerceAtLeast(0.0),
                    "futuresAvailable" to futuresAvailable.coerceAtLeast(0.0),
                    "futuresFrozen" to futuresFrozen.coerceAtLeast(0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            tx.update(
                ref,
                mapOf(
                    "spotAvailable" to spotAvailable.coerceAtLeast(0.0),
                    "spotFrozen" to spotFrozen.coerceAtLeast(0.0),
                    "futuresAvailable" to futuresAvailable.coerceAtLeast(0.0),
                    "futuresFrozen" to futuresFrozen.coerceAtLeast(0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
