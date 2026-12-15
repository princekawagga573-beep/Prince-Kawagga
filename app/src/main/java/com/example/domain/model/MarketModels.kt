package com.example.domain.model

enum class AssetClass(val label: String) {
    FOREX("Forex"),
    CRYPTO("Crypto"),
    COMMODITY("Commodities"),
    INDEX("Indices");

    companion object {
        fun fromRaw(raw: String): AssetClass =
            entries.firstOrNull { it.name == raw } ?: FOREX
    }
}

enum class Timeframe(
    val code: String,
    val label: String,
    val yahooInterval: String,
    val yahooRange: String,
    val krakenIntervalMinutes: Int
) {
    M5("5m", "5M", "5m", "5d", 5),
    M15("15m", "15M", "15m", "5d", 15),
    H1("1h", "1H", "1h", "1mo", 60),
    D1("1d", "1D", "1d", "1y", 1440);

    companion object {
        fun fromCode(code: String): Timeframe =
            entries.firstOrNull { it.code == code } ?: H1
    }
}

data class TradingInstrument(
    val id: String,
    val symbol: String,
    val displayName: String,
    val assetClass: AssetClass,
    val yahooTicker: String,
    val krakenPair: String?,
    val frankfurterBase: String?,
    val frankfurterQuote: String?,
    val contractSize: Double,
    val pipSize: Double,
    val priceDecimals: Int,
    val typicalRawSpreadPips: Double,
    val typicalStandardSpreadPips: Double,
    val rawCommissionPerLotRoundTurnUsd: Double
)

object InstrumentCatalog {
    val defaults: List<TradingInstrument> = listOf(
        TradingInstrument(
            id = "EUR_USD",
            symbol = "EUR/USD",
            displayName = "Euro / US Dollar",
            assetClass = AssetClass.FOREX,
            yahooTicker = "EURUSD=X",
            krakenPair = null,
            frankfurterBase = "EUR",
            frankfurterQuote = "USD",
            contractSize = 100_000.0,
            pipSize = 0.0001,
            priceDecimals = 5,
            typicalRawSpreadPips = 0.1,
            typicalStandardSpreadPips = 0.9,
            rawCommissionPerLotRoundTurnUsd = 7.0
        ),
        TradingInstrument(
            id = "GBP_USD",
            symbol = "GBP/USD",
            displayName = "British Pound / US Dollar",
            assetClass = AssetClass.FOREX,
            yahooTicker = "GBPUSD=X",
            krakenPair = null,
            frankfurterBase = "GBP",
            frankfurterQuote = "USD",
            contractSize = 100_000.0,
            pipSize = 0.0001,
            priceDecimals = 5,
            typicalRawSpreadPips = 0.3,
            typicalStandardSpreadPips = 1.2,
            rawCommissionPerLotRoundTurnUsd = 7.0
        ),
        TradingInstrument(
            id = "USD_JPY",
            symbol = "USD/JPY",
            displayName = "US Dollar / Japanese Yen",
            assetClass = AssetClass.FOREX,
            yahooTicker = "USDJPY=X",
            krakenPair = null,
            frankfurterBase = "USD",
            frankfurterQuote = "JPY",
            contractSize = 100_000.0,
            pipSize = 0.01,
            priceDecimals = 3,
            typicalRawSpreadPips = 0.2,
            typicalStandardSpreadPips = 1.0,
            rawCommissionPerLotRoundTurnUsd = 7.0
        ),
        TradingInstrument(
            id = "XAU_USD",
            symbol = "XAU/USD",
            displayName = "Gold Spot / US Dollar",
            assetClass = AssetClass.COMMODITY,
            yahooTicker = "GC=F",
            krakenPair = null,
            frankfurterBase = null,
            frankfurterQuote = null,
            contractSize = 100.0,
            pipSize = 0.10,
            priceDecimals = 2,
            typicalRawSpreadPips = 1.2,
            typicalStandardSpreadPips = 2.4,
            rawCommissionPerLotRoundTurnUsd = 7.0
        ),
        TradingInstrument(
            id = "BTC_USD",
            symbol = "BTC/USD",
            displayName = "Bitcoin / US Dollar",
            assetClass = AssetClass.CRYPTO,
            yahooTicker = "BTC-USD",
            krakenPair = "XBTUSD",
            frankfurterBase = null,
            frankfurterQuote = null,
            contractSize = 1.0,
            pipSize = 1.0,
            priceDecimals = 2,
            typicalRawSpreadPips = 8.0,
            typicalStandardSpreadPips = 18.0,
            rawCommissionPerLotRoundTurnUsd = 5.0
        ),
        TradingInstrument(
            id = "ETH_USD",
            symbol = "ETH/USD",
            displayName = "Ethereum / US Dollar",
            assetClass = AssetClass.CRYPTO,
            yahooTicker = "ETH-USD",
            krakenPair = "ETHUSD",
            frankfurterBase = null,
            frankfurterQuote = null,
            contractSize = 1.0,
            pipSize = 0.10,
            priceDecimals = 2,
            typicalRawSpreadPips = 0.8,
            typicalStandardSpreadPips = 2.0,
            rawCommissionPerLotRoundTurnUsd = 5.0
        ),
        TradingInstrument(
            id = "SOL_USD",
            symbol = "SOL/USD",
            displayName = "Solana / US Dollar",
            assetClass = AssetClass.CRYPTO,
            yahooTicker = "SOL-USD",
            krakenPair = "SOLUSD",
            frankfurterBase = null,
            frankfurterQuote = null,
            contractSize = 10.0,
            pipSize = 0.01,
            priceDecimals = 2,
            typicalRawSpreadPips = 1.5,
            typicalStandardSpreadPips = 3.5,
            rawCommissionPerLotRoundTurnUsd = 5.0
        ),
        TradingInstrument(
            id = "SPX_500",
            symbol = "SPX500",
            displayName = "S&P 500 Index",
            assetClass = AssetClass.INDEX,
            yahooTicker = "^GSPC",
            krakenPair = null,
            frankfurterBase = null,
            frankfurterQuote = null,
            contractSize = 1.0,
            pipSize = 0.1,
            priceDecimals = 2,
            typicalRawSpreadPips = 0.4,
            typicalStandardSpreadPips = 0.8,
            rawCommissionPerLotRoundTurnUsd = 4.0
        )
    )

