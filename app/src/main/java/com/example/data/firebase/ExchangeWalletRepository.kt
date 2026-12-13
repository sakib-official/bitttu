package com.example.data.firebase

import com.example.data.model.AlertConditionType
import com.example.data.model.AlertFrequency
import com.example.data.model.DepositRequest
import com.example.data.model.ExchangeCatalog
import com.example.data.model.ExternalAddress
import com.example.data.model.KycDocumentType
import com.example.data.model.KycRequest
import com.example.data.model.KycStatus
import com.example.data.model.PriceAlert
import com.example.data.model.RequestStatus
import com.example.data.model.UserProfile
import com.example.data.model.WalletBalance
import com.example.data.model.WithdrawalRequest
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
import java.security.MessageDigest

class ExchangeWalletRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun isPlatformAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email == PLATFORM_ADMIN_EMAIL && user.isEmailVerified
    }

    suspend fun ensureUserInitialized(uid: String, email: String, displayName: String): Result<Unit> {
        val userPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Authenticated user mismatch." }
            val userRef = db.collection("users").document(uid)
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().ifBlank { email.substringBefore("@").ifBlank { "Trader" } }.take(80)
                val profilePayload = mapOf(
                    "userId" to uid,
                    "email" to email.take(150),
                    "displayName" to safeName,
                    "kycStatus" to KycStatus.UNVERIFIED.name,
                    "favoriteSymbols" to listOf("BTCUSDT", "ETHUSDT", "SOLUSDT"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(profilePayload).await()

                // Initialize default USDT wallet row with clean 0.0 balance
                val usdtWalletRef = userRef.collection("wallets").document("USDT")
                usdtWalletRef.set(
                    mapOf(
                        "asset" to "USDT",
                        "spotAvailable" to 0.0,
                        "spotFrozen" to 0.0,
                        "futuresAvailable" to 0.0,
                        "futuresFrozen" to 0.0,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.GET, path, uid); throw error }
        )
    }

    fun observeWallets(uid: String): Flow<List<WalletBalance>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/wallets"
        emitAll(
            db.collection("users").document(uid).collection("wallets")
                .snapshots()
                .map { snap -> snap.toObjects(WalletBalance::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observeAddressBook(uid: String): Flow<List<ExternalAddress>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/address_book"
        emitAll(
            db.collection("users").document(uid).collection("address_book")
                .snapshots()
                .map { snap -> snap.toObjects(ExternalAddress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observePriceAlerts(uid: String): Flow<List<PriceAlert>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/price_alerts"
        emitAll(
            db.collection("users").document(uid).collection("price_alerts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PriceAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observeKycRequests(uid: String, asGlobalAdmin: Boolean): Flow<List<KycRequest>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "kyc_requests"
        val query = if (asGlobalAdmin && isPlatformAdmin()) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(KycRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observeDepositRequests(uid: String, asGlobalAdmin: Boolean): Flow<List<DepositRequest>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "deposit_requests"
        val query = if (asGlobalAdmin && isPlatformAdmin()) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(DepositRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observeWithdrawalRequests(uid: String, asGlobalAdmin: Boolean): Flow<List<WithdrawalRequest>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "withdrawal_requests"
        val query = if (asGlobalAdmin && isPlatformAdmin()) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    suspend fun toggleFavoriteSymbol(uid: String, symbol: String, currentFavorites: List<String>): Result<Unit> {
        val path = "users/$uid"
        return try {
            check(requireUserId() == uid)
            val updated = if (symbol in currentFavorites) {
                currentFavorites - symbol
            } else {
                (currentFavorites + symbol).distinct().take(30)
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "favoriteSymbols" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setWithdrawalPin(uid: String, pin: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            check(requireUserId() == uid)
            require(pin.length == 6 && pin.all { it.isDigit() }) { "PIN must be exactly 6 digits." }
            db.collection("users").document(uid).update(
                mapOf(
                    "pinHash" to sha256(pin),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        return sha256(pin) == storedHash
    }

    suspend fun internalTransfer(
        uid: String,
        asset: String,
        amount: Double,
        spotToFutures: Boolean
    ): Result<Unit> {
        val path = "users/$uid/wallets/$asset"
        return try {
            check(requireUserId() == uid)
            require(amount > 0.0) { "Transfer amount must be positive." }
            val walletRef = db.collection("users").document(uid).collection("wallets").document(asset)
            db.runTransaction { tx ->
                val snap = tx.get(walletRef)
                val spotAvail = (snap.getDouble("spotAvailable") ?: 0.0)
                val spotFrozen = (snap.getDouble("spotFrozen") ?: 0.0)
                val futAvail = (snap.getDouble("futuresAvailable") ?: 0.0)
                val futFrozen = (snap.getDouble("futuresFrozen") ?: 0.0)

                val newSpot: Double
                val newFut: Double
                if (spotToFutures) {
                    require(spotAvail >= amount) { "Insufficient Spot available $asset balance." }
                    newSpot = spotAvail - amount
                    newFut = futAvail + amount
                } else {
                    require(futAvail >= amount) { "Insufficient Futures available $asset balance." }
                    newSpot = spotAvail + amount
                    newFut = futAvail - amount
                }

                if (!snap.exists()) {
                    tx.set(
                        walletRef,
                        mapOf(
                            "asset" to asset,
                            "spotAvailable" to newSpot,
                            "spotFrozen" to 0.0,
                            "futuresAvailable" to newFut,
                            "futuresFrozen" to 0.0,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.update(
                        walletRef,
                        mapOf(
                            "spotAvailable" to newSpot,
                            "futuresAvailable" to newFut,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addExternalAddress(
        uid: String,
        label: String,
        asset: String,
        network: String,
        address: String,
        memoTag: String?,
        whitelisted: Boolean
    ): Result<Unit> {
        val path = "users/$uid/address_book"
        return try {
            check(requireUserId() == uid)
            val cleanLabel = label.trim()
            val cleanAddress = address.trim()
            require(cleanLabel.length in 1..60) { "Label must be 1–60 characters." }
            require(cleanAddress.length in 8..150) { "Address must be 8–150 characters." }
            val docRef = db.collection("users").document(uid).collection("address_book").document()
            val payload = mutableMapOf<String, Any>(
                "label" to cleanLabel,
                "asset" to asset,
                "network" to network,
                "address" to cleanAddress,
                "whitelisted" to whitelisted,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanMemo = memoTag?.trim()
            if (!cleanMemo.isNullOrEmpty()) {
                payload["memoTag"] = cleanMemo.take(64)
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExternalAddress(uid: String, addressId: String): Result<Unit> {
        val path = "users/$uid/address_book/$addressId"
        return try {
            check(requireUserId() == uid)
            require(addressId.isNotBlank())
            db.collection("users").document(uid).collection("address_book").document(addressId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitKycRequest(
        uid: String,
        userEmail: String,
        fullName: String,
        country: String,
        docType: KycDocumentType,
        docNumber: String,
        frontDocLabel: String,
        backDocLabel: String?,
        selfieLabel: String
    ): Result<Unit> {
        val kycPath = "kyc_requests"
        return try {
            check(requireUserId() == uid)
            val cleanName = fullName.trim()
            val cleanCountry = country.trim()
            val cleanDoc = docNumber.trim()
            require(cleanName.length in 2..100) { "Full name must be 2–100 characters." }
            require(cleanCountry.length in 2..80) { "Country must be 2–80 characters." }
            require(cleanDoc.length in 3..64) { "Document number must be 3–64 characters." }
            require(frontDocLabel.isNotBlank()) { "Please select an ID front image." }
            require(selfieLabel.isNotBlank()) { "Please select a selfie verification photo." }

            val reqRef = db.collection(kycPath).document()
            val userRef = db.collection("users").document(uid)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "userEmail" to userEmail.take(150),
                "fullName" to cleanName,
                "country" to cleanCountry,
                "documentType" to docType.name,
                "documentNumber" to cleanDoc,
                "frontDocLabel" to frontDocLabel.take(150),
                "selfieLabel" to selfieLabel.take(150),
                "status" to RequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!backDocLabel.isNullOrBlank()) {
                payload["backDocLabel"] = backDocLabel.trim().take(150)
            }

            db.runBatch { batch ->
                batch.set(reqRef, payload)
                batch.update(
                    userRef,
                    mapOf(
                        "kycStatus" to KycStatus.PENDING.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, kycPath)
            Result.failure(e)
        }
    }

    suspend fun submitDepositRequest(
        uid: String,
        userEmail: String,
        asset: String,
        network: String,
        amount: Double,
        txId: String,
        receiptLabel: String?
    ): Result<Unit> {
        val path = "deposit_requests"
        return try {
            check(requireUserId() == uid)
            val cleanTx = txId.trim()
            require(amount > 0.0) { "Deposit amount must be greater than 0." }
            require(cleanTx.length in 6..150) { "TXID / Hash must be 6–150 characters." }

            val depositAddr = ExchangeCatalog.deterministicDepositAddress(uid, asset, network)
            val docRef = db.collection(path).document()
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "userEmail" to userEmail.take(150),
                "asset" to asset,
                "network" to network,
                "depositAddress" to depositAddr,
                "amount" to amount,
                "txId" to cleanTx,
                "status" to RequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!receiptLabel.isNullOrBlank()) {
                payload["receiptLabel"] = receiptLabel.trim().take(150)
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitWithdrawalRequest(
        uid: String,
        userEmail: String,
        asset: String,
        network: String,
        destinationAddress: String,
        destinationLabel: String,
        amount: Double,
        networkFee: Double
    ): Result<Unit> {
        val path = "withdrawal_requests"
        return try {
            check(requireUserId() == uid)
            val cleanAddr = destinationAddress.trim()
            val cleanLabel = destinationLabel.trim().ifBlank { "External Wallet" }.take(64)
            require(cleanAddr.length in 8..150) { "Destination address must be 8–150 characters." }
            val netAmount = amount - networkFee
            require(amount > 0.0 && netAmount > 0.0) { "Amount must exceed network fee ($networkFee $asset)." }

            val walletRef = db.collection("users").document(uid).collection("wallets").document(asset)
            val reqRef = db.collection(path).document()

            db.runTransaction { tx ->
                val walletSnap = tx.get(walletRef)
                val spotAvail = walletSnap.getDouble("spotAvailable") ?: 0.0
                val spotFrozen = walletSnap.getDouble("spotFrozen") ?: 0.0
                require(spotAvail >= amount) { "Insufficient Spot available $asset balance." }

                tx.update(
                    walletRef,
                    mapOf(
                        "spotAvailable" to (spotAvail - amount),
                        "spotFrozen" to (spotFrozen + amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    reqRef,
                    mapOf(
                        "userId" to uid,
                        "userEmail" to userEmail.take(150),
                        "asset" to asset,
                        "network" to network,
                        "destinationAddress" to cleanAddr,
                        "destinationLabel" to cleanLabel,
                        "amount" to amount,
                        "networkFee" to networkFee,
                        "netAmount" to netAmount,
                        "status" to RequestStatus.PENDING.name,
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
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewKycRequest(
        request: KycRequest,
        approve: Boolean,
        reviewNote: String
    ): Result<Unit> {
        val path = "kyc_requests/${request.id}"
        return try {
            requireUserId()
            val reqRef = db.collection("kyc_requests").document(request.id)
            val userRef = db.collection("users").document(request.userId)
            val newReqStatus = if (approve) RequestStatus.APPROVED.name else RequestStatus.REJECTED.name
            val newKycStatus = if (approve) KycStatus.VERIFIED.name else KycStatus.REJECTED.name
            val cleanNote = reviewNote.trim().take(300)

            db.runTransaction { tx ->
                val snap = tx.get(reqRef)
                require(snap.exists()) { "KYC request not found." }
                val updateReq = mutableMapOf<String, Any>(
                    "status" to newReqStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote.isNotEmpty()) updateReq["reviewNote"] = cleanNote
                tx.update(reqRef, updateReq)

                val updateUser = mutableMapOf<String, Any>(
                    "kycStatus" to newKycStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!approve && cleanNote.isNotEmpty()) {
                    updateUser["kycRejectionReason"] = cleanNote
                }
                tx.update(userRef, updateUser)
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

    suspend fun reviewDepositRequest(
        request: DepositRequest,
        approve: Boolean,
        reviewNote: String
    ): Result<Unit> {
        val path = "deposit_requests/${request.id}"
        return try {
            requireUserId()
            val reqRef = db.collection("deposit_requests").document(request.id)
            val walletRef = db.collection("users").document(request.userId)
                .collection("wallets").document(request.asset)
            val newStatus = if (approve) RequestStatus.APPROVED.name else RequestStatus.REJECTED.name
            val cleanNote = reviewNote.trim().take(300)

            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                require(reqSnap.exists()) { "Deposit request not found." }
                val currentStatus = reqSnap.getString("status")
                require(currentStatus == RequestStatus.PENDING.name || isPlatformAdmin()) {
                    "Request already finalized."
                }
                val walletSnap = if (approve) tx.get(walletRef) else null

                val updateReq = mutableMapOf<String, Any>(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote.isNotEmpty()) updateReq["reviewNote"] = cleanNote
                tx.update(reqRef, updateReq)

                if (approve && currentStatus == RequestStatus.PENDING.name) {
                    val existingAvail = walletSnap?.getDouble("spotAvailable") ?: 0.0
                    if (walletSnap == null || !walletSnap.exists()) {
                        tx.set(
                            walletRef,
                            mapOf(
                                "asset" to request.asset,
                                "spotAvailable" to request.amount,
                                "spotFrozen" to 0.0,
                                "futuresAvailable" to 0.0,
                                "futuresFrozen" to 0.0,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.update(
                            walletRef,
                            mapOf(
                                "spotAvailable" to (existingAvail + request.amount),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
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

    suspend fun reviewWithdrawalRequest(
        request: WithdrawalRequest,
        approve: Boolean,
        reviewNote: String
    ): Result<Unit> {
        val path = "withdrawal_requests/${request.id}"
        return try {
            requireUserId()
            val reqRef = db.collection("withdrawal_requests").document(request.id)
            val walletRef = db.collection("users").document(request.userId)
                .collection("wallets").document(request.asset)
            val newStatus = if (approve) RequestStatus.APPROVED.name else RequestStatus.REJECTED.name
            val cleanNote = reviewNote.trim().take(300)

            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                require(reqSnap.exists()) { "Withdrawal request not found." }
                val currentStatus = reqSnap.getString("status")
                require(currentStatus == RequestStatus.PENDING.name || isPlatformAdmin()) {
                    "Request already finalized."
                }
                val walletSnap = tx.get(walletRef)
                val spotAvail = walletSnap.getDouble("spotAvailable") ?: 0.0
                val spotFrozen = walletSnap.getDouble("spotFrozen") ?: 0.0

                val updateReq = mutableMapOf<String, Any>(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote.isNotEmpty()) updateReq["reviewNote"] = cleanNote
                tx.update(reqRef, updateReq)

                if (currentStatus == RequestStatus.PENDING.name && walletSnap.exists()) {
                    val releaseAmount = minOf(spotFrozen, request.amount)
                    if (approve) {
                        tx.update(
                            walletRef,
                            mapOf(
                                "spotFrozen" to (spotFrozen - releaseAmount).coerceAtLeast(0.0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.update(
                            walletRef,
                            mapOf(
                                "spotAvailable" to (spotAvail + releaseAmount),
                                "spotFrozen" to (spotFrozen - releaseAmount).coerceAtLeast(0.0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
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

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun createPriceAlert(
        uid: String,
        symbol: String,
        baseAsset: String,
        conditionType: AlertConditionType,
        targetValue: Double,
        frequency: AlertFrequency,
        note: String?
    ): Result<Unit> {
        val path = "users/$uid/price_alerts"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            require(targetValue > 0.0) { "Target value must be positive." }
            val ref = db.collection("users").document(uid).collection("price_alerts").document()
            val payload = mutableMapOf<String, Any>(
                "symbol" to symbol.trim().uppercase().take(20),
                "baseAsset" to baseAsset.trim().uppercase().take(12),
                "conditionType" to conditionType.name,
                "targetValue" to targetValue,
                "frequency" to frequency.name,
                "enabled" to true,
                "triggerCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanNote = note?.trim()?.take(140)
            if (!cleanNote.isNullOrEmpty()) {
                payload["note"] = cleanNote
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePriceAlert(uid: String, alertId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$uid/price_alerts/$alertId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).collection("price_alerts").document(alertId)
                .update(
                    mapOf(
                        "enabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPriceAlertTriggered(
        uid: String,
        alert: PriceAlert,
        triggeredPrice: Double
    ): Result<Unit> {
        val path = "users/$uid/price_alerts/${alert.id}"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val ref = db.collection("users").document(uid).collection("price_alerts").document(alert.id)
            val keepEnabled = alert.parsedFrequency == AlertFrequency.RECURRING
            ref.update(
                mapOf(
                    "enabled" to keepEnabled,
                    "triggerCount" to (alert.triggerCount + 1),
                    "lastTriggeredPrice" to triggeredPrice,
                    "lastTriggeredAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePriceAlert(uid: String, alertId: String): Result<Unit> {
        val path = "users/$uid/price_alerts/$alertId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).collection("price_alerts").document(alertId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val PLATFORM_ADMIN_EMAIL = "marufna01@gmail.com"
    }
}
