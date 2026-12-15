package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.InstrumentCatalog
import com.example.domain.model.MarketCondition
import com.example.domain.model.PatternBias
import com.example.domain.model.TechnicalSnapshot
import com.example.domain.model.Timeframe
import com.example.domain.model.TradingInstrument
import com.example.ui.components.IndicatorSubPaneChart
import com.example.ui.components.InteractiveCandlestickChart
import com.example.ui.components.RealReadOnlyWarningCard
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
import com.example.viewmodel.ChartOverlaySettings
import com.example.viewmodel.ChartSubPane
import com.example.viewmodel.MainDashboardUiState
import com.example.viewmodel.MarketLoadState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TerminalScreen(
    state: MainDashboardUiState,
    onSelectInstrument: (TradingInstrument) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onUpdateOverlays: ((ChartOverlaySettings) -> ChartOverlaySettings) -> Unit,
    onRetryFeed: () -> Unit,
    onNavigateToAi: () -> Unit,
    onNavigateToSimulator: () -> Unit,
    onSwitchToDemo: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WatchlistSidebar(
                    state = state,
                    onSelectInstrument = onSelectInstrument,
                    modifier = Modifier
                        .width(260.dp)
                        .fillMaxHeight()
                )
                TerminalWorkspaceContent(
                    state = state,
                    showCompactWatchlist = false,
                    onSelectInstrument = onSelectInstrument,
                    onSelectTimeframe = onSelectTimeframe,
                    onUpdateOverlays = onUpdateOverlays,
                    onRetryFeed = onRetryFeed,
                    onNavigateToAi = onNavigateToAi,
                    onNavigateToSimulator = onNavigateToSimulator,
                    onSwitchToDemo = onSwitchToDemo,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            TerminalWorkspaceContent(
                state = state,
                showCompactWatchlist = true,
                onSelectInstrument = onSelectInstrument,
                onSelectTimeframe = onSelectTimeframe,
                onUpdateOverlays = onUpdateOverlays,
                onRetryFeed = onRetryFeed,
                onNavigateToAi = onNavigateToAi,
                onNavigateToSimulator = onNavigateToSimulator,
                onSwitchToDemo = onSwitchToDemo,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
            )
        }
    }
}

