package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.domain.model.Candle
import com.example.domain.model.DemoPosition
import com.example.domain.model.TechnicalSnapshot
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InfoCyan
import com.example.ui.theme.LuminousEmerald
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.MutedPewter
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.ChartOverlaySettings
import com.example.viewmodel.ChartSubPane
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun InteractiveCandlestickChart(
    candles: List<Candle>,
    snapshot: TechnicalSnapshot,
    overlays: ChartOverlaySettings,
    openPositions: List<DemoPosition>,
    priceDecimals: Int,
    visibleCount: Int,
    modifier: Modifier = Modifier
) {
    if (candles.isEmpty()) return

    var panOffsetCandles by remember(candles.size, visibleCount) { mutableFloatStateOf(0f) }
    var inspectedIndex by remember(candles.size) { mutableStateOf<Int?>(null) }

    val count = visibleCount.coerceIn(20, candles.size)
    val maxPan = (candles.size - count).coerceAtLeast(0)
    val startIndex = (candles.size - count - panOffsetCandles.roundToInt()).coerceIn(0, maxPan)
    val endIndex = (startIndex + count).coerceAtMost(candles.size)
    val slice = candles.subList(startIndex, endIndex)

    val inspectedCandle = inspectedIndex?.let { idx -> candles.getOrNull(idx) } ?: candles.last()
    val timeFmt = remember { SimpleDateFormat("MMM dd HH:mm", Locale.US) }
    fun fmt(v: Double) = String.format(Locale.US, "%.${priceDecimals}f", v)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(DeepCarbon)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        // Crosshair OHLCV Readout Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = timeFmt.format(Date(inspectedCandle.timestampEpochSec * 1000L)),
                style = MaterialTheme.typography.labelSmall,
                color = BrushedSilver
            )
            Text(
                text = "O:${fmt(inspectedCandle.open)}  H:${fmt(inspectedCandle.high)}  L:${fmt(inspectedCandle.low)}  C:${fmt(inspectedCandle.close)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (inspectedCandle.close >= inspectedCandle.open) LuminousEmerald else BearishCrimson
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(248.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(candles.size, count) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            val stepWidth = size.width / count.toFloat()
                            if (stepWidth > 0f) {
                                panOffsetCandles = (panOffsetCandles + (dragAmount / stepWidth))
                                    .coerceIn(0f, maxPan.toFloat())
                            }
                        }
                    }
                    .pointerInput(startIndex, count) {
                        detectTapGestures { offset ->
                            val relX = (offset.x / size.width).coerceIn(0f, 0.999f)
                            val localIdx = (relX * slice.size).toInt().coerceIn(0, slice.lastIndex)
                            val globalIdx = startIndex + localIdx
                            inspectedIndex = if (inspectedIndex == globalIdx) null else globalIdx
                        }
                    }
            ) {
                val rightAxisWidth = 68.dp.toPx()
                val plotWidth = (size.width - rightAxisWidth).coerceAtLeast(10f)
                val plotHeight = size.height

                var minPrice = slice.minOf { it.low }
                var maxPrice = slice.maxOf { it.high }

                if (overlays.showBollinger) {
                    for (i in startIndex until endIndex) {
                        snapshot.bbUpperSeries.getOrNull(i)?.let { maxPrice = max(maxPrice, it) }
                        snapshot.bbLowerSeries.getOrNull(i)?.let { minPrice = min(minPrice, it) }
                    }
                }
                val pad = (maxPrice - minPrice).coerceAtLeast(1e-6) * 0.08
                minPrice -= pad
                maxPrice += pad
                val range = (maxPrice - minPrice).coerceAtLeast(1e-6)

                fun priceToY(p: Double): Float {
                    return (plotHeight - ((p - minPrice) / range) * plotHeight).toFloat()
                }

                // Subtle horizontal gridlines
                val gridLines = 4
                for (g in 0..gridLines) {
                    val y = (g / gridLines.toFloat()) * plotHeight
                    drawLine(
                        color = HairlineBorder.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(plotWidth, y),
                        strokeWidth = 1f
                    )
                }

                // Support & Resistance levels
                if (overlays.showSupportResistance) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    snapshot.supportLevels.forEach { lvl ->
                        if (lvl in minPrice..maxPrice) {
                            val y = priceToY(lvl)
                            drawLine(
                                color = LuminousEmerald.copy(alpha = 0.65f),
                                start = Offset(0f, y),
                                end = Offset(plotWidth, y),
                                strokeWidth = 1.4f,
                                pathEffect = dash
                            )
                        }
                    }
                    snapshot.resistanceLevels.forEach { lvl ->
                        if (lvl in minPrice..maxPrice) {
                            val y = priceToY(lvl)
                            drawLine(
                                color = BearishCrimson.copy(alpha = 0.65f),
                                start = Offset(0f, y),
                                end = Offset(plotWidth, y),
                                strokeWidth = 1.4f,
                                pathEffect = dash
                            )
                        }
                    }
                }

                // Open Demo Position lines
                openPositions.forEach { pos ->
                    if (pos.entryPrice in minPrice..maxPrice) {
                        val y = priceToY(pos.entryPrice)
                        drawLine(
                            color = InfoCyan,
                            start = Offset(0f, y),
                            end = Offset(plotWidth, y),
                            strokeWidth = 2f
                        )
                    }
                    pos.stopLoss?.takeIf { it in minPrice..maxPrice }?.let { sl ->
                        drawLine(
                            color = BearishCrimson,
                            start = Offset(0f, priceToY(sl)),
                            end = Offset(plotWidth, priceToY(sl)),
                            strokeWidth = 1.5f
                        )
                    }
                    pos.takeProfit?.takeIf { it in minPrice..maxPrice }?.let { tp ->
                        drawLine(
                            color = LuminousEmerald,
                            start = Offset(0f, priceToY(tp)),
                            end = Offset(plotWidth, priceToY(tp)),
                            strokeWidth = 1.5f
                        )
                    }
                }

                val stepX = plotWidth / slice.size.toFloat()
                val candleWidth = (stepX * 0.64f).coerceIn(2f, 18f)

                // Bollinger Bands Envelope
                if (overlays.showBollinger) {
                    val upperPath = Path()
                    val lowerPath = Path()
                    var upperStarted = false
                    var lowerStarted = false
                    for (localIdx in slice.indices) {
                        val globalIdx = startIndex + localIdx
                        val x = localIdx * stepX + stepX / 2f
                        snapshot.bbUpperSeries.getOrNull(globalIdx)?.let { u ->
                            val y = priceToY(u)
                            if (!upperStarted) {
                                upperPath.moveTo(x, y)
                                upperStarted = true
                            } else upperPath.lineTo(x, y)
                        }
                        snapshot.bbLowerSeries.getOrNull(globalIdx)?.let { l ->
                            val y = priceToY(l)
                            if (!lowerStarted) {
                                lowerPath.moveTo(x, y)
                                lowerStarted = true
                            } else lowerPath.lineTo(x, y)
                        }
                    }
                    drawPath(upperPath, color = MutedPewter.copy(alpha = 0.7f), style = Stroke(width = 1.3f))
                    drawPath(lowerPath, color = MutedPewter.copy(alpha = 0.7f), style = Stroke(width = 1.3f))
                }

                // Candlesticks
                slice.forEachIndexed { localIdx, c ->
                    val centerX = localIdx * stepX + stepX / 2f
                    val isBull = c.close >= c.open
                    val color = if (isBull) LuminousEmerald else BearishCrimson

                    val highY = priceToY(c.high)
                    val lowY = priceToY(c.low)
                    val openY = priceToY(c.open)
                    val closeY = priceToY(c.close)

                    drawLine(
                        color = color,
                        start = Offset(centerX, highY),
                        end = Offset(centerX, lowY),
                        strokeWidth = 1.6f
                    )

                    val bodyTop = min(openY, closeY)
                    val bodyHeight = max(kotlin.math.abs(closeY - openY), 2f)
                    drawRect(
                        color = color,
                        topLeft = Offset(centerX - candleWidth / 2f, bodyTop),
                        size = Size(candleWidth, bodyHeight)
                    )
                }

                // EMA overlays
                fun drawSeriesLine(series: List<Double?>, color: Color, stroke: Float) {
                    val path = Path()
                    var started = false
                    for (localIdx in slice.indices) {
                        val v = series.getOrNull(startIndex + localIdx) ?: continue
                        val x = localIdx * stepX + stepX / 2f
                        val y = priceToY(v)
                        if (!started) {
                            path.moveTo(x, y)
                            started = true
                        } else {
                            path.lineTo(x, y)
                        }
                    }
                    if (started) drawPath(path, color = color, style = Stroke(width = stroke))
                }

                if (overlays.showEma9) drawSeriesLine(snapshot.ema9Series, LuminousEmerald, 2.2f)
                if (overlays.showEma21) drawSeriesLine(snapshot.ema21Series, AmberWarning, 2.2f)
                if (overlays.showEma50) drawSeriesLine(snapshot.ema50Series, InfoCyan, 2.2f)

                // Inspected Crosshair
                inspectedIndex?.let { globalIdx ->
                    if (globalIdx in startIndex until endIndex) {
                        val localIdx = globalIdx - startIndex
                        val cx = localIdx * stepX + stepX / 2f
                        val cy = priceToY(candles[globalIdx].close)
                        drawLine(
                            color = MetallicSilver.copy(alpha = 0.65f),
                            start = Offset(cx, 0f),
                            end = Offset(cx, plotHeight),
                            strokeWidth = 1.2f
                        )
                        drawLine(
                            color = MetallicSilver.copy(alpha = 0.65f),
                            start = Offset(0f, cy),
                            end = Offset(plotWidth, cy),
                            strokeWidth = 1.2f
                        )
                    }
                }

                // Live Spot Price Marker Line
                val lastCloseY = priceToY(candles.last().close)
                drawLine(
                    color = LuminousEmerald.copy(alpha = 0.85f),
                    start = Offset(0f, lastCloseY),
                    end = Offset(size.width, lastCloseY),
                    strokeWidth = 1.3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
            }

            // Right-side Price Scale Labels
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
                    .height(248.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                var minP = slice.minOf { it.low }
                var maxP = slice.maxOf { it.high }
                val pad = (maxP - minP).coerceAtLeast(1e-6) * 0.08
                minP -= pad
                maxP += pad
                val midP = (maxP + minP) / 2.0
                Text(fmt(maxP), style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
                Text(fmt(midP), style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
                Text(fmt(candles.last().close), style = MaterialTheme.typography.labelSmall, color = LuminousEmerald)
                Text(fmt(minP), style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
            }
        }
    }
}

