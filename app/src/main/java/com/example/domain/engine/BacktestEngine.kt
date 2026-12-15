package com.example.domain.engine

import com.example.domain.model.BacktestConfig
import com.example.domain.model.BacktestResult
import com.example.domain.model.BacktestTrade
import com.example.domain.model.Candle
import com.example.domain.model.Timeframe
import com.example.domain.model.TradingInstrument
import kotlin.math.abs
import kotlin.math.max

object BacktestEngine {

    fun runBacktest(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        candles: List<Candle>,
        config: BacktestConfig
    ): BacktestResult {
        if (candles.size < 40) {
            return BacktestResult(
                symbol = instrument.symbol,
                timeframe = timeframe,
                totalTrades = 0,
                winningTrades = 0,
                losingTrades = 0,
                winRatePct = 0.0,
                profitFactor = 0.0,
                totalReturnPct = 0.0,
                maxDrawdownPct = 0.0,
                finalBalanceUsd = config.initialBalanceUsd,
                equityCurve = listOf(config.initialBalanceUsd),
                trades = emptyList()
            )
        }

        val closes = candles.map { it.close }
        val fastEma = TechnicalAnalysisEngine.calculateEmaSeries(closes, config.fastEmaPeriod)
        val slowEma = TechnicalAnalysisEngine.calculateEmaSeries(closes, config.slowEmaPeriod)
        val rsi = TechnicalAnalysisEngine.calculateRsiSeries(closes, 14)
        val atr = TechnicalAnalysisEngine.calculateAtrSeries(candles, 14)

        var balance = config.initialBalanceUsd
        var peakEquity = balance
        var maxDrawdownPct = 0.0
        val equityCurve = mutableListOf(balance)
        val trades = mutableListOf<BacktestTrade>()

        var openSide: String? = null
        var openEntryPrice = 0.0
        var openEntryIdx = -1
        var openSl = 0.0
        var openTp = 0.0
        var openLots = 0.01
        var openCostUsd = 0.0

        val startIdx = max(config.slowEmaPeriod, 16)
        for (i in startIdx until candles.size) {
            val c = candles[i]
            val fNow = fastEma[i]
            val sNow = slowEma[i]
            val fPrev = fastEma[i - 1]
            val sPrev = slowEma[i - 1]
            val rsiNow = rsi[i]
            val atrNow = atr[i]

            // Check open trade SL / TP first
            if (openSide != null) {
                var closedPrice: Double? = null
                var reason = ""
                if (openSide == "BUY") {
                    if (c.low <= openSl) {
                        closedPrice = openSl
                        reason = "STOP_LOSS"
                    } else if (c.high >= openTp) {
                        closedPrice = openTp
                        reason = "TAKE_PROFIT"
                    }
                } else {
                    if (c.high >= openSl) {
                        closedPrice = openSl
                        reason = "STOP_LOSS"
                    } else if (c.low <= openTp) {
                        closedPrice = openTp
                        reason = "TAKE_PROFIT"
                    }
                }

                // Or opposite EMA crossover exit
                if (closedPrice == null && fNow != null && sNow != null && fPrev != null && sPrev != null) {
                    val bearishCross = fPrev >= sPrev && fNow < sNow
                    val bullishCross = fPrev <= sPrev && fNow > sNow
                    if ((openSide == "BUY" && bearishCross) || (openSide == "SELL" && bullishCross)) {
                        closedPrice = c.close
                        reason = "EMA_EXIT"
                    }
                }

                if (closedPrice != null) {
                    val netPnl = PositionCalculator.calculateNetPnlUsd(
                        instrument = instrument,
                        side = openSide,
                        lots = openLots,
                        entryPrice = openEntryPrice,
                        exitOrCurrentPrice = closedPrice,
                        commissionUsd = openCostUsd
                    )
                    balance += netPnl
                    peakEquity = max(peakEquity, balance)
                    val dd = if (peakEquity > 0.0) ((peakEquity - balance) / peakEquity) * 100.0 else 0.0
                    maxDrawdownPct = max(maxDrawdownPct, dd)
                    equityCurve.add(balance)
                    trades.add(
                        BacktestTrade(
                            entryIndex = openEntryIdx,
                            exitIndex = i,
                            side = openSide,
                            entryPrice = openEntryPrice,
                            exitPrice = closedPrice,
                            netPnlUsd = netPnl,
                            exitReason = reason
                        )
                    )
                    openSide = null
                }
            }

            // Look for new entry if flat
            if (openSide == null && fNow != null && sNow != null && fPrev != null && sPrev != null && rsiNow != null && atrNow != null && atrNow > 0.0) {
                val bullCross = fPrev <= sPrev && fNow > sNow && rsiNow <= config.rsiBuyMax
                val bearCross = fPrev >= sPrev && fNow < sNow && rsiNow >= config.rsiSellMin

                if (bullCross || bearCross) {
                    val side = if (bullCross) "BUY" else "SELL"
                    val spreadDist = instrument.typicalRawSpreadPips * instrument.pipSize
                    val entry = if (side == "BUY") c.close + spreadDist else c.close - spreadDist
                    val slDist = atrNow * config.atrSlMultiplier
                    val tpDist = atrNow * config.atrTpMultiplier
                    val sl = if (side == "BUY") entry - slDist else entry + slDist
                    val tp = if (side == "BUY") entry + tpDist else entry - tpDist

                    val riskUsd = max(balance, 100.0) * (config.riskPerTradePct / 100.0)
                    val slPips = max(slDist / instrument.pipSize, 1.0)
                    val pipVal = PositionCalculator.estimatePipValuePerLotUsd(instrument, entry)
                    val lots = if (pipVal > 0.0) (riskUsd / (slPips * pipVal)).coerceIn(0.01, 20.0) else 0.01

                    openSide = side
                    openEntryPrice = entry
                    openEntryIdx = i
                    openSl = sl
                    openTp = tp
                    openLots = lots
                    openCostUsd = instrument.rawCommissionPerLotRoundTurnUsd * lots
                }
            }
        }

        // Close remaining open position at final candle close
        if (openSide != null) {
            val lastClose = candles.last().close
            val netPnl = PositionCalculator.calculateNetPnlUsd(
                instrument = instrument,
                side = openSide,
                lots = openLots,
                entryPrice = openEntryPrice,
                exitOrCurrentPrice = lastClose,
                commissionUsd = openCostUsd
            )
            balance += netPnl
            equityCurve.add(balance)
            trades.add(
                BacktestTrade(
                    entryIndex = openEntryIdx,
                    exitIndex = candles.lastIndex,
                    side = openSide,
                    entryPrice = openEntryPrice,
                    exitPrice = lastClose,
                    netPnlUsd = netPnl,
                    exitReason = "END_OF_SERIES"
                )
            )
        }

        val wins = trades.filter { it.netPnlUsd > 0.0 }
        val losses = trades.filter { it.netPnlUsd <= 0.0 }
        val grossWin = wins.sumOf { it.netPnlUsd }
        val grossLoss = abs(losses.sumOf { it.netPnlUsd })
        val profitFactor = when {
            grossLoss > 0.0 -> grossWin / grossLoss
            grossWin > 0.0 -> 99.0
            else -> 0.0
        }
        val winRate = if (trades.isNotEmpty()) (wins.size.toDouble() / trades.size) * 100.0 else 0.0
        val totalReturn = ((balance - config.initialBalanceUsd) / config.initialBalanceUsd) * 100.0

        return BacktestResult(
            symbol = instrument.symbol,
            timeframe = timeframe,
            totalTrades = trades.size,
            winningTrades = wins.size,
            losingTrades = losses.size,
            winRatePct = winRate,
            profitFactor = profitFactor,
            totalReturnPct = totalReturn,
            maxDrawdownPct = maxDrawdownPct,
            finalBalanceUsd = balance,
            equityCurve = equityCurve,
            trades = trades
        )
    }
}