@Composable
private fun WatchlistSidebar(
    state: MainDashboardUiState,
    onSelectInstrument: (TradingInstrument) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = GraphiteSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "MARKET WATCHLIST",
                style = MaterialTheme.typography.labelMedium,
                color = BrushedSilver,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(InstrumentCatalog.defaults, key = { it.id }) { inst ->
                    val quote = state.watchlistQuotes[inst.symbol]
                    val isSelected = inst.symbol == state.selectedInstrument.symbol
                    Surface(
                        color = if (isSelected) EmeraldMutedSurface else DeepCarbon,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) LuminousEmerald else HairlineBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectInstrument(inst) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(inst.symbol, style = MaterialTheme.typography.titleSmall, color = MetallicSilver)
                                Text(inst.assetClass.label, style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
                            }
                            if (quote != null) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = String.format(Locale.US, "%.${inst.priceDecimals}f", quote.mid),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MetallicSilver
                                    )
                                    val pos = quote.change24hPct >= 0.0
                                    Text(
                                        text = String.format(Locale.US, "%+.2f%%", quote.change24hPct),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (pos) LuminousEmerald else BearishCrimson
                                    )
                                }
                            } else {
                                Text("Live...", style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalWorkspaceContent(
    state: MainDashboardUiState,
    showCompactWatchlist: Boolean,
    onSelectInstrument: (TradingInstrument) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onUpdateOverlays: ((ChartOverlaySettings) -> ChartOverlaySettings) -> Unit,
    onRetryFeed: () -> Unit,
    onNavigateToAi: () -> Unit,
    onNavigateToSimulator: () -> Unit,
    onSwitchToDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var visibleCandles by remember { mutableIntStateOf(60) }
    val env = EnvironmentMode.fromRaw(state.preferences.environmentMode)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (env == EnvironmentMode.REAL_READ_ONLY) {
            RealReadOnlyWarningCard(onSwitchToDemo = onSwitchToDemo)
        }

        if (showCompactWatchlist) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(InstrumentCatalog.defaults, key = { it.id }) { inst ->
                    val quote = state.watchlistQuotes[inst.symbol]
                    val selected = inst.symbol == state.selectedInstrument.symbol
                    Surface(
                        color = if (selected) EmeraldMutedSurface else GraphiteSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selected) LuminousEmerald else HairlineBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectInstrument(inst) }
                            .testTag("watchlist_chip_${inst.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(inst.symbol, style = MaterialTheme.typography.titleSmall, color = MetallicSilver)
                            if (quote != null) {
                                val pos = quote.change24hPct >= 0
                                Text(
                                    text = "${String.format(Locale.US, "%.${inst.priceDecimals}f", quote.mid)}  ${String.format(Locale.US, "%+.2f%%", quote.change24hPct)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pos) LuminousEmerald else BearishCrimson
                                )
                            } else {
                                Text(inst.assetClass.label, style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
                            }
                        }
                    }
                }
            }
        }

        when (val market = state.marketState) {
            is MarketLoadState.Loading -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = LuminousEmerald)
                        Text(
                            "Streaming real market candles for ${state.selectedInstrument.symbol}...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrushedSilver
                        )
                    }
                }
            }

            is MarketLoadState.Error -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BearishDeepSurface),
                    border = BorderStroke(1.dp, BearishCrimson),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Live Market Feed Unavailable", style = MaterialTheme.typography.titleMedium, color = BearishCrimson)
                        Text(
                            "${market.message}\nANDRAX never fabricates fallback prices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MetallicSilver
                        )
                        Button(
                            onClick = onRetryFeed,
                            colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack),
                            modifier = Modifier.testTag("retry_feed_button")
                        ) {
                            Text(stringResource(R.string.retry_live_feed))
                        }
                    }
                }
            }

            is MarketLoadState.Ready -> {
                val bundle = market.bundle
                val snap = market.technical
                val quote = bundle.quote
                val inst = bundle.instrument
                val dec = inst.priceDecimals
                fun fmt(v: Double) = String.format(Locale.US, "%.${dec}f", v)

                // Live Quote Header Card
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
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(inst.symbol, style = MaterialTheme.typography.headlineSmall, color = MetallicSilver)
                                    MarketConditionBadge(snap.marketCondition)
                                }
                                Text(
                                    "${inst.displayName} • ${bundle.sourceLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrushedSilver
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = fmt(quote.mid),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MetallicSilver
                                )
                                val isUp = quote.change24hPct >= 0.0
                                Text(
                                    text = String.format(Locale.US, "%+.2f%%", quote.change24hPct),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isUp) LuminousEmerald else BearishCrimson
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            QuotePill("BID", fmt(quote.bid), BearishCrimson)
                            QuotePill("ASK", fmt(quote.ask), LuminousEmerald)
                            QuotePill("SPREAD", String.format(Locale.US, "%.1f pips", quote.spreadPips), MetallicSilver)
                            QuotePill(
                                "UPDATED",
                                SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(quote.updatedAtEpochMs)),
                                BrushedSilver
                            )
                        }
                    }
                }

                // Timeframe & Zoom Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Timeframe.entries.forEach { tf ->
                            FilterChip(
                                selected = state.selectedTimeframe == tf,
                                onClick = { onSelectTimeframe(tf) },
                                label = { Text(tf.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldMutedSurface,
                                    selectedLabelColor = LuminousEmerald
                                ),
                                modifier = Modifier.testTag("timeframe_${tf.code}")
                            )
                        }
                    }
                    Row {
                        IconButton(
                            onClick = { visibleCandles = (visibleCandles - 15).coerceAtLeast(25) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom In Chart", tint = MetallicSilver)
                        }
                        IconButton(
                            onClick = { visibleCandles = (visibleCandles + 15).coerceAtMost(bundle.candles.size) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom Out Chart", tint = MetallicSilver)
                        }
                    }
                }

                // Interactive Candlestick Chart
                val openForSymbol = state.demoPositions.filter {
                    it.status == "OPEN" && it.symbol == inst.symbol
                }
                InteractiveCandlestickChart(
                    candles = bundle.candles,
                    snapshot = snap,
                    overlays = state.chartOverlays,
                    openPositions = openForSymbol,
                    priceDecimals = dec,
                    visibleCount = visibleCandles
                )

                // Overlay & Sub-pane Switcher
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        OverlayChip("EMA 9", state.chartOverlays.showEma9) {
                            onUpdateOverlays { it.copy(showEma9 = !it.showEma9) }
                        }
                    }
                    item {
                        OverlayChip("EMA 21", state.chartOverlays.showEma21) {
                            onUpdateOverlays { it.copy(showEma21 = !it.showEma21) }
                        }
                    }
                    item {
                        OverlayChip("EMA 50", state.chartOverlays.showEma50) {
                            onUpdateOverlays { it.copy(showEma50 = !it.showEma50) }
                        }
                    }
                    item {
                        OverlayChip("Bollinger", state.chartOverlays.showBollinger) {
                            onUpdateOverlays { it.copy(showBollinger = !it.showBollinger) }
                        }
                    }
                    item {
                        OverlayChip("S/R Levels", state.chartOverlays.showSupportResistance) {
                            onUpdateOverlays { it.copy(showSupportResistance = !it.showSupportResistance) }
                        }
                    }
                    items(ChartSubPane.entries) { pane ->
                        FilterChip(
                            selected = state.chartOverlays.subPane == pane,
                            onClick = { onUpdateOverlays { it.copy(subPane = pane) } },
                            label = { Text(pane.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElevatedSlate,
                                selectedLabelColor = InfoCyan
                            )
                        )
                    }
                }

                IndicatorSubPaneChart(
                    snapshot = snap,
                    subPane = state.chartOverlays.subPane,
                    visibleCount = visibleCandles
                )

                // Quick Actions Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onNavigateToAi,
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("terminal_ai_cta")
                    ) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AI Analysis", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onNavigateToSimulator,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MetallicSilver.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("terminal_sim_cta")
                    ) {
                        Text(
                            if (env == EnvironmentMode.DEMO) "Simulate Trade" else "Backtest & Calc",
                            color = MetallicSilver
                        )
                    }
                }

                // Technical Matrix Card
                TechnicalMatrixCard(snapshot = snap, priceDecimals = dec)
            }
        }
    }
}

