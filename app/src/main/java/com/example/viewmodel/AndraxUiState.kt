package com.example.viewmodel

import com.example.domain.model.AiSignalRecord
import com.example.domain.model.AndraxNotification
import com.example.domain.model.BacktestConfig
import com.example.domain.model.BacktestResult
import com.example.domain.model.ChatMessage
import com.example.domain.model.DemoPosition
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.ExnessAccountType
import com.example.domain.model.ExplainableAiAnalysis
import com.example.domain.model.InstrumentCatalog
import com.example.domain.model.JournalEntry
import com.example.domain.model.MarketBundle
import com.example.domain.model.MarketQuote
import com.example.domain.model.PriceAlert
import com.example.domain.model.TechnicalSnapshot
import com.example.domain.model.Timeframe
import com.example.domain.model.TradingInstrument
import com.example.domain.model.UserPreferences
import com.example.domain.model.WatchlistItem

sealed interface MarketLoadState {
    data object Loading : MarketLoadState
    data class Ready(
        val bundle: MarketBundle,
        val technical: TechnicalSnapshot
    ) : MarketLoadState
    data class Error(val message: String) : MarketLoadState
}

sealed interface CalendarLoadState {
    data object Loading : CalendarLoadState
    data class Ready(val events: List<EconomicEvent>) : CalendarLoadState
    data class Error(val message: String) : CalendarLoadState
}

sealed interface AiSignalState {
    data object Idle : AiSignalState
    data object Analyzing : AiSignalState
    data class Ready(val analysis: ExplainableAiAnalysis) : AiSignalState
    data class Error(val message: String) : AiSignalState
}

enum class ChartSubPane(val label: String) {
    RSI("RSI (14)"),
    MACD("MACD"),
    ATR("ATR (14)")
}

data class ChartOverlaySettings(
    val showEma9: Boolean = true,
    val showEma21: Boolean = true,
    val showEma50: Boolean = false,
    val showBollinger: Boolean = true,
    val showSupportResistance: Boolean = true,
    val subPane: ChartSubPane = ChartSubPane.RSI
)

data class AccountMetrics(
    val environmentMode: EnvironmentMode = EnvironmentMode.DEMO,
    val accountType: ExnessAccountType = ExnessAccountType.RAW_SPREAD,
    val balanceUsd: Double = 10_000.0,
    val unrealizedPnlUsd: Double = 0.0,
    val equityUsd: Double = 10_000.0,
    val usedMarginUsd: Double = 0.0,
    val freeMarginUsd: Double = 10_000.0,
    val marginLevelPct: Double = 0.0,
    val realizedPnlUsd: Double = 0.0,
    val winRatePct: Double = 0.0,
    val profitFactor: Double = 0.0,
    val leverage: Long = 100L
)

data class MainDashboardUiState(
    val selectedInstrument: TradingInstrument = InstrumentCatalog.defaults.first(),
    val selectedTimeframe: Timeframe = Timeframe.H1,
    val marketState: MarketLoadState = MarketLoadState.Loading,
    val watchlistQuotes: Map<String, MarketQuote> = emptyMap(),
    val chartOverlays: ChartOverlaySettings = ChartOverlaySettings(),
    val preferences: UserPreferences = UserPreferences(),
    val watchlist: List<WatchlistItem> = emptyList(),
    val demoPositions: List<DemoPosition> = emptyList(),
    val journalEntries: List<JournalEntry> = emptyList(),
    val alerts: List<PriceAlert> = emptyList(),
    val signals: List<AiSignalRecord> = emptyList(),
    val calendarState: CalendarLoadState = CalendarLoadState.Loading,
    val backtestConfig: BacktestConfig = BacktestConfig(),
    val backtestResult: BacktestResult? = null,
    val notifications: List<AndraxNotification> = emptyList(),
    val firestoreError: String? = null,
    val statusBanner: String? = null,
    val exnessDemoServer: String = "",
    val exnessDemoTokenConfigured: Boolean = false
)

data class AiEngineUiState(
    val signalState: AiSignalState = AiSignalState.Idle,
    val chatMessages: List<ChatMessage> = emptyList(),
    val streamingReply: String? = null,
    val isChatLoading: Boolean = false,
    val chatError: String? = null
)
