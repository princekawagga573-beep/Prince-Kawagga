package com.example.data.firebase

import android.util.Log
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.ExplainableAiAnalysis
import com.example.domain.model.MarketBundle
import com.example.domain.model.TechnicalSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

class GeminiAiRepository {

    private val signalSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = listOf("BUY", "SELL", "HOLD"),
                description = "Educational directional bias based strictly on supplied technical data"
            ),
            "confidence" to Schema.integer(description = "Confidence score from 0 to 100"),
            "marketCondition" to Schema.enumeration(
                values = listOf("BULLISH", "BEARISH", "NEUTRAL", "VOLATILE"),
                description = "Overall regime classification"
            ),
            "trendSummary" to Schema.string(description = "2-3 sentence institutional trend and momentum explanation"),
            "indicatorConfluence" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concise bullets explaining EMA, SMA, RSI, MACD, Bollinger Bands, ATR, and candlestick patterns"
            ),
            "suggestedStopLoss" to Schema.double(description = "Educational invalidation price level based on ATR and S/R"),
            "suggestedTakeProfit" to Schema.double(description = "Educational target price level"),
            "riskFactors" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 concrete risk or invalidation factors"
            ),
            "educationalNote" to Schema.string(description = "Educational risk disclaimer reminding user this is not financial advice")
        )
    )

    private val systemPrompt = content {
        text(
            "You are ANDRAX Quantitative AI, an institutional market analysis engine. " +
                "Analyze ONLY the real market prices, OHLCV candles, and technical indicators provided in the prompt. " +
                "Never invent prices, news, or guaranteed profits. Every signal is strictly educational and analytical, not financial advice."
        )
    }

    private fun signalGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = signalSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun chatGenerationConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySignalModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = signalGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackSignalModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = signalGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = chatGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = chatGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateExplainableSignal(
        bundle: MarketBundle,
        snapshot: TechnicalSnapshot,
        environmentMode: EnvironmentMode
    ): ExplainableAiAnalysis {
        val decimals = bundle.instrument.priceDecimals
        fun fmt(v: Double) = String.format(Locale.US, "%.${decimals}f", v)

        val recentCandlesText = bundle.candles.takeLast(8).joinToString("\n") { c ->
            "O:${fmt(c.open)} H:${fmt(c.high)} L:${fmt(c.low)} C:${fmt(c.close)}"
        }
        val patternsText = if (snapshot.patterns.isEmpty()) "None detected"
        else snapshot.patterns.joinToString("; ") { "${it.name} (${it.bias})" }

        val supportsText = if (snapshot.supportLevels.isEmpty()) "None near spot"
        else snapshot.supportLevels.joinToString(", ") { fmt(it) }

        val resistancesText = if (snapshot.resistanceLevels.isEmpty()) "None near spot"
        else snapshot.resistanceLevels.joinToString(", ") { fmt(it) }

        val prompt = """
            Generate an explainable educational trading analysis for ${bundle.instrument.symbol} (${bundle.instrument.displayName}) on ${bundle.timeframe.label} timeframe.
            Active Environment: ${environmentMode.name}
            Live Data Source: ${bundle.sourceLabel}
            Spot Mid: ${fmt(bundle.quote.mid)} | Bid: ${fmt(bundle.quote.bid)} | Ask: ${fmt(bundle.quote.ask)} | 24h Change: ${String.format(Locale.US, "%.2f", bundle.quote.change24hPct)}%
            
            Computed Technical Indicators:
            - EMA 9: ${fmt(snapshot.ema9)} | EMA 21: ${fmt(snapshot.ema21)} | EMA 50: ${fmt(snapshot.ema50)} | EMA 200: ${fmt(snapshot.ema200)}
            - SMA 20: ${fmt(snapshot.sma20)} | SMA 50: ${fmt(snapshot.sma50)}
            - RSI (14): ${String.format(Locale.US, "%.2f", snapshot.rsi14)}
            - MACD (12,26,9): Line=${String.format(Locale.US, "%.6f", snapshot.macdLine)}, Signal=${String.format(Locale.US, "%.6f", snapshot.macdSignal)}, Hist=${String.format(Locale.US, "%.6f", snapshot.macdHistogram)}
            - Bollinger Bands (20,2): Upper=${fmt(snapshot.bbUpper)}, Mid=${fmt(snapshot.bbMiddle)}, Lower=${fmt(snapshot.bbLower)}, Bandwidth=${String.format(Locale.US, "%.2f", snapshot.bbBandwidthPct)}%
            - ATR (14): ${fmt(snapshot.atr14)}
            - Quantitative Trend Score: ${snapshot.trendScore}/100 (${snapshot.marketCondition})
            - Higher Timeframe Context: ${snapshot.multiTimeframeBias}
            - Support Levels: $supportsText
            - Resistance Levels: $resistancesText
            - Candlestick Patterns: $patternsText
            
            Last 8 Real Candles:
            $recentCandlesText
            
            Provide educational BUY, SELL, or HOLD signal with logical SL/TP levels anchored near ATR (${fmt(snapshot.atr14)}) and S/R levels.
        """.trimIndent()

        val jsonString = runWithFallback(primarySignalModel, fallbackSignalModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty analysis response.")
        }

        val json = JSONObject(jsonString)
        val confluenceArr = json.optJSONArray("indicatorConfluence")
        val confluence = if (confluenceArr != null) {
            (0 until confluenceArr.length()).mapNotNull { idx -> confluenceArr.optString(idx).takeIf { it.isNotBlank() } }
        } else emptyList()

        val risksArr = json.optJSONArray("riskFactors")
        val risks = if (risksArr != null) {
            (0 until risksArr.length()).mapNotNull { idx -> risksArr.optString(idx).takeIf { it.isNotBlank() } }
        } else emptyList()

        return ExplainableAiAnalysis(
            symbol = bundle.instrument.symbol,
            timeframe = bundle.timeframe.code,
            action = json.optString("action", "HOLD").uppercase(Locale.US).let {
                if (it in listOf("BUY", "SELL", "HOLD")) it else "HOLD"
            },
            confidence = json.optInt("confidence", 55).coerceIn(0, 100),
            marketCondition = json.optString("marketCondition", snapshot.marketCondition.name).uppercase(Locale.US).let {
                if (it in listOf("BULLISH", "BEARISH", "NEUTRAL", "VOLATILE")) it else "NEUTRAL"
            },
            trendSummary = json.optString("trendSummary", "Technical regime evaluated across EMA, RSI, MACD, and ATR."),
            indicatorConfluence = confluence,
            suggestedStopLoss = json.optDouble("suggestedStopLoss", (snapshot.currentPrice - snapshot.atr14 * 1.5).coerceAtLeast(0.0))
                .takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
            suggestedTakeProfit = json.optDouble("suggestedTakeProfit", (snapshot.currentPrice + snapshot.atr14 * 2.5).coerceAtLeast(0.0))
                .takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
            riskFactors = risks,
            educationalNote = json.optString(
                "educationalNote",
                "Educational market intelligence only — not financial advice."
            )
        )
    }

    suspend fun streamAnalystReply(
        history: List<Content>,
        userQuestion: String,
        bundle: MarketBundle,
        snapshot: TechnicalSnapshot,
        onChunk: (String) -> Unit
    ): String {
        val decimals = bundle.instrument.priceDecimals
        fun fmt(v: Double) = String.format(Locale.US, "%.${decimals}f", v)

        val contextualQuestion = """
            [LIVE SNAPSHOT: ${bundle.instrument.symbol} (${bundle.timeframe.label}) | Spot=${fmt(bundle.quote.mid)} | RSI=${String.format(Locale.US, "%.1f", snapshot.rsi14)} | EMA9=${fmt(snapshot.ema9)} | EMA21=${fmt(snapshot.ema21)} | MACD Hist=${String.format(Locale.US, "%.5f", snapshot.macdHistogram)} | ATR=${fmt(snapshot.atr14)} | Regime=${snapshot.marketCondition} | HTF=${snapshot.multiTimeframeBias}]
            User Question: $userQuestion
        """.trimIndent()

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextualQuestion).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    companion object {
        private const val TAG = "GeminiAiRepository"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
