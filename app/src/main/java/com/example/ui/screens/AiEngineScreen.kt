package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AiSignalRecord
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.ExplainableAiAnalysis
import com.example.ui.theme.AmberDeepSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BearishDeepSurface
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmeraldMutedSurface
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InfoCyan
import com.example.ui.theme.LuminousEmerald
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.AiEngineUiState
import com.example.viewmodel.AiSignalState
import com.example.viewmodel.MainDashboardUiState
import com.example.viewmodel.MarketLoadState
import java.util.Locale

@Composable
fun AiEngineScreen(
    mainState: MainDashboardUiState,
    aiState: AiEngineUiState,
    onRunAnalysis: () -> Unit,
    onSendChat: (String) -> Unit,
    onClearChat: () -> Unit,
    onUpdateSignalOutcome: (String, String) -> Unit
) {
    val marketReady = mainState.marketState as? MarketLoadState.Ready
    var chatInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Educational Disclaimer & Run AI Card
        Card(
            colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
            border = BorderStroke(1.dp, HairlineBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "ANDRAX AI INTELLIGENCE",
                            style = MaterialTheme.typography.titleLarge,
                            color = MetallicSilver
                        )
                        Text(
                            "${mainState.selectedInstrument.symbol} • ${mainState.selectedTimeframe.label} • ${EnvironmentMode.fromRaw(mainState.preferences.environmentMode).name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LuminousEmerald
                        )
                    }
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = "Gemini AI Engine",
                        tint = LuminousEmerald,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    stringResource(R.string.educational_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = BrushedSilver
                )

                Button(
                    onClick = onRunAnalysis,
                    enabled = marketReady != null && aiState.signalState !is AiSignalState.Analyzing,
                    colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("run_ai_analysis_button")
                ) {
                    if (aiState.signalState is AiSignalState.Analyzing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ObsidianBlack, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Synthesizing Indicators & Market Regime...")
                    } else {
                        Text("Generate Explainable AI Signal", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // AI Signal Output
        when (val sig = aiState.signalState) {
            is AiSignalState.Idle -> {
                Surface(
                    color = DeepCarbon,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Tap 'Generate Explainable AI Signal' to evaluate live EMA, SMA, RSI, MACD, Bollinger Bands, ATR, support/resistance, and candlestick patterns.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrushedSilver,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is AiSignalState.Analyzing -> Unit
            is AiSignalState.Error -> {
                Surface(
                    color = BearishDeepSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BearishCrimson),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = sig.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BearishCrimson,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            is AiSignalState.Ready -> {
                ExplainableSignalCard(
                    analysis = sig.analysis,
                    priceDecimals = mainState.selectedInstrument.priceDecimals
                )
            }
        }

        // Interactive AI Analyst Chat
        Card(
            colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
            border = BorderStroke(1.dp, HairlineBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("AI MARKET ANALYST CHAT", style = MaterialTheme.typography.labelMedium, color = BrushedSilver)
                    IconButton(onClick = onClearChat, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear AI Chat", tint = BrushedSilver)
                    }
                }

                if (aiState.chatMessages.isEmpty() && aiState.streamingReply == null) {
                    Text(
                        "Ask about ${mainState.selectedInstrument.symbol} volatility, support/resistance, invalidation risk, or multi-timeframe alignment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrushedSilver
                    )
                }

                aiState.chatMessages.forEach { msg ->
                    Surface(
                        color = if (msg.isUser) EmeraldMutedSurface else DeepCarbon,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (msg.isUser) LuminousEmerald.copy(alpha = 0.4f) else HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (msg.isUser) "YOU" else "ANDRAX AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.isUser) LuminousEmerald else InfoCyan
                            )
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = MetallicSilver)
                        }
                    }
                }

                aiState.streamingReply?.let { partial ->
                    Surface(
                        color = DeepCarbon,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, InfoCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("ANDRAX AI (STREAMING...)", style = MaterialTheme.typography.labelSmall, color = InfoCyan)
                            Text(partial.ifBlank { "Thinking..." }, style = MaterialTheme.typography.bodyMedium, color = MetallicSilver)
                        }
                    }
                }

                aiState.chatError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = BearishCrimson)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = chatInput,
                        onValueChange = { chatInput = it },
                        placeholder = { Text("Ask AI Analyst...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_chat_input")
                    )
                    IconButton(
                        onClick = {
                            onSendChat(chatInput)
                            chatInput = ""
                        },
                        enabled = marketReady != null && !aiState.isChatLoading && chatInput.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_chat_send_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send Question to AI",
                            tint = LuminousEmerald
                        )
                    }
                }
            }
        }

        // Historical Signal Performance Ledger
        SignalHistoryCard(
            signals = mainState.signals,
            onUpdateOutcome = onUpdateSignalOutcome
        )
    }
}

