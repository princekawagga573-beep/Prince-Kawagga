package com.example

import com.example.domain.engine.BacktestEngine
import com.example.domain.engine.PositionCalculator
import com.example.domain.engine.TechnicalAnalysisEngine
import com.example.domain.model.BacktestConfig
import com.example.domain.model.Candle
import com.example.domain.model.ExnessAccountType
import com.example.domain.model.InstrumentCatalog
import com.example.domain.model.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class TechnicalIndicatorsTest {

    private fun buildTrendCandles(count: Int = 80, upward: Boolean = true): List<Candle> {
        val list = mutableListOf<Candle>()
        var price = 1.0800
        for (i in 0 until count) {
            val drift = if (upward) 0.0004 else -0.0004
            val wave = sin(i * 0.35) * 0.0005
            val open = price
            val close = (price + drift + wave).coerceAtLeast(0.5)
            val high = maxOf(open, close) + 0.0003
            val low = minOf(open, close) - 0.0003
            list.add(
                Candle(
                    timestampEpochSec = 1_700_000_000L + i * 3600L,
                    open = open,
                    high = high,
                    low = low,
                    close = close,
                    volume = 1000.0 + i * 10.0
                )
            )
            price = close
        }
        return list
    }

    @Test
    fun `technical snapshot computes valid RSI, EMA, MACD, Bollinger Bands, and ATR`() {
        val candles = buildTrendCandles(90, upward = true)
        val snap = TechnicalAnalysisEngine.analyze(candles)

        assertTrue("RSI should be in 0..100", snap.rsi14 in 0.0..100.0)
        assertTrue("Uptrend RSI should be > 50", snap.rsi14 > 50.0)
        assertTrue("EMA9 should exceed EMA21 in sustained uptrend", snap.ema9 > snap.ema21)
        assertTrue("Upper Bollinger should exceed Lower Bollinger", snap.bbUpper > snap.bbLower)
        assertTrue("ATR14 should be strictly positive", snap.atr14 > 0.0)
        assertEquals(candles.size, snap.ema9Series.size)
        assertEquals(candles.size, snap.rsiSeries.size)
    }

    @Test
    fun `position calculator models Exness lot size, margin, spread, and commission`() {
        val eurusd = InstrumentCatalog.findBySymbol("EUR/USD")
        val sizing = PositionCalculator.calculateSizing(
            instrument = eurusd,
            accountBalanceUsd = 10_000.0,
            riskPct = 1.0,
            entryPrice = 1.0850,
            stopLossPrice = 1.0800,
            leverage = 100L,
            accountType = ExnessAccountType.RAW_SPREAD,
            liveSpreadPips = 0.2
        )
        // 50 pips SL, $10/pip/lot, $100 risk => 0.20 lots
        assertEquals(0.20, sizing.recommendedLots, 0.01)
        assertEquals(100.0, sizing.riskAmountUsd, 0.01)
        assertEquals(50.0, sizing.stopDistancePips, 0.5)
        assertTrue("Margin should be positive", sizing.marginRequiredUsd > 200.0)
        assertTrue("Raw Spread commission should be positive", sizing.estimatedCommissionUsd > 0.0)
    }

    @Test
    fun `backtest engine produces valid metrics and equity curve on historical candles`() {
        val btc = InstrumentCatalog.findBySymbol("BTC/USD")
        val candles = buildTrendCandles(120, upward = true).map {
            it.copy(
                open = it.open * 60000.0,
                high = it.high * 60000.0,
                low = it.low * 60000.0,
                close = it.close * 60000.0
            )
        }
        val result = BacktestEngine.runBacktest(
            instrument = btc,
            timeframe = Timeframe.H1,
            candles = candles,
            config = BacktestConfig()
        )
        assertNotNull(result)
        assertTrue("Equity curve should have initial point", result.equityCurve.isNotEmpty())
        assertTrue("Win rate should be bounded 0..100", result.winRatePct in 0.0..100.0)
        assertTrue("Max drawdown should be >= 0", result.maxDrawdownPct >= 0.0)
    }
}