@Composable
fun IndicatorSubPaneChart(
    snapshot: TechnicalSnapshot,
    subPane: ChartSubPane,
    visibleCount: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DeepCarbon)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        val headerValue = when (subPane) {
            ChartSubPane.RSI -> "RSI(14): ${String.format(Locale.US, "%.1f", snapshot.rsi14)}"
            ChartSubPane.MACD -> "MACD Hist: ${String.format(Locale.US, "%.5f", snapshot.macdHistogram)}"
            ChartSubPane.ATR -> "ATR(14): ${String.format(Locale.US, "%.4f", snapshot.atr14)}"
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(subPane.label, style = MaterialTheme.typography.labelMedium, color = BrushedSilver)
            Text(headerValue, style = MaterialTheme.typography.labelMedium, color = LuminousEmerald)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .padding(top = 6.dp)
        ) {
            when (subPane) {
                ChartSubPane.RSI -> {
                    val values = snapshot.rsiSeries.takeLast(visibleCount).filterNotNull()
                    if (values.size < 2) return@Canvas
                    val y70 = size.height * (1f - 70f / 100f)
                    val y30 = size.height * (1f - 30f / 100f)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    drawLine(BearishCrimson.copy(alpha = 0.55f), Offset(0f, y70), Offset(size.width, y70), strokeWidth = 1.2f, pathEffect = dash)
                    drawLine(LuminousEmerald.copy(alpha = 0.55f), Offset(0f, y30), Offset(size.width, y30), strokeWidth = 1.2f, pathEffect = dash)

                    val path = Path()
                    values.forEachIndexed { idx, v ->
                        val x = (idx / (values.size - 1).toFloat()) * size.width
                        val y = (size.height * (1.0 - (v.coerceIn(0.0, 100.0) / 100.0))).toFloat()
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, InfoCyan, style = Stroke(width = 2.2f))
                }
                ChartSubPane.MACD -> {
                    val hist = snapshot.macdHistSeries.takeLast(visibleCount)
                    val macd = snapshot.macdLineSeries.takeLast(visibleCount)
                    val sig = snapshot.macdSignalSeries.takeLast(visibleCount)
                    val allVals = (hist + macd + sig).filterNotNull()
                    if (allVals.isEmpty()) return@Canvas
                    val maxAbs = allVals.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-7)
                    val zeroY = size.height / 2f
                    drawLine(HairlineBorder, Offset(0f, zeroY), Offset(size.width, zeroY), 1f)

                    val stepX = size.width / hist.size.coerceAtLeast(1).toFloat()
                    hist.forEachIndexed { idx, h ->
                        if (h != null) {
                            val barH = ((h / maxAbs) * (size.height * 0.45)).toFloat()
                            val x = idx * stepX
                            val color = if (h >= 0) LuminousEmerald.copy(alpha = 0.7f) else BearishCrimson.copy(alpha = 0.7f)
                            drawRect(
                                color = color,
                                topLeft = Offset(x, if (h >= 0) zeroY - barH else zeroY),
                                size = Size((stepX * 0.65f).coerceAtLeast(2f), kotlin.math.abs(barH))
                            )
                        }
                    }
                }
                ChartSubPane.ATR -> {
                    val values = snapshot.atrSeries.takeLast(visibleCount).filterNotNull()
                    if (values.size < 2) return@Canvas
                    val minV = values.min()
                    val maxV = values.max()
                    val range = (maxV - minV).coerceAtLeast(1e-8)
                    val path = Path()
                    values.forEachIndexed { idx, v ->
                        val x = (idx / (values.size - 1).toFloat()) * size.width
                        val y = (size.height - ((v - minV) / range) * size.height).toFloat()
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, AmberWarning, style = Stroke(width = 2.2f))
                }
            }
        }
    }
}

@Composable
fun EquityCurveChart(
    equityCurve: List<Double>,
    modifier: Modifier = Modifier
) {
    if (equityCurve.size < 2) return
    val minEq = equityCurve.min()
    val maxEq = equityCurve.max()
    val range = (maxEq - minEq).coerceAtLeast(1.0)
    val isPositive = equityCurve.last() >= equityCurve.first()
    val lineColor = if (isPositive) LuminousEmerald else BearishCrimson

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        val linePath = Path()
        val fillPath = Path()
        equityCurve.forEachIndexed { idx, eq ->
            val x = (idx / (equityCurve.size - 1).toFloat()) * size.width
            val y = (size.height - ((eq - minEq) / range) * size.height).toFloat()
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (idx == equityCurve.lastIndex) {
                fillPath.lineTo(x, size.height)
                fillPath.close()
            }
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(path = linePath, color = lineColor, style = Stroke(width = 2.6f))
    }
}