    fun findBySymbol(symbol: String): TradingInstrument =
        defaults.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) } ?: defaults.first()
}

data class Candle(
    val timestampEpochSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
)

data class MarketQuote(
    val symbol: String,
    val bid: Double,
    val ask: Double,
    val mid: Double,
    val spreadPips: Double,
    val change24hPct: Double,
    val high24h: Double,
    val low24h: Double,
    val sourceName: String,
    val updatedAtEpochMs: Long
)

data class MarketBundle(
    val instrument: TradingInstrument,
    val timeframe: Timeframe,
    val quote: MarketQuote,
    val candles: List<Candle>,
    val higherTimeframeCandles: List<Candle>,
    val sourceLabel: String,
    val fetchedAtEpochMs: Long
)

enum class PatternBias { BULLISH, BEARISH, NEUTRAL }

data class CandlestickPattern(
    val name: String,
    val bias: PatternBias,
    val candleIndex: Int,
    val description: String
)

enum class MarketCondition { BULLISH, BEARISH, NEUTRAL, VOLATILE }

data class TechnicalSnapshot(
    val currentPrice: Double,
    val ema9: Double,
    val ema21: Double,
    val ema50: Double,
    val ema200: Double,
    val sma20: Double,
    val sma50: Double,
    val rsi14: Double,
    val macdLine: Double,
    val macdSignal: Double,
    val macdHistogram: Double,
    val bbUpper: Double,
    val bbMiddle: Double,
    val bbLower: Double,
    val bbBandwidthPct: Double,
    val atr14: Double,
    val supportLevels: List<Double>,
    val resistanceLevels: List<Double>,
    val patterns: List<CandlestickPattern>,
    val marketCondition: MarketCondition,
    val trendScore: Int, // -100..+100
    val multiTimeframeBias: String,
    // Full series for chart rendering
    val ema9Series: List<Double?>,
    val ema21Series: List<Double?>,
    val ema50Series: List<Double?>,
    val bbUpperSeries: List<Double?>,
    val bbMiddleSeries: List<Double?>,
    val bbLowerSeries: List<Double?>,
    val rsiSeries: List<Double?>,
    val macdLineSeries: List<Double?>,
    val macdSignalSeries: List<Double?>,
    val macdHistSeries: List<Double?>,
    val atrSeries: List<Double?>
)

enum class EconomicImpact { HIGH, MEDIUM, LOW }

data class EconomicEvent(
    val title: String,
    val country: String,
    val impact: EconomicImpact,
    val dateIso: String,
    val forecast: String,
    val previous: String,
    val sourceLabel: String
)

data class BacktestConfig(
    val initialBalanceUsd: Double = 10_000.0,
    val fastEmaPeriod: Int = 9,
    val slowEmaPeriod: Int = 21,
    val rsiBuyMax: Double = 68.0,
    val rsiSellMin: Double = 32.0,
    val atrSlMultiplier: Double = 1.5,
    val atrTpMultiplier: Double = 2.5,
    val riskPerTradePct: Double = 1.0
)

data class BacktestTrade(
    val entryIndex: Int,
    val exitIndex: Int,
    val side: String,
    val entryPrice: Double,
    val exitPrice: Double,
    val netPnlUsd: Double,
    val exitReason: String
)

data class BacktestResult(
    val symbol: String,
    val timeframe: Timeframe,
    val totalTrades: Int,
    val winningTrades: Int,
    val losingTrades: Int,
    val winRatePct: Double,
    val profitFactor: Double,
    val totalReturnPct: Double,
    val maxDrawdownPct: Double,
    val finalBalanceUsd: Double,
    val equityCurve: List<Double>,
    val trades: List<BacktestTrade>
)

data class PositionSizingResult(
    val recommendedLots: Double,
    val riskAmountUsd: Double,
    val stopDistancePips: Double,
    val pipValuePerLotUsd: Double,
    val marginRequiredUsd: Double,
    val estimatedSpreadCostUsd: Double,
    val estimatedCommissionUsd: Double
)