@Composable
private fun QuotePill(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
        Text(value, style = MaterialTheme.typography.labelMedium, color = valueColor)
    }
}

@Composable
private fun OverlayChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = EmeraldMutedSurface,
            selectedLabelColor = LuminousEmerald
        )
    )
}

@Composable
fun MarketConditionBadge(condition: MarketCondition) {
    val (bg, fg, label) = when (condition) {
        MarketCondition.BULLISH -> Triple(EmeraldMutedSurface, LuminousEmerald, "BULLISH")
        MarketCondition.BEARISH -> Triple(BearishDeepSurface, BearishCrimson, "BEARISH")
        MarketCondition.VOLATILE -> Triple(com.example.ui.theme.AmberDeepSurface, AmberWarning, "VOLATILE")
        MarketCondition.NEUTRAL -> Triple(ElevatedSlate, MetallicSilver, "NEUTRAL")
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.6f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun TechnicalMatrixCard(
    snapshot: TechnicalSnapshot,
    priceDecimals: Int
) {
    fun fmt(v: Double) = String.format(Locale.US, "%.${priceDecimals}f", v)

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
                Text("QUANTITATIVE INDICATORS", style = MaterialTheme.typography.labelMedium, color = BrushedSilver)
                Text(
                    "Score: ${snapshot.trendScore}/100",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (snapshot.trendScore >= 0) LuminousEmerald else BearishCrimson
                )
            }
            Text(snapshot.multiTimeframeBias, style = MaterialTheme.typography.bodySmall, color = InfoCyan)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCell("EMA 9 / 21", "${fmt(snapshot.ema9)} / ${fmt(snapshot.ema21)}")
                MetricCell("SMA 20 / 50", "${fmt(snapshot.sma20)} / ${fmt(snapshot.sma50)}")
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCell("RSI (14)", String.format(Locale.US, "%.2f", snapshot.rsi14))
                MetricCell("ATR (14) / BB%", "${fmt(snapshot.atr14)} / ${String.format(Locale.US, "%.2f%%", snapshot.bbBandwidthPct)}")
            }

            if (snapshot.supportLevels.isNotEmpty() || snapshot.resistanceLevels.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Supports", style = MaterialTheme.typography.labelSmall, color = LuminousEmerald)
                        Text(
                            snapshot.supportLevels.joinToString(" • ") { fmt(it) }.ifBlank { "—" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MetallicSilver
                        )
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text("Resistances", style = MaterialTheme.typography.labelSmall, color = BearishCrimson)
                        Text(
                            snapshot.resistanceLevels.joinToString(" • ") { fmt(it) }.ifBlank { "—" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MetallicSilver
                        )
                    }
                }
            }

            if (snapshot.patterns.isNotEmpty()) {
                Text("DETECTED CANDLESTICK PATTERNS", style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
                snapshot.patterns.forEach { p ->
                    val icon = if (p.bias == PatternBias.BULLISH) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown
                    val color = when (p.bias) {
                        PatternBias.BULLISH -> LuminousEmerald
                        PatternBias.BEARISH -> BearishCrimson
                        PatternBias.NEUTRAL -> AmberWarning
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(icon, contentDescription = p.name, tint = color, modifier = Modifier.size(16.dp))
                        Text("${p.name}: ", style = MaterialTheme.typography.labelMedium, color = color)
                        Text(p.description, style = MaterialTheme.typography.bodySmall, color = BrushedSilver)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCell(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MetallicSilver)
    }
}
