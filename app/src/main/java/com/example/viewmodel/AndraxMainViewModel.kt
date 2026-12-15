package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AndraxFirestoreRepository
import com.example.data.network.MarketRepository
import com.example.domain.engine.BacktestEngine
import com.example.domain.engine.PositionCalculator
import com.example.domain.engine.TechnicalAnalysisEngine
import com.example.domain.model.AndraxNotification
import com.example.domain.model.BacktestConfig
import com.example.domain.model.DemoPosition
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.ExnessAccountType
import com.example.domain.model.InstrumentCatalog
import com.example.domain.model.MarketQuote
import com.example.domain.model.PriceAlert
import com.example.domain.model.Timeframe
import com.example.domain.model.TradingInstrument
import com.example.domain.model.UserPreferences
import com.example.domain.model.WatchlistItem
import com.example.security.SecureVault
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

class AndraxMainViewModel(
    private val firestoreRepo: AndraxFirestoreRepository,
    private val marketRepo: MarketRepository,
    private val secureVault: SecureVault,
    private val currentUserId: String,
    private val onNotify: (id: Int, title: String, body: String) -> Unit
) : ViewModel() {

    private val _selectedInstrument = MutableStateFlow(InstrumentCatalog.defaults.first())
    private val _selectedTimeframe = MutableStateFlow(Timeframe.H1)
    private val _marketState = MutableStateFlow<MarketLoadState>(MarketLoadState.Loading)
    private val _watchlistQuotes = MutableStateFlow<Map<String, MarketQuote>>(emptyMap())
    private val _chartOverlays = MutableStateFlow(ChartOverlaySettings())
    private val _calendarState = MutableStateFlow<CalendarLoadState>(CalendarLoadState.Loading)
    private val _backtestConfig = MutableStateFlow(BacktestConfig())
    private val _backtestResult = MutableStateFlow<com.example.domain.model.BacktestResult?>(null)
    private val _notifications = MutableStateFlow<List<AndraxNotification>>(emptyList())
    private val _firestoreError = MutableStateFlow<String?>(null)
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _vaultInfo = MutableStateFlow(
        secureVault.getDecrypted(SecureVault.KEY_EXNESS_DEMO_SERVER) to
            secureVault.getDecrypted(SecureVault.KEY_EXNESS_DEMO_TOKEN).isNotBlank()
    )

    private val preferencesFlow = firestoreRepo.observePreferences()
        .safeFirestore(UserPreferences(userId = currentUserId))

    private val watchlistFlow = firestoreRepo.observeWatchlist()
        .safeFirestore(emptyList())

    private val positionsFlow = firestoreRepo.observeDemoPositions()
        .safeFirestore(emptyList())

    private val journalFlow = firestoreRepo.observeJournal()
        .safeFirestore(emptyList())

    private val alertsFlow = firestoreRepo.observeAlerts()
        .safeFirestore(emptyList())

    private val signalsFlow = firestoreRepo.observeSignals()
        .safeFirestore(emptyList())

    private data class MarketTuple(
        val instrument: TradingInstrument,
        val timeframe: Timeframe,
        val marketState: MarketLoadState,
        val quotes: Map<String, MarketQuote>,
        val overlays: ChartOverlaySettings
    )

    private data class FirestoreTuple(
        val preferences: UserPreferences,
        val watchlist: List<WatchlistItem>,
        val positions: List<DemoPosition>,
        val journal: List<com.example.domain.model.JournalEntry>,
        val alerts: List<PriceAlert>,
        val signals: List<com.example.domain.model.AiSignalRecord>
    )

    private data class ToolingTuple(
        val calendarState: CalendarLoadState,
        val backtestConfig: BacktestConfig,
        val backtestResult: com.example.domain.model.BacktestResult?,
        val notifications: List<AndraxNotification>,
        val firestoreError: String?,
        val statusBanner: String?,
        val vaultInfo: Pair<String, Boolean>
    )

    private val marketGroupFlow = combine(
        _selectedInstrument,
        _selectedTimeframe,
        _marketState,
        _watchlistQuotes,
        _chartOverlays
    ) { inst, tf, mState, quotes, overlays ->
        MarketTuple(inst, tf, mState, quotes, overlays)
    }

    private val firestoreGroupFlow = combine(
        combine(preferencesFlow, watchlistFlow, positionsFlow) { prefs, watch, pos ->
            Triple(prefs ?: UserPreferences(userId = currentUserId), watch, pos)
        },
        combine(journalFlow, alertsFlow, signalsFlow) { journal, alerts, signals ->
            Triple(journal, alerts, signals)
        }
    ) { left, right ->
        FirestoreTuple(
            preferences = left.first,
            watchlist = left.second,
            positions = left.third,
            journal = right.first,
            alerts = right.second,
            signals = right.third
        )
    }

    private val toolingGroupFlow = combine(
        combine(_calendarState, _backtestConfig, _backtestResult, _notifications) { cal, btCfg, btRes, notifs ->
            listOf(cal, btCfg, btRes, notifs)
        },
        combine(_firestoreError, _statusBanner, _vaultInfo) { fErr, banner, vault ->
            Triple(fErr, banner, vault)
        }
    ) { left, right ->
        ToolingTuple(
            calendarState = left[0] as CalendarLoadState,
            backtestConfig = left[1] as BacktestConfig,
            backtestResult = left[2] as com.example.domain.model.BacktestResult?,
            notifications = (left[3] as List<*>).filterIsInstance<AndraxNotification>(),
            firestoreError = right.first,
            statusBanner = right.second,
            vaultInfo = right.third
        )
    }

    val uiState: StateFlow<MainDashboardUiState> = combine(
        marketGroupFlow,
        firestoreGroupFlow,
        toolingGroupFlow
    ) { m, f, t ->
        MainDashboardUiState(
            selectedInstrument = m.instrument,
            selectedTimeframe = m.timeframe,
            marketState = m.marketState,
            watchlistQuotes = m.quotes,
            chartOverlays = m.overlays,
            preferences = f.preferences,
            watchlist = f.watchlist.sortedByDescending { it.pinned },
            demoPositions = f.positions.sortedByDescending { it.createdAt?.seconds ?: 0L },
            journalEntries = f.journal.sortedByDescending { it.createdAt?.seconds ?: 0L },
            alerts = f.alerts.sortedByDescending { it.createdAt?.seconds ?: 0L },
            signals = f.signals.sortedByDescending { it.createdAt?.seconds ?: 0L },
            calendarState = t.calendarState,
            backtestConfig = t.backtestConfig,
            backtestResult = t.backtestResult,
            notifications = t.notifications,
            firestoreError = t.firestoreError,
            statusBanner = t.statusBanner,
            exnessDemoServer = t.vaultInfo.first,
            exnessDemoTokenConfigured = t.vaultInfo.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MainDashboardUiState()
    )

    init {
        bootstrapUserDocs()
        refreshMarketData()
        refreshWatchlistQuotes()
        refreshEconomicCalendar()
        startLiveQuoteTicker()
    }

    private fun bootstrapUserDocs() {
        viewModelScope.launch {
            firestoreRepo.ensureDefaultPreferences().onFailure { e ->
                _firestoreError.value = e.localizedMessage ?: "Failed to initialize account settings"
            }
            firestoreRepo.ensureDefaultWatchlist()
        }
    }

    private fun startLiveQuoteTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                refreshMarketData(silent = true)
                refreshWatchlistQuotes()
            }
        }
    }

    fun selectInstrument(instrument: TradingInstrument) {
        _selectedInstrument.value = instrument
        refreshMarketData()
    }

    fun selectTimeframe(timeframe: Timeframe) {
        _selectedTimeframe.value = timeframe
        refreshMarketData()
    }

    fun updateChartOverlays(transform: (ChartOverlaySettings) -> ChartOverlaySettings) {
        _chartOverlays.update(transform)
    }

    fun dismissBanner() {
        _statusBanner.value = null
        _firestoreError.value = null
    }

    fun refreshMarketData(silent: Boolean = false) {
        val inst = _selectedInstrument.value
        val tf = _selectedTimeframe.value
        val acctType = ExnessAccountType.fromRaw(uiState.value.preferences.exnessAccountType)

        viewModelScope.launch {
            if (!silent || _marketState.value !is MarketLoadState.Ready) {
                _marketState.value = MarketLoadState.Loading
            }
            val result = marketRepo.fetchMarketBundle(inst, tf, acctType)
            result.fold(
                onSuccess = { bundle ->
                    val snapshot = TechnicalAnalysisEngine.analyze(
                        candles = bundle.candles,
                        higherTimeframeCandles = bundle.higherTimeframeCandles
                    )
                    _marketState.value = MarketLoadState.Ready(bundle, snapshot)
                    _watchlistQuotes.update { it + (inst.symbol to bundle.quote) }
                    evaluateOpenPositionsSlTp(bundle.quote)
                    evaluateAlerts(bundle.quote, snapshot.rsi14)
                },
                onFailure = { error ->
                    if (!silent || _marketState.value !is MarketLoadState.Ready) {
                        _marketState.value = MarketLoadState.Error(
                            error.localizedMessage ?: "Unable to connect to live market feeds."
                        )
                    }
                }
            )
        }
    }

    fun refreshWatchlistQuotes() {
        val acctType = ExnessAccountType.fromRaw(uiState.value.preferences.exnessAccountType)
        viewModelScope.launch {
            val quotes = marketRepo.fetchQuickQuotes(InstrumentCatalog.defaults, acctType)
            if (quotes.isNotEmpty()) {
                _watchlistQuotes.update { it + quotes }
            }
        }
    }

    fun refreshEconomicCalendar() {
        viewModelScope.launch {
            _calendarState.value = CalendarLoadState.Loading
            marketRepo.fetchEconomicCalendar().fold(
                onSuccess = { events ->
                    _calendarState.value = CalendarLoadState.Ready(events)
                },
                onFailure = { err ->
                    _calendarState.value = CalendarLoadState.Error(
                        err.localizedMessage ?: "Unable to load live economic calendar."
                    )
                }
            )
        }
    }

    fun computeAccountMetrics(state: MainDashboardUiState): AccountMetrics {
        val prefs = state.preferences
        val env = EnvironmentMode.fromRaw(prefs.environmentMode)
        val acct = ExnessAccountType.fromRaw(prefs.exnessAccountType)
        val openPositions = state.demoPositions.filter { it.status == "OPEN" }
        val closedPositions = state.demoPositions.filter { it.status == "CLOSED" }

        var unrealized = 0.0
        var usedMargin = 0.0
        for (pos in openPositions) {
            val inst = InstrumentCatalog.findBySymbol(pos.symbol)
            val quote = state.watchlistQuotes[pos.symbol]
            if (quote != null) {
                unrealized += PositionCalculator.calculateFloatingPnlUsd(pos, inst, quote.bid, quote.ask)
            }
            usedMargin += PositionCalculator.calculateMarginRequiredUsd(
                instrument = inst,
                lots = pos.lotSize,
                entryPrice = pos.entryPrice,
                leverage = prefs.demoLeverage
            )
        }

        val equity = prefs.demoBalanceUsd + unrealized
        val freeMargin = (equity - usedMargin).coerceAtLeast(0.0)
        val marginLevel = if (usedMargin > 0.0) (equity / usedMargin) * 100.0 else 0.0
        val realized = closedPositions.sumOf { it.realizedPnlUsd }
        val wins = closedPositions.filter { it.realizedPnlUsd > 0.0 }
        val losses = closedPositions.filter { it.realizedPnlUsd <= 0.0 }
        val winRate = if (closedPositions.isNotEmpty()) (wins.size.toDouble() / closedPositions.size) * 100.0 else 0.0
        val grossWin = wins.sumOf { it.realizedPnlUsd }
        val grossLoss = abs(losses.sumOf { it.realizedPnlUsd })
        val pf = when {
            grossLoss > 0.0 -> grossWin / grossLoss
            grossWin > 0.0 -> 99.0
            else -> 0.0
        }

        return AccountMetrics(
            environmentMode = env,
            accountType = acct,
            balanceUsd = prefs.demoBalanceUsd,
            unrealizedPnlUsd = unrealized,
            equityUsd = equity,
            usedMarginUsd = usedMargin,
            freeMarginUsd = freeMargin,
            marginLevelPct = marginLevel,
            realizedPnlUsd = realized,
            winRatePct = winRate,
            profitFactor = pf,
            leverage = prefs.demoLeverage
        )
    }

    // --- ENVIRONMENT & EXNESS DEMO CONTROLS ---

    fun setEnvironmentMode(mode: EnvironmentMode) {
        viewModelScope.launch {
            firestoreRepo.updatePreferences(environmentMode = mode)
                .onSuccess {
                    _statusBanner.value = if (mode == EnvironmentMode.DEMO) {
                        "Switched to DEMO simulation environment."
                    } else {
                        "Switched to REAL READ-ONLY market analysis. Execution disabled."
                    }
                }
                .onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    fun updateDemoSettings(
        leverage: Long,
        accountType: ExnessAccountType,
        maxDailyLossPct: Double,
        maxRiskPerTradePct: Double,
        notificationsEnabled: Boolean
    ) {
        viewModelScope.launch {
            firestoreRepo.updatePreferences(
                demoLeverage = leverage,
                exnessAccountType = accountType,
                maxDailyLossPct = maxDailyLossPct,
                maxRiskPerTradePct = maxRiskPerTradePct,
                notificationsEnabled = notificationsEnabled
            ).onSuccess {
                _statusBanner.value = "Account & risk parameters updated."
                refreshMarketData(silent = true)
            }.onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    fun resetDemoBalance(amountUsd: Double = 10_000.0) {
        viewModelScope.launch {
            if (EnvironmentMode.fromRaw(uiState.value.preferences.environmentMode) != EnvironmentMode.DEMO) {
                _statusBanner.value = "Switch to DEMO mode to reset virtual balance."
                return@launch
            }
            firestoreRepo.updatePreferences(demoBalanceUsd = amountUsd)
                .onSuccess { _statusBanner.value = "Virtual Demo balance reset to $${amountUsd.toInt()}." }
                .onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    fun saveExnessDemoBridgeConfig(serverName: String, readOnlyToken: String) {
        val cleanServer = serverName.trim()
        val cleanToken = readOnlyToken.trim()
        secureVault.putEncrypted(SecureVault.KEY_EXNESS_DEMO_SERVER, cleanServer)
        secureVault.putEncrypted(SecureVault.KEY_EXNESS_DEMO_TOKEN, cleanToken)
        _vaultInfo.value = cleanServer to cleanToken.isNotBlank()
        _statusBanner.value = "Encrypted Exness Demo bridge metadata saved in Android Keystore."
    }

    fun clearExnessDemoBridgeConfig() {
        secureVault.clearAll()
        _vaultInfo.value = "" to false
        _statusBanner.value = "Cleared local encrypted Exness Demo bridge credentials."
    }

    // --- DEMO ORDER EXECUTION (HARD GUARDED AGAINST REAL MODE) ---

    fun openDemoOrder(
        side: String,
        lotSize: Double,
        stopLoss: Double?,
        takeProfit: Double?
    ) {
        val state = uiState.value
        val env = EnvironmentMode.fromRaw(state.preferences.environmentMode)
        if (env != EnvironmentMode.DEMO) {
            _statusBanner.value = "Blocked: Real Environment is strictly Read-Only. Switch to DEMO to simulate trades."
            return
        }
        val readyMarket = state.marketState as? MarketLoadState.Ready
        if (readyMarket == null) {
            _statusBanner.value = "Cannot place simulated order without live market quote."
            return
        }

        val quote = readyMarket.bundle.quote
        val inst = readyMarket.bundle.instrument
        val acctType = ExnessAccountType.fromRaw(state.preferences.exnessAccountType)
        val entryPrice = if (side == "BUY") quote.ask else quote.bid
        val marginReq = PositionCalculator.calculateMarginRequiredUsd(
            instrument = inst,
            lots = lotSize,
            entryPrice = entryPrice,
            leverage = state.preferences.demoLeverage
        )
        val metrics = computeAccountMetrics(state)
        if (marginReq > metrics.freeMarginUsd) {
            _statusBanner.value = String.format(
                Locale.US,
                "Insufficient virtual margin: requires $%.2f, available $%.2f.",
                marginReq,
                metrics.freeMarginUsd
            )
            return
        }

        val spreadCost = PositionCalculator.calculateSpreadCostUsd(inst, lotSize, quote.spreadPips, entryPrice, acctType)
        val commission = PositionCalculator.calculateCommissionUsd(inst, lotSize, acctType)

        viewModelScope.launch {
            firestoreRepo.openDemoPosition(
                symbol = inst.symbol,
                side = side,
                lotSize = lotSize,
                entryPrice = entryPrice,
                stopLoss = stopLoss,
                takeProfit = takeProfit,
                spreadCostUsd = spreadCost,
                commissionUsd = commission,
                accountType = acctType
            ).onSuccess {
                _statusBanner.value = "DEMO $side $lotSize lots ${inst.symbol} @ ${formatPrice(entryPrice, inst.priceDecimals)}"
            }.onFailure {
                _firestoreError.value = it.localizedMessage ?: "Failed to place demo order."
            }
        }
    }

    fun modifyDemoPositionSlTp(positionId: String, stopLoss: Double?, takeProfit: Double?) {
        viewModelScope.launch {
            firestoreRepo.updateDemoPositionSlTp(positionId, stopLoss, takeProfit)
                .onSuccess { _statusBanner.value = "Updated position SL/TP." }
                .onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    fun closeDemoPositionManually(position: DemoPosition) {
        val state = uiState.value
        if (EnvironmentMode.fromRaw(state.preferences.environmentMode) != EnvironmentMode.DEMO) {
            _statusBanner.value = "Switch to DEMO mode to manage simulated positions."
            return
        }
        val quote = state.watchlistQuotes[position.symbol]
        if (quote == null) {
            _statusBanner.value = "Waiting for live quote on ${position.symbol} to close position."
            return
        }
        closePositionInternal(position, quote, "MANUAL")
    }

    private fun closePositionInternal(position: DemoPosition, quote: MarketQuote, reason: String) {
        val inst = InstrumentCatalog.findBySymbol(position.symbol)
        val exitPrice = if (position.side == "BUY") quote.bid else quote.ask
        val netPnl = PositionCalculator.calculateFloatingPnlUsd(position, inst, quote.bid, quote.ask)
        val newBalance = (uiState.value.preferences.demoBalanceUsd + netPnl).coerceAtLeast(0.0)

        viewModelScope.launch {
            firestoreRepo.closeDemoPosition(
                positionId = position.id,
                exitPrice = exitPrice,
                realizedPnlUsd = netPnl,
                closeReason = reason,
                newDemoBalanceUsd = newBalance
            ).onSuccess {
                val sign = if (netPnl >= 0) "+" else ""
                val msg = "Closed ${position.symbol} ($reason): $sign$${String.format(Locale.US, "%.2f", netPnl)}"
                _statusBanner.value = msg
                pushNotification("DEMO Position Closed", msg, position.symbol, "EXECUTION")
            }.onFailure {
                _firestoreError.value = it.localizedMessage
            }
        }
    }

    private fun evaluateOpenPositionsSlTp(quote: MarketQuote) {
        val openForSymbol = uiState.value.demoPositions.filter {
            it.status == "OPEN" && it.symbol == quote.symbol
        }
        for (pos in openForSymbol) {
            val sl = pos.stopLoss ?: 0.0
            val tp = pos.takeProfit ?: 0.0
            val checkPrice = if (pos.side == "BUY") quote.bid else quote.ask
            val hitSl = sl > 0.0 && ((pos.side == "BUY" && checkPrice <= sl) || (pos.side == "SELL" && checkPrice >= sl))
            val hitTp = tp > 0.0 && ((pos.side == "BUY" && checkPrice >= tp) || (pos.side == "SELL" && checkPrice <= tp))
            if (hitSl) {
                closePositionInternal(pos, quote, "STOP_LOSS")
            } else if (hitTp) {
                closePositionInternal(pos, quote, "TAKE_PROFIT")
            }
        }
    }

    // --- BACKTESTING ---

    fun runBacktest(config: BacktestConfig) {
        _backtestConfig.value = config
        val ready = _marketState.value as? MarketLoadState.Ready
        if (ready == null) {
            _statusBanner.value = "Load live historical candles first to run a backtest."
            return
        }
        val result = BacktestEngine.runBacktest(
            instrument = ready.bundle.instrument,
            timeframe = ready.bundle.timeframe,
            candles = ready.bundle.candles,
            config = config
        )
        _backtestResult.value = result
    }

    // --- WATCHLIST, JOURNAL & ALERTS ---

    fun toggleWatchlistPin(item: WatchlistItem) {
        viewModelScope.launch {
            firestoreRepo.toggleWatchlistPin(item)
                .onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    fun addJournalEntry(
        symbol: String,
        direction: String,
        setupTag: String,
        notes: String,
        emotion: String,
        disciplineScore: Int,
        pnlUsd: Double?
    ) {
        val envTag = if (EnvironmentMode.fromRaw(uiState.value.preferences.environmentMode) == EnvironmentMode.DEMO) {
            "DEMO"
        } else "REAL_ANALYSIS"
        viewModelScope.launch {
            firestoreRepo.addJournalEntry(
                symbol = symbol,
                direction = direction,
                setupTag = setupTag,
                notes = notes,
                emotion = emotion,
                disciplineScore = disciplineScore,
                pnlUsd = pnlUsd,
                environmentTag = envTag
            ).onSuccess {
                _statusBanner.value = "Journal entry saved."
            }.onFailure {
                _firestoreError.value = it.localizedMessage
            }
        }
    }

    fun deleteJournalEntry(entryId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteJournalEntry(entryId)
                .onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    fun createAlert(symbol: String, condition: String, threshold: Double) {
        viewModelScope.launch {
            firestoreRepo.createAlert(symbol, condition, threshold)
                .onSuccess { _statusBanner.value = "Alert armed for $symbol." }
                .onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    fun toggleAlertActive(alert: PriceAlert) {
        viewModelScope.launch {
            firestoreRepo.updateAlertState(alert.id, !alert.active, false, alert.lastMessage)
                .onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteAlert(alertId)
                .onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    fun updateSignalOutcome(signalId: String, outcome: String) {
        viewModelScope.launch {
            firestoreRepo.updateSignalOutcome(signalId, outcome)
                .onSuccess { _statusBanner.value = "Signal outcome recorded: $outcome" }
                .onFailure { _firestoreError.value = it.localizedMessage }
        }
    }

    private fun evaluateAlerts(quote: MarketQuote, rsi14: Double) {
        val activeAlerts = uiState.value.alerts.filter { it.active && !it.triggered && it.symbol == quote.symbol }
        for (alert in activeAlerts) {
            val hit = when (alert.condition) {
                "PRICE_ABOVE" -> quote.mid >= alert.threshold
                "PRICE_BELOW" -> quote.mid <= alert.threshold
                "RSI_OVERBOUGHT" -> rsi14 >= alert.threshold
                "RSI_OVERSOLD" -> rsi14 <= alert.threshold
                else -> false
            }
            if (hit) {
                val msg = "${alert.symbol} triggered ${alert.condition} (${String.format(Locale.US, "%.2f", alert.threshold)})"
                viewModelScope.launch {
                    firestoreRepo.updateAlertState(alert.id, active = false, triggered = true, lastMessage = msg)
                }
                pushNotification("ANDRAX Alert Triggered", msg, alert.symbol, "ALERT")
            }
        }
    }

    fun pushNotification(title: String, body: String, symbol: String, category: String) {
        val item = AndraxNotification(
            id = UUID.randomUUID().toString(),
            title = title,
            body = body,
            symbol = symbol,
            category = category
        )
        _notifications.update { (listOf(item) + it).take(30) }
        if (uiState.value.preferences.notificationsEnabled) {
            onNotify(item.id.hashCode(), title, body)
        }
    }

    private fun <T> Flow<T>.safeFirestore(fallback: T): Flow<T> = this.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Firestore stream error", root)
        _firestoreError.value = root.message ?: "Firestore sync error"
        emit(fallback)
    }

    private fun formatPrice(price: Double, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", price)

    companion object {
        private const val TAG = "AndraxMainVM"
    }
}
