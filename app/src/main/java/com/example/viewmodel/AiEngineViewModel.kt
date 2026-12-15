package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AndraxFirestoreRepository
import com.example.data.firebase.GeminiAiRepository
import com.example.domain.model.AiSignalRecord
import com.example.domain.model.ChatMessage
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.MarketBundle
import com.example.domain.model.TechnicalSnapshot
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

class AiEngineViewModel(
    private val aiRepo: GeminiAiRepository,
    private val firestoreRepo: AndraxFirestoreRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiEngineUiState())
    val uiState: StateFlow<AiEngineUiState> = _uiState.asStateFlow()

    private val chatHistory = mutableListOf<Content>()

    fun analyzeMarket(
        bundle: MarketBundle,
        snapshot: TechnicalSnapshot,
        environmentMode: EnvironmentMode,
        onSignalSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(signalState = AiSignalState.Analyzing) }
            try {
                val analysis = aiRepo.generateExplainableSignal(bundle, snapshot, environmentMode)
                _uiState.update { it.copy(signalState = AiSignalState.Ready(analysis)) }

                val summary = "RSI ${String.format(Locale.US, "%.1f", snapshot.rsi14)} | " +
                    "MACD ${String.format(Locale.US, "%.5f", snapshot.macdHistogram)} | " +
                    "ATR ${String.format(Locale.US, "%.${bundle.instrument.priceDecimals}f", snapshot.atr14)}"

                val record = AiSignalRecord(
                    userId = currentUserId,
                    symbol = analysis.symbol,
                    timeframe = analysis.timeframe,
                    action = analysis.action,
                    confidence = analysis.confidence.toLong(),
                    marketCondition = analysis.marketCondition,
                    entryReferencePrice = bundle.quote.mid,
                    suggestedStopLoss = analysis.suggestedStopLoss,
                    suggestedTakeProfit = analysis.suggestedTakeProfit,
                    rationale = analysis.trendSummary + " " + analysis.indicatorConfluence.joinToString(" • "),
                    indicatorsSummary = summary,
                    outcome = "PENDING"
                )
                firestoreRepo.saveAiSignal(record)
                onSignalSaved("AI Signal: ${analysis.action} ${analysis.symbol} (${analysis.confidence}%)")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI signal generation timed out", e)
                _uiState.update {
                    it.copy(signalState = AiSignalState.Error("AI analysis timed out. Please retry."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI signal generation failed", e)
                _uiState.update {
                    it.copy(
                        signalState = AiSignalState.Error(
                            e.localizedMessage ?: "AI engine request failed."
                        )
                    )
                }
            }
        }
    }

    fun sendChatMessage(
        question: String,
        bundle: MarketBundle,
        snapshot: TechnicalSnapshot
    ) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _uiState.value.isChatLoading) return

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = trimmed
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    chatMessages = it.chatMessages + userMsg,
                    streamingReply = "",
                    isChatLoading = true,
                    chatError = null
                )
            }
            try {
                val reply = aiRepo.streamAnalystReply(
                    history = chatHistory.toList(),
                    userQuestion = trimmed,
                    bundle = bundle,
                    snapshot = snapshot
                ) { partial ->
                    _uiState.update { it.copy(streamingReply = partial) }
                }

                if (reply.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(reply) })
                    val modelMsg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = reply
                    )
                    _uiState.update {
                        it.copy(
                            chatMessages = it.chatMessages + modelMsg,
                            streamingReply = null,
                            isChatLoading = false
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            streamingReply = null,
                            isChatLoading = false,
                            chatError = "AI returned an empty response."
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _uiState.update {
                    it.copy(
                        streamingReply = null,
                        isChatLoading = false,
                        chatError = "AI chat timed out. Please retry."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _uiState.update {
                    it.copy(
                        streamingReply = null,
                        isChatLoading = false,
                        chatError = e.localizedMessage ?: "AI analyst chat failed."
                    )
                }
            }
        }
    }

    fun clearChat() {
        chatHistory.clear()
        _uiState.update { it.copy(chatMessages = emptyList(), streamingReply = null, chatError = null) }
    }

    companion object {
        private const val TAG = "AiEngineVM"
    }
}
