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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.engine.PositionCalculator
import com.example.domain.model.BacktestConfig
import com.example.domain.model.DemoPosition
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.ExnessAccountType
import com.example.domain.model.InstrumentCatalog
import com.example.ui.components.EquityCurveChart
import com.example.ui.components.RealReadOnlyWarningCard
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BearishDeepSurface
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.EmeraldMutedSurface
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InfoCyan
import com.example.ui.theme.LuminousEmerald
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.AccountMetrics
import com.example.viewmodel.MainDashboardUiState
import com.example.viewmodel.MarketLoadState
import java.util.Locale

@Composable
fun SimulatorScreen(
    state: MainDashboardUiState,
    metrics: AccountMetrics,
    onSwitchToDemo: () -> Unit,
    onOpenOrder: (side: String, lots: Double, sl: Double?, tp: Double?) -> Unit,
    onModifySlTp: (positionId: String, sl: Double?, tp: Double?) -> Unit,
    onClosePosition: (DemoPosition) -> Unit,
    onRunBacktest: (BacktestConfig) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Order & Positions", "Position Calc", "Backtester")
    val isDemo = metrics.environmentMode == EnvironmentMode.DEMO

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isDemo) {
            RealReadOnlyWarningCard(onSwitchToDemo = onSwitchToDemo)
        }

        // Virtual Account Telemetry Card
        AccountTelemetryCard(metrics = metrics)

        // Sub-navigation Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { idx, title ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(title) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldMutedSurface,
                        selectedLabelColor = LuminousEmerald
                    ),
                    modifier = Modifier.testTag("sim_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> OrderAndPositionsPane(
                state = state,
                metrics = metrics,
                isDemo = isDemo,
                onOpenOrder = onOpenOrder,
                onModifySlTp = onModifySlTp,
                onClosePosition = onClosePosition
            )
            1 -> PositionCalculatorPane(state = state, metrics = metrics)
            2 -> BacktesterPane(state = state, onRunBacktest = onRunBacktest)
        }
    }
}

@Composable
private fun AccountTelemetryCard(metrics: AccountMetrics) {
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
                Text(
                    "${metrics.accountType.label} • 1:${metrics.leverage}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LuminousEmerald
                )
                Text(
                    "Win Rate ${String.format(Locale.US, "%.1f%%", metrics.winRatePct)} | PF ${String.format(Locale.US, "%.2f", metrics.profitFactor)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrushedSilver
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TelemetryItem("Equity", String.format(Locale.US, "$%,.2f", metrics.equityUsd), MetallicSilver)
                TelemetryItem("Balance", String.format(Locale.US, "$%,.2f", metrics.balanceUsd), MetallicSilver)
                TelemetryItem(
                    "Floating P&L",
                    String.format(Locale.US, "%+,.2f", metrics.unrealizedPnlUsd),
                    if (metrics.unrealizedPnlUsd >= 0) LuminousEmerald else BearishCrimson
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TelemetryItem("Used Margin", String.format(Locale.US, "$%,.2f", metrics.usedMarginUsd), BrushedSilver)
                TelemetryItem("Free Margin", String.format(Locale.US, "$%,.2f", metrics.freeMarginUsd), MetallicSilver)
                TelemetryItem(
                    "Realized P&L",
                    String.format(Locale.US, "%+,.2f", metrics.realizedPnlUsd),
                    if (metrics.realizedPnlUsd >= 0) LuminousEmerald else BearishCrimson
                )
            }
        }
    }
}

