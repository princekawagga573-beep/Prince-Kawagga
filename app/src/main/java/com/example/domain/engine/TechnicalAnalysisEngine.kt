package com.example.domain.engine

import com.example.domain.model.Candle
import com.example.domain.model.CandlestickPattern
import com.example.domain.model.MarketCondition
import com.example.domain.model.PatternBias
import com.example.domain.model.TechnicalSnapshot
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object TechnicalAnalysisEngine {

    fun calculateSmaSeries(values: List<Double>, period: Int): List<Double?> {
        if (period <= 0 || values.isEmpty()) return List(values.size) { null }
        val result = MutableList<Double?>(values.size) { null }
        var sum = 0.0
        for (i in values.indices) {
            sum += values[i]
            if (i >= period) sum -= values[i - period]
            if (i >= period - 1) result[i] = sum / period
        }
        return result
    }

    fun calculateEmaSeries(values: List<Double>, period: Int): List<Double?> {
        if (period <= 0 || values.size < period) return List(values.size) { null }
        val result = MutableList<Double?>(values.size) { null }
        val multiplier = 2.0 / (period + 1)
        val initialSma = values.take(period).average()
        result[period - 1] = initialSma
        var prevEma = initialSma
        for (i in period until values.size) {
            val ema = (values[i] - prevEma) * multiplier + prevEma
            result[i] = ema
            prevEma = ema
        }
        return result
    }

    fun calculateRsiSeries(closes: List<Double>, period: Int = 14): List<Double?> {
        if (closes.size <= period) return List(closes.size) { null }
        val result = MutableList<Double?>(closes.size) { null }
        var avgGain = 0.0
        var avgLoss = 0.0
        for (i in 1..period) {
            val change = closes[i] - closes[i - 1]
            if (change >= 0) avgGain += change else avgLoss += abs(change)
        }
        avgGain /= period
        avgLoss /= period
        result[period] = computeRsiValue(avgGain, avgLoss)

        for (i in (period + 1) until closes.size) {
            val change = closes[i] - closes[i - 1]
            val gain = if (change > 0) change else 0.0
            val loss = if (change < 0) abs(change) else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
            result[i] = computeRsiValue(avgGain, avgLoss)
        }
        return result
    }

    private fun computeRsiValue(avgGain: Double, avgLoss: Double): Double {
        if (avgLoss == 0.0) return if (avgGain == 0.0) 50.0 else 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    data class MacdResult(
        val macdLine: List<Double?>,
        val signalLine: List<Double?>,
        val histogram: List<Double?>
    )

    fun calculateMacdSeries(
        closes: List<Double>,
        fastPeriod: Int = 12,
        slowPeriod: Int = 26,
        signalPeriod: Int = 9
    ): MacdResult {
        val fastEma = calculateEmaSeries(closes, fastPeriod)
        val slowEma = calculateEmaSeries(closes, slowPeriod)
        val macdLine = MutableList<Double?>(closes.size) { null }
        val validMacdValues = mutableListOf<Double>()
        val validIndices = mutableListOf<Int>()

        for (i in closes.indices) {
            val f = fastEma[i]
            val s = slowEma[i]
            if (f != null && s != null) {
                val m = f - s
                macdLine[i] = m
                validMacdValues.add(m)
                validIndices.add(i)
            }
        }

        val signalSeries = MutableList<Double?>(closes.size) { null }
        val histSeries = MutableList<Double?>(closes.size) { null }

        if (validMacdValues.size >= signalPeriod) {
            val compactSignal = calculateEmaSeries(validMacdValues, signalPeriod)
            for (j in validIndices.indices) {
                val origIdx = validIndices[j]
                val sig = compactSignal[j]
                if (sig != null) {
                    signalSeries[origIdx] = sig
                    histSeries[origIdx] = macdLine[origIdx]!! - sig
                }
            }
        }
        return MacdResult(macdLine, signalSeries, histSeries)
    }

    data class BollingerResult(
        val upper: List<Double?>,
        val middle: List<Double?>,
        val lower: List<Double?>
    )

    fun calculateBollingerBands(
        closes: List<Double>,
        period: Int = 20,
        stdMultiplier: Double = 2.0
    ): BollingerResult {
        val middle = calculateSmaSeries(closes, period)
        val upper = MutableList<Double?>(closes.size) { null }
        val lower = MutableList<Double?>(closes.size) { null }

        for (i in (period - 1) until closes.size) {
            val sma = middle[i] ?: continue
            var variance = 0.0
            for (j in (i - period + 1)..i) {
                val diff = closes[j] - sma
                variance += diff * diff
            }
            val stdDev = sqrt(variance / period)
            upper[i] = sma + stdMultiplier * stdDev
            lower[i] = sma - stdMultiplier * stdDev
        }
        return BollingerResult(upper, middle, lower)
    }

    fun calculateAtrSeries(candles: List<Candle>, period: Int = 14): List<Double?> {
        if (candles.size <= period) return List(candles.size) { null }
        val trueRanges = DoubleArray(candles.size)
        trueRanges[0] = candles[0].high - candles[0].low
        for (i in 1 until candles.size) {
            val prevClose = candles[i - 1].close
            val highLow = candles[i].high - candles[i].low
            val highPrev = abs(candles[i].high - prevClose)
            val lowPrev = abs(candles[i].low - prevClose)
            trueRanges[i] = max(highLow, max(highPrev, lowPrev))
        }

        val result = MutableList<Double?>(candles.size) { null }
        var atr = (1..period).sumOf { trueRanges[it] } / period
        result[period] = atr
        for (i in (period + 1) until candles.size) {
            atr = ((atr * (period - 1)) + trueRanges[i]) / period
            result[i] = atr
        }
        return result
    }

    fun detectSupportResistance(
        candles: List<Candle>,
        lookbackWindow: Int = 3,
        maxLevels: Int = 3
    ): Pair<List<Double>, List<Double>> {
        if (candles.size < lookbackWindow * 2 + 1) return emptyList<Double>() to emptyList()
        val currentPrice = candles.last().close
        val swingLows = mutableListOf<Double>()
        val swingHighs = mutableListOf<Double>()

        for (i in lookbackWindow until (candles.size - lookbackWindow)) {
            val c = candles[i]
            val isSwingLow = ((i - lookbackWindow)..(i + lookbackWindow)).all { idx ->
                idx == i || candles[idx].low >= c.low
            }
            val isSwingHigh = ((i - lookbackWindow)..(i + lookbackWindow)).all { idx ->
                idx == i || candles[idx].high <= c.high
            }
            if (isSwingLow) swingLows.add(c.low)
            if (isSwingHigh) swingHighs.add(c.high)
        }

        val clusterTolerance = currentPrice * 0.0025
        val supports = clusterLevels(swingLows.filter { it < currentPrice }, clusterTolerance)
            .sortedByDescending { it }
            .take(maxLevels)
        val resistances = clusterLevels(swingHighs.filter { it > currentPrice }, clusterTolerance)
            .sorted()
            .take(maxLevels)

        return supports to resistances
    }

    private fun clusterLevels(levels: List<Double>, tolerance: Double): List<Double> {
        if (levels.isEmpty()) return emptyList()
        val sorted = levels.sorted()
        val clusters = mutableListOf<MutableList<Double>>()
        for (lvl in sorted) {
            val matching = clusters.lastOrNull()
            if (matching == null || abs(lvl - matching.average()) > tolerance) {
                clusters.add(mutableListOf(lvl))
            } else {
                matching.add(lvl)
            }
        }
        return clusters.map { it.average() }
    }

    fun detectCandlestickPatterns(candles: List<Candle>): List<CandlestickPattern> {
        if (candles.size < 3) return emptyList()
        val detected = mutableListOf<CandlestickPattern>()
        val startIdx = max(2, candles.size - 12)

        for (i in startIdx until candles.size) {
            val c = candles[i]
            val prev = candles[i - 1]
            val prev2 = candles[i - 2]

            val range = max(c.high - c.low, 1e-9)
            val body = abs(c.close - c.open)
            val upperWick = c.high - max(c.open, c.close)
            val lowerWick = min(c.open, c.close) - c.low
            val isBull = c.close > c.open
            val isBear = c.close < c.open
            val prevBull = prev.close > prev.open
            val prevBear = prev.close < prev.open

            // Doji
            if (body / range <= 0.12) {
                detected.add(
                    CandlestickPattern(
                        name = "Doji Indecision",
                        bias = PatternBias.NEUTRAL,
                        candleIndex = i,
                        description = "Tight body (${((body / range) * 100).toInt()}% of range) signaling equilibrium."
                    )
                )
            }

            // Hammer (bullish rejection)
            if (lowerWick >= body * 2.0 && upperWick <= body * 0.5 && body > 0) {
                detected.add(
                    CandlestickPattern(
                        name = "Hammer Reversal",
                        bias = PatternBias.BULLISH,
                        candleIndex = i,
                        description = "Long lower wick rejection of lower liquidity."
                    )
                )
            }

            // Shooting Star (bearish rejection)
            if (upperWick >= body * 2.0 && lowerWick <= body * 0.5 && body > 0) {
                detected.add(
                    CandlestickPattern(
                        name = "Shooting Star",
                        bias = PatternBias.BEARISH,
                        candleIndex = i,
                        description = "Extended upper wick indicating supply pressure at highs."
                    )
                )
            }

            // Bullish Engulfing
            if (prevBear && isBull && c.open <= prev.close && c.close >= prev.open && body > abs(prev.close - prev.open)) {
                detected.add(
                    CandlestickPattern(
                        name = "Bullish Engulfing",
                        bias = PatternBias.BULLISH,
                        candleIndex = i,
                        description = "Bullish candle completely engulfs prior bearish body."
                    )
                )
            }

            // Bearish Engulfing
            if (prevBull && isBear && c.open >= prev.close && c.close <= prev.open && body > abs(prev.close - prev.open)) {
                detected.add(
                    CandlestickPattern(
                        name = "Bearish Engulfing",
                        bias = PatternBias.BEARISH,
                        candleIndex = i,
                        description = "Bearish candle completely engulfs prior bullish body."
                    )
                )
            }

            // Morning Star (3-candle)
            val prev2Body = abs(prev2.close - prev2.open)
            val prevBody = abs(prev.close - prev.open)
            if (prev2.close < prev2.open &&
                prevBody < prev2Body * 0.45 &&
                isBull &&
                c.close > (prev2.open + prev2.close) / 2.0
            ) {
                detected.add(
                    CandlestickPattern(
                        name = "Morning Star",
                        bias = PatternBias.BULLISH,
                        candleIndex = i,
                        description = "Three-candle bottoming reversal formation."
                    )
                )
            }
        }
        return detected.takeLast(5).reversed()
    }

    fun analyze(
        candles: List<Candle>,
        higherTimeframeCandles: List<Candle> = emptyList()
    ): TechnicalSnapshot {
        require(candles.isNotEmpty()) { "Cannot analyze empty candle dataset" }
        val closes = candles.map { it.close }
        val currentPrice = closes.last()

        val ema9Series = calculateEmaSeries(closes, 9)
        val ema21Series = calculateEmaSeries(closes, 21)
        val ema50Series = calculateEmaSeries(closes, 50)
        val ema200Series = calculateEmaSeries(closes, 200)
        val sma20Series = calculateSmaSeries(closes, 20)
        val sma50Series = calculateSmaSeries(closes, 50)
        val rsiSeries = calculateRsiSeries(closes, 14)
        val macd = calculateMacdSeries(closes, 12, 26, 9)
        val bb = calculateBollingerBands(closes, 20, 2.0)
        val atrSeries = calculateAtrSeries(candles, 14)

        val ema9 = ema9Series.lastOrNull { it != null } ?: currentPrice
        val ema21 = ema21Series.lastOrNull { it != null } ?: currentPrice
        val ema50 = ema50Series.lastOrNull { it != null } ?: currentPrice
        val ema200 = ema200Series.lastOrNull { it != null } ?: ema50
        val sma20 = sma20Series.lastOrNull { it != null } ?: currentPrice
        val sma50 = sma50Series.lastOrNull { it != null } ?: currentPrice
        val rsi14 = rsiSeries.lastOrNull { it != null } ?: 50.0
        val macdLine = macd.macdLine.lastOrNull { it != null } ?: 0.0
        val macdSignal = macd.signalLine.lastOrNull { it != null } ?: 0.0
        val macdHist = macd.histogram.lastOrNull { it != null } ?: 0.0
        val bbUpper = bb.upper.lastOrNull { it != null } ?: currentPrice
        val bbMiddle = bb.middle.lastOrNull { it != null } ?: currentPrice
        val bbLower = bb.lower.lastOrNull { it != null } ?: currentPrice
        val bbBandwidthPct = if (bbMiddle > 0.0) ((bbUpper - bbLower) / bbMiddle) * 100.0 else 0.0
        val atr14 = atrSeries.lastOrNull { it != null } ?: max(candles.last().high - candles.last().low, 1e-6)

        val (supports, resistances) = detectSupportResistance(candles)
        val patterns = detectCandlestickPatterns(candles)

        var score = 0
        if (currentPrice > ema21) score += 20 else score -= 20
        if (ema9 > ema21) score += 20 else score -= 20
        if (ema21 > ema50) score += 15 else score -= 15
        if (macdHist > 0) score += 20 else if (macdHist < 0) score -= 20
        if (rsi14 in 52.0..70.0) score += 15
        else if (rsi14 in 30.0..48.0) score -= 15
        else if (rsi14 > 75.0) score -= 5 // overbought caution
        else if (rsi14 < 25.0) score += 5 // oversold bounce potential
        if (currentPrice > ema200) score += 10 else score -= 10
        score = score.coerceIn(-100, 100)

        val atrPct = if (currentPrice > 0) (atr14 / currentPrice) * 100.0 else 0.0
        val marketCondition = when {
            atrPct > 2.2 || bbBandwidthPct > 7.5 -> MarketCondition.VOLATILE
            score >= 25 -> MarketCondition.BULLISH
            score <= -25 -> MarketCondition.BEARISH
            else -> MarketCondition.NEUTRAL
        }

        val htfBias = computeHigherTimeframeBias(higherTimeframeCandles)

        return TechnicalSnapshot(
            currentPrice = currentPrice,
            ema9 = ema9,
            ema21 = ema21,
            ema50 = ema50,
            ema200 = ema200,
            sma20 = sma20,
            sma50 = sma50,
            rsi14 = rsi14,
            macdLine = macdLine,
            macdSignal = macdSignal,
            macdHistogram = macdHist,
            bbUpper = bbUpper,
            bbMiddle = bbMiddle,
            bbLower = bbLower,
            bbBandwidthPct = bbBandwidthPct,
            atr14 = atr14,
            supportLevels = supports,
            resistanceLevels = resistances,
            patterns = patterns,
            marketCondition = marketCondition,
            trendScore = score,
            multiTimeframeBias = htfBias,
            ema9Series = ema9Series,
            ema21Series = ema21Series,
            ema50Series = ema50Series,
            bbUpperSeries = bb.upper,
            bbMiddleSeries = bb.middle,
            bbLowerSeries = bb.lower,
            rsiSeries = rsiSeries,
            macdLineSeries = macd.macdLine,
            macdSignalSeries = macd.signalLine,
            macdHistSeries = macd.histogram,
            atrSeries = atrSeries
        )
    }

    private fun computeHigherTimeframeBias(htfCandles: List<Candle>): String {
        if (htfCandles.size < 25) return "Insufficient HTF bars"
        val closes = htfCandles.map { it.close }
        val ema9 = calculateEmaSeries(closes, 9).lastOrNull { it != null } ?: return "Neutral"
        val ema21 = calculateEmaSeries(closes, 21).lastOrNull { it != null } ?: return "Neutral"
        val rsi = calculateRsiSeries(closes, 14).lastOrNull { it != null } ?: 50.0
        return when {
            ema9 > ema21 && rsi >= 50.0 -> "HTF Bullish (EMA9 > EMA21, RSI ${rsi.toInt()})"
            ema9 < ema21 && rsi <= 50.0 -> "HTF Bearish (EMA9 < EMA21, RSI ${rsi.toInt()})"
            else -> "HTF Consolidating (RSI ${rsi.toInt()})"
        }
    }
}
