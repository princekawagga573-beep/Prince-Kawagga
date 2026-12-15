package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class EnvironmentMode(val label: String) {
    DEMO("DEMO"),
    REAL_READ_ONLY("REAL_READ_ONLY");

    companion object {
        fun fromRaw(raw: String): EnvironmentMode =
            entries.firstOrNull { it.name == raw } ?: DEMO
    }
}

enum class ExnessAccountType(val label: String) {
    RAW_SPREAD("Exness Raw Spread"),
    STANDARD("Exness Standard");

    companion object {
        fun fromRaw(raw: String): ExnessAccountType =
            entries.firstOrNull { it.name == raw } ?: RAW_SPREAD
    }
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "settings",
    val userId: String = "",
    val environmentMode: String = EnvironmentMode.DEMO.name,
    val demoBalanceUsd: Double = 10_000.0,
    val demoLeverage: Long = 100L,
    val exnessAccountType: String = ExnessAccountType.RAW_SPREAD.name,
    val maxDailyLossPct: Double = 5.0,
    val maxRiskPerTradePct: Double = 1.5,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val displayName: String = "",
    val assetClass: String = AssetClass.FOREX.name,
    val pinned: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DemoPosition(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val side: String = "BUY",
    val status: String = "OPEN",
    val lotSize: Double = 0.1,
    val entryPrice: Double = 0.0,
    val exitPrice: Double? = null,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val spreadCostUsd: Double = 0.0,
    val commissionUsd: Double = 0.0,
    val realizedPnlUsd: Double = 0.0,
    val accountType: String = ExnessAccountType.RAW_SPREAD.name,
    val environmentTag: String = "DEMO",
    val closeReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val closedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiSignalRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val timeframe: String = "1h",
    val action: String = "HOLD",
    val confidence: Long = 50L,
    val marketCondition: String = "NEUTRAL",
    val entryReferencePrice: Double = 0.0,
    val suggestedStopLoss: Double = 0.0,
    val suggestedTakeProfit: Double = 0.0,
    val rationale: String = "",
    val indicatorsSummary: String = "",
    val outcome: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val direction: String = "OBSERVATION",
    val setupTag: String = "",
    val notes: String = "",
    val emotion: String = "DISCIPLINED",
    val disciplineScore: Long = 8L,
    val pnlUsd: Double? = null,
    val environmentTag: String = "DEMO",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PriceAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val condition: String = "PRICE_ABOVE",
    val threshold: Double = 0.0,
    val active: Boolean = true,
    val triggered: Boolean = false,
    val lastMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ExplainableAiAnalysis(
    val symbol: String,
    val timeframe: String,
    val action: String,
    val confidence: Int,
    val marketCondition: String,
    val trendSummary: String,
    val indicatorConfluence: List<String>,
    val suggestedStopLoss: Double,
    val suggestedTakeProfit: Double,
    val riskFactors: List<String>,
    val educationalNote: String
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AndraxNotification(
    val id: String,
    val title: String,
    val body: String,
    val symbol: String,
    val category: String,
    val timestampMs: Long = System.currentTimeMillis()
)
