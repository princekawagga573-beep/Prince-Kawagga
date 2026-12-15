package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.domain.model.AiSignalRecord
import com.example.domain.model.DemoPosition
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.ExnessAccountType
import com.example.domain.model.InstrumentCatalog
import com.example.domain.model.JournalEntry
import com.example.domain.model.PriceAlert
import com.example.domain.model.UserPreferences
import com.example.domain.model.WatchlistItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

class AndraxFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- PREFERENCES ---

    fun observePreferences(): Flow<UserPreferences?> = flow {
        val uid = requireUserId()
        val docRef = userDoc(uid).collection("preferences").document("settings")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, docRef.path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureDefaultPreferences(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/preferences/settings"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("preferences").document("settings")
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "environmentMode" to EnvironmentMode.DEMO.name,
                    "demoBalanceUsd" to 10_000.0,
                    "demoLeverage" to 100L,
                    "exnessAccountType" to ExnessAccountType.RAW_SPREAD.name,
                    "maxDailyLossPct" to 5.0,
                    "maxRiskPerTradePct" to 1.5,
                    "notificationsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        environmentMode: EnvironmentMode? = null,
        demoBalanceUsd: Double? = null,
        demoLeverage: Long? = null,
        exnessAccountType: ExnessAccountType? = null,
        maxDailyLossPct: Double? = null,
        maxRiskPerTradePct: Double? = null,
        notificationsEnabled: Boolean? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/preferences/settings"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("preferences").document("settings")
            docPath = docRef.path
            val updates = buildMap<String, Any> {
                if (environmentMode != null) put("environmentMode", environmentMode.name)
                if (demoBalanceUsd != null) put("demoBalanceUsd", demoBalanceUsd.coerceIn(0.0, 100_000_000.0))
                if (demoLeverage != null && demoLeverage in listOf(50L, 100L, 200L, 500L)) put("demoLeverage", demoLeverage)
                if (exnessAccountType != null) put("exnessAccountType", exnessAccountType.name)
                if (maxDailyLossPct != null) put("maxDailyLossPct", maxDailyLossPct.coerceIn(0.5, 50.0))
                if (maxRiskPerTradePct != null) put("maxRiskPerTradePct", maxRiskPerTradePct.coerceIn(0.1, 25.0))
                if (notificationsEnabled != null) put("notificationsEnabled", notificationsEnabled)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- WATCHLIST ---

    fun observeWatchlist(): Flow<List<WatchlistItem>> = flow {
        val uid = requireUserId()
        val colRef = userDoc(uid).collection("watchlist")
        emitAll(
            colRef.snapshots()
                .map { snap -> snap.toObjects(WatchlistItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureDefaultWatchlist(): Result<Unit> {
        var colPath = "users/${auth.currentUser?.uid ?: "unauth"}/watchlist"
        return try {
            val uid = requireUserId()
            val colRef = userDoc(uid).collection("watchlist")
            colPath = colRef.path
            val snap = colRef.get().await()
            if (snap.isEmpty) {
                val batch = db.batch()
                InstrumentCatalog.defaults.forEach { inst ->
                    val docRef = colRef.document(inst.id)
                    val payload = mapOf(
                        "userId" to uid,
                        "symbol" to inst.symbol.take(24),
                        "displayName" to inst.displayName.take(60),
                        "assetClass" to inst.assetClass.name,
                        "pinned" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(docRef, payload)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun toggleWatchlistPin(item: WatchlistItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/watchlist/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Watchlist item ID required" }
            val docRef = userDoc(uid).collection("watchlist").document(item.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "pinned" to !item.pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- DEMO POSITIONS (STRICTLY ISOLATED DEMO) ---

    fun observeDemoPositions(): Flow<List<DemoPosition>> = flow {
        val uid = requireUserId()
        val colRef = userDoc(uid).collection("demo_positions")
        emitAll(
            colRef.snapshots()
                .map { snap -> snap.toObjects(DemoPosition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    suspend fun openDemoPosition(
        symbol: String,
        side: String,
        lotSize: Double,
        entryPrice: Double,
        stopLoss: Double?,
        takeProfit: Double?,
        spreadCostUsd: Double,
        commissionUsd: Double,
        accountType: ExnessAccountType
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/demo_positions"
        return try {
            val uid = requireUserId()
            require(side in listOf("BUY", "SELL")) { "Invalid order side" }
            require(lotSize in 0.01..100.0) { "Lot size must be between 0.01 and 100.0" }
            require(entryPrice > 0.0) { "Entry price must be positive" }

            val docRef = userDoc(uid).collection("demo_positions").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "symbol" to symbol.take(24),
                "side" to side,
                "status" to "OPEN",
                "lotSize" to lotSize,
                "entryPrice" to entryPrice,
                "stopLoss" to stopLoss?.takeIf { it > 0.0 },
                "takeProfit" to takeProfit?.takeIf { it > 0.0 },
                "spreadCostUsd" to spreadCostUsd.coerceAtLeast(0.0),
                "commissionUsd" to commissionUsd.coerceAtLeast(0.0),
                "realizedPnlUsd" to 0.0,
                "accountType" to accountType.name,
                "environmentTag" to "DEMO",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDemoPositionSlTp(
        positionId: String,
        stopLoss: Double?,
        takeProfit: Double?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/demo_positions/$positionId"
        return try {
            val uid = requireUserId()
            require(positionId.isNotBlank()) { "Position ID required" }
            val docRef = userDoc(uid).collection("demo_positions").document(positionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "stopLoss" to (stopLoss?.takeIf { it > 0.0 } ?: 0.0),
                    "takeProfit" to (takeProfit?.takeIf { it > 0.0 } ?: 0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun closeDemoPosition(
        positionId: String,
        exitPrice: Double,
        realizedPnlUsd: Double,
        closeReason: String,
        newDemoBalanceUsd: Double
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/demo_positions/$positionId"
        return try {
            val uid = requireUserId()
            require(positionId.isNotBlank()) { "Position ID required" }
            require(exitPrice > 0.0) { "Exit price must be positive" }
            require(closeReason in listOf("MANUAL", "STOP_LOSS", "TAKE_PROFIT")) { "Invalid close reason" }

            val posRef = userDoc(uid).collection("demo_positions").document(positionId)
            val prefRef = userDoc(uid).collection("preferences").document("settings")
            docPath = posRef.path

            val batch = db.batch()
            batch.update(
                posRef,
                mapOf(
                    "status" to "CLOSED",
                    "exitPrice" to exitPrice,
                    "realizedPnlUsd" to realizedPnlUsd,
                    "closeReason" to closeReason,
                    "closedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                prefRef,
                mapOf(
                    "demoBalanceUsd" to newDemoBalanceUsd.coerceIn(0.0, 100_000_000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- AI SIGNALS ---

    fun observeSignals(): Flow<List<AiSignalRecord>> = flow {
        val uid = requireUserId()
        val colRef = userDoc(uid).collection("signals")
        emitAll(
            colRef.snapshots()
                .map { snap -> snap.toObjects(AiSignalRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    suspend fun saveAiSignal(signal: AiSignalRecord): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/signals"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("signals").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "symbol" to signal.symbol.take(24),
                "timeframe" to signal.timeframe,
                "action" to signal.action,
                "confidence" to signal.confidence.coerceIn(0L, 100L),
                "marketCondition" to signal.marketCondition,
                "entryReferencePrice" to signal.entryReferencePrice.coerceAtLeast(0.00001),
                "suggestedStopLoss" to signal.suggestedStopLoss.coerceAtLeast(0.0),
                "suggestedTakeProfit" to signal.suggestedTakeProfit.coerceAtLeast(0.0),
                "rationale" to signal.rationale.ifBlank { "No rationale provided." }.take(2500),
                "indicatorsSummary" to signal.indicatorsSummary.ifBlank { "Indicators evaluated." }.take(600),
                "outcome" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSignalOutcome(signalId: String, outcome: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/signals/$signalId"
        return try {
            val uid = requireUserId()
            require(outcome in listOf("HIT_TP", "HIT_SL", "INVALIDATED")) { "Invalid signal outcome" }
            val docRef = userDoc(uid).collection("signals").document(signalId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "outcome" to outcome,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- TRADING JOURNAL ---

    fun observeJournal(): Flow<List<JournalEntry>> = flow {
        val uid = requireUserId()
        val colRef = userDoc(uid).collection("journal")
        emitAll(
            colRef.snapshots()
                .map { snap -> snap.toObjects(JournalEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    suspend fun addJournalEntry(
        symbol: String,
        direction: String,
        setupTag: String,
        notes: String,
        emotion: String,
        disciplineScore: Int,
        pnlUsd: Double?,
        environmentTag: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/journal"
        return try {
            val uid = requireUserId()
            require(setupTag.isNotBlank() && setupTag.length <= 60) { "Setup tag must be 1..60 characters" }
            require(notes.isNotBlank() && notes.length <= 2500) { "Notes must be 1..2500 characters" }
            val docRef = userDoc(uid).collection("journal").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "symbol" to symbol.take(24),
                "direction" to direction,
                "setupTag" to setupTag.trim().take(60),
                "notes" to notes.trim().take(2500),
                "emotion" to emotion,
                "disciplineScore" to disciplineScore.coerceIn(1, 10).toLong(),
                "pnlUsd" to pnlUsd,
                "environmentTag" to environmentTag,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteJournalEntry(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/journal/$entryId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("journal").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ALERTS ---

    fun observeAlerts(): Flow<List<PriceAlert>> = flow {
        val uid = requireUserId()
        val colRef = userDoc(uid).collection("alerts")
        emitAll(
            colRef.snapshots()
                .map { snap -> snap.toObjects(PriceAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    suspend fun createAlert(symbol: String, condition: String, threshold: Double): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/alerts"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("alerts").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "symbol" to symbol.take(24),
                "condition" to condition,
                "threshold" to threshold,
                "active" to true,
                "triggered" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAlertState(
        alertId: String,
        active: Boolean,
        triggered: Boolean,
        lastMessage: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("alerts").document(alertId)
            docPath = docRef.path
            val updates = mapOf(
                "active" to active,
                "triggered" to triggered,
                "lastMessage" to lastMessage?.take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(alertId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("alerts").document(alertId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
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