@Composable
private fun ExplainableSignalCard(
    analysis: ExplainableAiAnalysis,
    priceDecimals: Int
) {
    fun fmt(v: Double) = String.format(Locale.US, "%.${priceDecimals}f", v)
    val (actionBg, actionFg) = when (analysis.action) {
        "BUY" -> EmeraldMutedSurface to LuminousEmerald
        "SELL" -> BearishDeepSurface to BearishCrimson
        else -> AmberDeepSurface to AmberWarning
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
        border = BorderStroke(1.dp, actionFg.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = actionBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, actionFg)
                ) {
                    Text(
                        text = "${analysis.action} • ${analysis.symbol} (${analysis.timeframe})",
                        style = MaterialTheme.typography.titleMedium,
                        color = actionFg,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text(
                    "Confidence ${analysis.confidence}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MetallicSilver
                )
            }

            LinearProgressIndicator(
                progress = { (analysis.confidence / 100f).coerceIn(0f, 1f) },
                color = actionFg,
                trackColor = DeepCarbon,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )

            Text("Regime: ${analysis.marketCondition}", style = MaterialTheme.typography.labelMedium, color = InfoCyan)
            Text(analysis.trendSummary, style = MaterialTheme.typography.bodyMedium, color = MetallicSilver)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Educational Stop Loss", style = MaterialTheme.typography.labelSmall, color = BearishCrimson)
                    Text(fmt(analysis.suggestedStopLoss), style = MaterialTheme.typography.labelLarge, color = MetallicSilver)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Educational Take Profit", style = MaterialTheme.typography.labelSmall, color = LuminousEmerald)
                    Text(fmt(analysis.suggestedTakeProfit), style = MaterialTheme.typography.labelLarge, color = MetallicSilver)
                }
            }

            if (analysis.indicatorConfluence.isNotEmpty()) {
                HorizontalDivider(color = HairlineBorder)
                Text("INDICATOR CONFLUENCE", style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
                analysis.indicatorConfluence.forEach { bullet ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LuminousEmerald, modifier = Modifier.size(15.dp))
                        Text(bullet, style = MaterialTheme.typography.bodySmall, color = MetallicSilver)
                    }
                }
            }

            if (analysis.riskFactors.isNotEmpty()) {
                Text("KEY RISK FACTORS", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                analysis.riskFactors.forEach { risk ->
                    Text("• $risk", style = MaterialTheme.typography.bodySmall, color = BrushedSilver)
                }
            }

            Text(analysis.educationalNote, style = MaterialTheme.typography.bodySmall, color = BrushedSilver)
        }
    }
}

@Composable
private fun SignalHistoryCard(
    signals: List<AiSignalRecord>,
    onUpdateOutcome: (String, String) -> Unit
) {
    val resolved = signals.filter { it.outcome == "HIT_TP" || it.outcome == "HIT_SL" }
    val hits = resolved.count { it.outcome == "HIT_TP" }
    val accuracyPct = if (resolved.isNotEmpty()) (hits * 100.0 / resolved.size) else null

    Card(
        colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
        border = BorderStroke(1.dp, HairlineBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("HISTORICAL SIGNAL PERFORMANCE", style = MaterialTheme.typography.labelMedium, color = BrushedSilver)
                Text(
                    text = if (accuracyPct != null) String.format(Locale.US, "Win Rate: %.1f%% (%d/%d)", accuracyPct, hits, resolved.size)
                    else "${signals.size} Signals Logged",
                    style = MaterialTheme.typography.labelMedium,
                    color = LuminousEmerald
                )
            }

            if (signals.isEmpty()) {
                Text(
                    "Generated AI signals are automatically archived here to audit directional accuracy over time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrushedSilver
                )
            } else {
                signals.take(15).forEach { sig ->
                    Surface(
                        color = DeepCarbon,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${sig.action} ${sig.symbol} (${sig.timeframe}) • ${sig.confidence}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = when (sig.action) {
                                        "BUY" -> LuminousEmerald
                                        "SELL" -> BearishCrimson
                                        else -> AmberWarning
                                    }
                                )
                                Text(sig.outcome, style = MaterialTheme.typography.labelSmall, color = InfoCyan)
                            }
                            Text(sig.indicatorsSummary, style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
                            Text(sig.rationale, style = MaterialTheme.typography.bodySmall, color = MetallicSilver, maxLines = 3)
                            if (sig.outcome == "PENDING" && sig.id.isNotBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { onUpdateOutcome(sig.id, "HIT_TP") }) {
                                        Text("Mark Hit TP", color = LuminousEmerald)
                                    }
                                    TextButton(onClick = { onUpdateOutcome(sig.id, "HIT_SL") }) {
                                        Text("Mark Hit SL", color = BearishCrimson)
                                    }
                                    TextButton(onClick = { onUpdateOutcome(sig.id, "INVALIDATED") }) {
                                        Text("Invalidate", color = BrushedSilver)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