@Composable
private fun TelemetryItem(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
        Text(value, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun OrderAndPositionsPane(
    state: MainDashboardUiState,
    metrics: AccountMetrics,
    isDemo: Boolean,
    onOpenOrder: (side: String, lots: Double, sl: Double?, tp: Double?) -> Unit,
    onModifySlTp: (positionId: String, sl: Double?, tp: Double?) -> Unit,
    onClosePosition: (DemoPosition) -> Unit
) {
    val marketReady = state.marketState as? MarketLoadState.Ready
    val inst = state.selectedInstrument
    var lotInput by remember { mutableStateOf("0.10") }
    var slInput by remember(inst.symbol) { mutableStateOf("") }
    var tpInput by remember(inst.symbol) { mutableStateOf("") }
    var editingPosition by remember { mutableStateOf<DemoPosition?>(null) }

    // Order Ticket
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
                Text("DEMO ORDER TICKET • ${inst.symbol}", style = MaterialTheme.typography.titleMedium, color = MetallicSilver)
                if (marketReady != null) {
                    Text(
                        "ATR ${String.format(Locale.US, "%.${inst.priceDecimals}f", marketReady.technical.atr14)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InfoCyan
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = lotInput,
                    onValueChange = { lotInput = it },
                    label = { Text("Lots") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("order_lot_input")
                )
                OutlinedTextField(
                    value = slInput,
                    onValueChange = { slInput = it },
                    label = { Text("Stop Loss") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tpInput,
                    onValueChange = { tpInput = it },
                    label = { Text("Take Profit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            val parsedLots = lotInput.toDoubleOrNull()?.coerceIn(0.01, 100.0) ?: 0.10
            if (marketReady != null) {
                val q = marketReady.bundle.quote
                val acct = ExnessAccountType.fromRaw(state.preferences.exnessAccountType)
                val spreadCost = PositionCalculator.calculateSpreadCostUsd(inst, parsedLots, q.spreadPips, q.mid, acct)
                val commCost = PositionCalculator.calculateCommissionUsd(inst, parsedLots, acct)
                val marginReq = PositionCalculator.calculateMarginRequiredUsd(inst, parsedLots, q.mid, metrics.leverage)
                Text(
                    text = String.format(
                        Locale.US,
                        "Est. Margin: $%.2f  |  Spread: $%.2f  |  Commission: $%.2f",
                        marginReq,
                        spreadCost,
                        commCost
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = BrushedSilver
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onOpenOrder("SELL", parsedLots, slInput.toDoubleOrNull(), tpInput.toDoubleOrNull())
                    },
                    enabled = isDemo && marketReady != null,
                    colors = ButtonDefaults.buttonColors(containerColor = BearishCrimson, contentColor = ObsidianBlack),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("demo_sell_button")
                ) {
                    val bidText = marketReady?.let { String.format(Locale.US, "%.${inst.priceDecimals}f", it.bundle.quote.bid) } ?: "--"
                    Text("SELL $bidText", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        onOpenOrder("BUY", parsedLots, slInput.toDoubleOrNull(), tpInput.toDoubleOrNull())
                    },
                    enabled = isDemo && marketReady != null,
                    colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("demo_buy_button")
                ) {
                    val askText = marketReady?.let { String.format(Locale.US, "%.${inst.priceDecimals}f", it.bundle.quote.ask) } ?: "--"
                    Text("BUY $askText", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Open Positions
    val openPositions = state.demoPositions.filter { it.status == "OPEN" }
    val closedPositions = state.demoPositions.filter { it.status == "CLOSED" }

    Text("OPEN DEMO POSITIONS (${openPositions.size})", style = MaterialTheme.typography.labelMedium, color = BrushedSilver)
    if (openPositions.isEmpty()) {
        Surface(
            color = DeepCarbon,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "No open simulated positions. Use the Demo Order Ticket above to simulate an entry.",
                style = MaterialTheme.typography.bodySmall,
                color = BrushedSilver,
                modifier = Modifier.padding(14.dp)
            )
        }
    } else {
        openPositions.forEach { pos ->
            val posInst = InstrumentCatalog.findBySymbol(pos.symbol)
            val quote = state.watchlistQuotes[pos.symbol]
            val floating = if (quote != null) {
                PositionCalculator.calculateFloatingPnlUsd(pos, posInst, quote.bid, quote.ask)
            } else 0.0
            val pnlColor = if (floating >= 0) LuminousEmerald else BearishCrimson

            Surface(
                color = GraphiteSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${pos.side} ${pos.lotSize} ${pos.symbol} @ ${String.format(Locale.US, "%.${posInst.priceDecimals}f", pos.entryPrice)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (pos.side == "BUY") LuminousEmerald else BearishCrimson
                        )
                        Text(
                            String.format(Locale.US, "%+$%.2f", floating),
                            style = MaterialTheme.typography.labelLarge,
                            color = pnlColor
                        )
                    }
                    Text(
                        "SL: ${pos.stopLoss?.let { String.format(Locale.US, "%.${posInst.priceDecimals}f", it) } ?: "None"}  |  TP: ${pos.takeProfit?.let { String.format(Locale.US, "%.${posInst.priceDecimals}f", it) } ?: "None"}  |  Comm: $${String.format(Locale.US, "%.2f", pos.commissionUsd)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrushedSilver
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { editingPosition = pos },
                            enabled = isDemo,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Edit SL/TP", color = MetallicSilver)
                        }
                        Button(
                            onClick = { onClosePosition(pos) },
                            enabled = isDemo,
                            colors = ButtonDefaults.buttonColors(containerColor = BearishDeepSurface, contentColor = BearishCrimson),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Close Position")
                        }
                    }
                }
            }
        }
    }

    // Closed History
    Text("CLOSED TRADE P&L LEDGER (${closedPositions.size})", style = MaterialTheme.typography.labelMedium, color = BrushedSilver)
    closedPositions.take(15).forEach { pos ->
        val posInst = InstrumentCatalog.findBySymbol(pos.symbol)
        val pnlColor = if (pos.realizedPnlUsd >= 0) LuminousEmerald else BearishCrimson
        Surface(
            color = DeepCarbon,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("${pos.side} ${pos.lotSize} ${pos.symbol} (${pos.closeReason ?: "CLOSED"})", style = MaterialTheme.typography.titleSmall, color = MetallicSilver)
                    Text(
                        "In ${String.format(Locale.US, "%.${posInst.priceDecimals}f", pos.entryPrice)} -> Out ${String.format(Locale.US, "%.${posInst.priceDecimals}f", pos.exitPrice ?: pos.entryPrice)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrushedSilver
                    )
                }
                Text(String.format(Locale.US, "%+$%.2f", pos.realizedPnlUsd), style = MaterialTheme.typography.labelLarge, color = pnlColor)
            }
        }
    }

    editingPosition?.let { pos ->
        var newSl by remember(pos.id) { mutableStateOf(pos.stopLoss?.toString() ?: "") }
        var newTp by remember(pos.id) { mutableStateOf(pos.takeProfit?.toString() ?: "") }
        AlertDialog(
            onDismissRequest = { editingPosition = null },
            containerColor = GraphiteSurface,
            title = { Text("Modify SL/TP • ${pos.symbol}", color = MetallicSilver) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newSl,
                        onValueChange = { newSl = it },
                        label = { Text("Stop Loss Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    OutlinedTextField(
                        value = newTp,
                        onValueChange = { newTp = it },
                        label = { Text("Take Profit Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onModifySlTp(pos.id, newSl.toDoubleOrNull(), newTp.toDoubleOrNull())
                    editingPosition = null
                }) {
                    Text("Save", color = LuminousEmerald)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPosition = null }) {
                    Text("Cancel", color = BrushedSilver)
                }
            }
        )
    }
}

@Composable
private fun PositionCalculatorPane(
    state: MainDashboardUiState,
    metrics: AccountMetrics
) {
    val inst = state.selectedInstrument
    val marketReady = state.marketState as? MarketLoadState.Ready
    val liveMid = marketReady?.bundle?.quote?.mid ?: 1.0
    val defaultStop = marketReady?.let { liveMid - it.technical.atr14 * 1.5 } ?: (liveMid * 0.995)

    var riskPctText by remember { mutableStateOf(state.preferences.maxRiskPerTradePct.toString()) }
    var slPriceText by remember(inst.symbol, liveMid) {
        mutableStateOf(String.format(Locale.US, "%.${inst.priceDecimals}f", defaultStop))
    }

    val sizing = PositionCalculator.calculateSizing(
        instrument = inst,
        accountBalanceUsd = metrics.balanceUsd,
        riskPct = riskPctText.toDoubleOrNull() ?: 1.0,
        entryPrice = liveMid,
        stopLossPrice = slPriceText.toDoubleOrNull() ?: defaultStop,
        leverage = metrics.leverage,
        accountType = metrics.accountType,
        liveSpreadPips = marketReady?.bundle?.quote?.spreadPips ?: inst.typicalRawSpreadPips
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
        border = BorderStroke(1.dp, HairlineBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("EXNESS POSITION SIZE CALCULATOR", style = MaterialTheme.typography.titleMedium, color = MetallicSilver)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = riskPctText,
                    onValueChange = { riskPctText = it },
                    label = { Text("Risk % of Balance") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = slPriceText,
                    onValueChange = { slPriceText = it },
                    label = { Text("Stop Loss Price") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = HairlineBorder)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TelemetryItem("Recommended Lots", String.format(Locale.US, "%.2f lots", sizing.recommendedLots), LuminousEmerald)
                TelemetryItem("Risk Amount", String.format(Locale.US, "$%.2f", sizing.riskAmountUsd), MetallicSilver)
                TelemetryItem("SL Distance", String.format(Locale.US, "%.1f pips", sizing.stopDistancePips), InfoCyan)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TelemetryItem("Pip Value / Lot", String.format(Locale.US, "$%.2f", sizing.pipValuePerLotUsd), BrushedSilver)
                TelemetryItem("Margin Req.", String.format(Locale.US, "$%.2f", sizing.marginRequiredUsd), MetallicSilver)
                TelemetryItem("Est. Spread + Comm", String.format(Locale.US, "$%.2f", sizing.estimatedSpreadCostUsd + sizing.estimatedCommissionUsd), BrushedSilver)
            }
        }
    }
}

@Composable
private fun BacktesterPane(
    state: MainDashboardUiState,
    onRunBacktest: (BacktestConfig) -> Unit
) {
    var fastEma by remember { mutableStateOf(state.backtestConfig.fastEmaPeriod.toString()) }
    var slowEma by remember { mutableStateOf(state.backtestConfig.slowEmaPeriod.toString()) }
    var slMult by remember { mutableStateOf(state.backtestConfig.atrSlMultiplier.toString()) }
    var tpMult by remember { mutableStateOf(state.backtestConfig.atrTpMultiplier.toString()) }

    Card(
        colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
        border = BorderStroke(1.dp, HairlineBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "HISTORICAL BACKTESTER • ${state.selectedInstrument.symbol} (${state.selectedTimeframe.label})",
                style = MaterialTheme.typography.titleMedium,
                color = MetallicSilver
            )
            Text(
                "Walk-forward simulation over fetched live historical OHLCV candles with EMA crossover, RSI filter, ATR SL/TP, and Exness Raw spread + commission.",
                style = MaterialTheme.typography.bodySmall,
                color = BrushedSilver
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fastEma,
                    onValueChange = { fastEma = it },
                    label = { Text("Fast EMA") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = slowEma,
                    onValueChange = { slowEma = it },
                    label = { Text("Slow EMA") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = slMult,
                    onValueChange = { slMult = it },
                    label = { Text("ATR SL x") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tpMult,
                    onValueChange = { tpMult = it },
                    label = { Text("ATR TP x") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    onRunBacktest(
                        BacktestConfig(
                            initialBalanceUsd = 10_000.0,
                            fastEmaPeriod = (fastEma.toIntOrNull() ?: 9).coerceIn(3, 50),
                            slowEmaPeriod = (slowEma.toIntOrNull() ?: 21).coerceIn(10, 150),
                            atrSlMultiplier = (slMult.toDoubleOrNull() ?: 1.5).coerceIn(0.5, 5.0),
                            atrTpMultiplier = (tpMult.toDoubleOrNull() ?: 2.5).coerceIn(0.5, 10.0),
                            riskPerTradePct = state.preferences.maxRiskPerTradePct
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("run_backtest_button")
            ) {
                Text("Run Historical Backtest", fontWeight = FontWeight.Bold)
            }
        }
    }

    state.backtestResult?.let { res ->
        Card(
            colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
            border = BorderStroke(1.dp, HairlineBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("BACKTEST PERFORMANCE SUMMARY", style = MaterialTheme.typography.labelMedium, color = BrushedSilver)
                EquityCurveChart(equityCurve = res.equityCurve)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TelemetryItem("Trades", "${res.totalTrades} (${res.winningTrades}W/${res.losingTrades}L)", MetallicSilver)
                    TelemetryItem("Win Rate", String.format(Locale.US, "%.1f%%", res.winRatePct), LuminousEmerald)
                    TelemetryItem("Profit Factor", String.format(Locale.US, "%.2f", res.profitFactor), InfoCyan)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TelemetryItem(
                        "Net Return",
                        String.format(Locale.US, "%+.2f%%", res.totalReturnPct),
                        if (res.totalReturnPct >= 0) LuminousEmerald else BearishCrimson
                    )
                    TelemetryItem("Max Drawdown", String.format(Locale.US, "%.2f%%", res.maxDrawdownPct), BearishCrimson)
                    TelemetryItem("Final Equity", String.format(Locale.US, "$%,.2f", res.finalBalanceUsd), MetallicSilver)
                }
            }
        }
    }
}
