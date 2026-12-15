package com.example.domain.engine

import com.example.domain.model.AssetClass
import com.example.domain.model.DemoPosition
import com.example.domain.model.ExnessAccountType
import com.example.domain.model.PositionSizingResult
import com.example.domain.model.TradingInstrument
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

object PositionCalculator {

    fun calculateSizing(
        instrument: TradingInstrument,
        accountBalanceUsd: Double,
        riskPct: Double,
        entryPrice: Double,
        stopLossPrice: Double,
        leverage: Long,
        accountType: ExnessAccountType,
        liveSpreadPips: Double
    ): PositionSizingResult {
        val safeBalance = max(accountBalanceUsd, 0.0)
        val riskAmount = safeBalance * (riskPct.coerceIn(0.1, 25.0) / 100.0)
        val priceDistance = abs(entryPrice - stopLossPrice)
        val stopPips = max(priceDistance / instrument.pipSize, 1.0)
        val pipValuePerLot = estimatePipValuePerLotUsd(instrument, entryPrice)

        val rawLots = if (pipValuePerLot > 0.0) {
            riskAmount / (stopPips * pipValuePerLot)
        } else 0.01

        val clampedLots = ((rawLots * 100.0).roundToInt() / 100.0).coerceIn(0.01, 50.0)
        val marginRequired = calculateMarginRequiredUsd(instrument, clampedLots, entryPrice, leverage)
        val spreadCost = calculateSpreadCostUsd(instrument, clampedLots, liveSpreadPips, entryPrice, accountType)
        val commission = calculateCommissionUsd(instrument, clampedLots, accountType)

        return PositionSizingResult(
            recommendedLots = clampedLots,
            riskAmountUsd = riskAmount,
            stopDistancePips = stopPips,
            pipValuePerLotUsd = pipValuePerLot,
            marginRequiredUsd = marginRequired,
            estimatedSpreadCostUsd = spreadCost,
            estimatedCommissionUsd = commission
        )
    }

    fun estimatePipValuePerLotUsd(instrument: TradingInstrument, currentPrice: Double): Double {
        return when (instrument.assetClass) {
            AssetClass.FOREX -> {
                if (instrument.symbol.endsWith("USD")) {
                    // e.g. EUR/USD, GBP/USD: 100,000 * 0.0001 = $10/pip
                    instrument.contractSize * instrument.pipSize
                } else {
                    // e.g. USD/JPY: (100,000 * 0.01) / USDJPY
                    val safePrice = max(currentPrice, 1.0)
                    (instrument.contractSize * instrument.pipSize) / safePrice
                }
            }
            AssetClass.COMMODITY, AssetClass.CRYPTO, AssetClass.INDEX -> {
                instrument.contractSize * instrument.pipSize
            }
        }
    }

    fun calculateMarginRequiredUsd(
        instrument: TradingInstrument,
        lots: Double,
        entryPrice: Double,
        leverage: Long
    ): Double {
        val notionalUsd = when {
            instrument.symbol.startsWith("USD/") -> lots * instrument.contractSize
            else -> lots * instrument.contractSize * entryPrice
        }
        return notionalUsd / max(leverage.toDouble(), 1.0)
    }

    fun calculateSpreadCostUsd(
        instrument: TradingInstrument,
        lots: Double,
        liveSpreadPips: Double,
        price: Double,
        accountType: ExnessAccountType
    ): Double {
        val effectiveSpreadPips = when (accountType) {
            ExnessAccountType.RAW_SPREAD -> minOf(liveSpreadPips, instrument.typicalRawSpreadPips.coerceAtLeast(liveSpreadPips * 0.35))
            ExnessAccountType.STANDARD -> max(liveSpreadPips, instrument.typicalStandardSpreadPips)
        }
        return effectiveSpreadPips * estimatePipValuePerLotUsd(instrument, price) * lots
    }

    fun calculateCommissionUsd(
        instrument: TradingInstrument,
        lots: Double,
        accountType: ExnessAccountType
    ): Double {
        return when (accountType) {
            ExnessAccountType.RAW_SPREAD -> instrument.rawCommissionPerLotRoundTurnUsd * lots
            ExnessAccountType.STANDARD -> 0.0
        }
    }

    fun calculateNetPnlUsd(
        instrument: TradingInstrument,
        side: String,
        lots: Double,
        entryPrice: Double,
        exitOrCurrentPrice: Double,
        commissionUsd: Double
    ): Double {
        val priceDelta = if (side == "BUY") {
            exitOrCurrentPrice - entryPrice
        } else {
            entryPrice - exitOrCurrentPrice
        }
        val pipsDelta = priceDelta / instrument.pipSize
        val grossPnl = pipsDelta * estimatePipValuePerLotUsd(instrument, exitOrCurrentPrice) * lots
        return grossPnl - commissionUsd
    }

    fun calculateFloatingPnlUsd(
        position: DemoPosition,
        instrument: TradingInstrument,
        bidPrice: Double,
        askPrice: Double
    ): Double {
        // BUY closes at Bid; SELL closes at Ask (realistic Exness spread impact)
        val closeQuote = if (position.side == "BUY") bidPrice else askPrice
        return calculateNetPnlUsd(
            instrument = instrument,
            side = position.side,
            lots = position.lotSize,
            entryPrice = position.entryPrice,
            exitOrCurrentPrice = closeQuote,
            commissionUsd = position.commissionUsd
        )
    }
}
