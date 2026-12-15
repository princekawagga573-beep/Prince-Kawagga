package com.example.data.network

import android.util.Log
import com.example.domain.model.Candle
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EconomicImpact
import com.example.domain.model.ExnessAccountType
import com.example.domain.model.MarketBundle
import com.example.domain.model.MarketQuote
import com.example.domain.model.Timeframe
import com.example.domain.model.TradingInstrument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

class MarketRepository(
    private val api: MarketApiService = NetworkModule.marketApi
) {
    suspend fun fetchMarketBundle(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        accountType: ExnessAccountType
    ): Result<MarketBundle> = withContext(Dispatchers.IO) {
        try {
            val htf = when (timeframe) {
                Timeframe.M5 -> Timeframe.M15
                Timeframe.M15 -> Timeframe.H1
                Timeframe.H1 -> Timeframe.D1
                Timeframe.D1 -> Timeframe.D1
            }

            coroutineScope {
                val primaryDeferred = async { fetchCandlesWithFallback(instrument, timeframe, accountType) }
                val htfDeferred = async {
                    if (htf == timeframe) null
                    else runCatching { fetchCandlesWithFallback(instrument, htf, accountType) }.getOrNull()
                }

                val (candles, quote, sourceName) = primaryDeferred.await()
                val htfCandles = htfDeferred.await()?.first ?: emptyList()

                Result.success(
                    MarketBundle(
                        instrument = instrument,
                        timeframe = timeframe,
                        quote = quote,
                        candles = candles,
                        higherTimeframeCandles = htfCandles,
                        sourceLabel = sourceName,
                        fetchedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch live market data for ${instrument.symbol}", e)
            Result.failure(e)
        }
    }

    suspend fun fetchQuickQuotes(
        instruments: List<TradingInstrument>,
        accountType: ExnessAccountType
    ): Map<String, MarketQuote> = withContext(Dispatchers.IO) {
        coroutineScope {
            instruments.map { inst ->
                async {
                    inst.symbol to runCatching {
                        val (_, quote, _) = fetchCandlesWithFallback(inst, Timeframe.H1, accountType)
                        quote
                    }.getOrNull()
                }
            }.mapNotNull { deferred ->
                val (sym, quote) = deferred.await()
                if (quote != null) sym to quote else null
            }.toMap()
        }
    }

    suspend fun fetchEconomicCalendar(): Result<List<EconomicEvent>> = withContext(Dispatchers.IO) {
        try {
            val raw = api.getRawUrl("https://nfs.faireconomy.media/ff_calendar_thisweek.json").string()
            val arr = JSONArray(raw)
            val events = mutableListOf<EconomicEvent>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) continue
                val impactRaw = obj.optString("impact", "Low").uppercase(Locale.US)
                val impact = when {
                    impactRaw.contains("HIGH") -> EconomicImpact.HIGH
                    impactRaw.contains("MED") -> EconomicImpact.MEDIUM
                    else -> EconomicImpact.LOW
                }
                events.add(
                    EconomicEvent(
                        title = title,
                        country = obj.optString("country", "USD"),
                        impact = impact,
                        dateIso = obj.optString("date", ""),
                        forecast = obj.optString("forecast", "—").ifBlank { "—" },
                        previous = obj.optString("previous", "—").ifBlank { "—" },
                        sourceLabel = "ForexFactory Live Feed"
                    )
                )
            }
            Result.success(events)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch live economic calendar", e)
            Result.failure(e)
        }
    }

    private suspend fun fetchCandlesWithFallback(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        accountType: ExnessAccountType
    ): Triple<List<Candle>, MarketQuote, String> {
        // 1. Primary: Yahoo Finance Chart API (Global Forex, Gold, Indices, Crypto)
        val yahooAttempt = runCatching {
            val json = api.getYahooChart(
                ticker = instrument.yahooTicker,
                interval = timeframe.yahooInterval,
                range = timeframe.yahooRange
            ).string()
            parseYahooChart(json, instrument, accountType)
        }
        if (yahooAttempt.isSuccess) {
            return yahooAttempt.getOrThrow()
        }

        // 2. Fallback for Crypto: Kraken Public REST API
        val krakenPair = instrument.krakenPair
        if (krakenPair != null) {
            val krakenAttempt = runCatching {
                fetchFromKraken(instrument, krakenPair, timeframe, accountType)
            }
            if (krakenAttempt.isSuccess) {
                return krakenAttempt.getOrThrow()
            }
        }

        // 3. Fallback for Forex: Frankfurter ECB API (daily historical rates)
        val base = instrument.frankfurterBase
        val quoteCcy = instrument.frankfurterQuote
        if (base != null && quoteCcy != null) {
            val frankfurterAttempt = runCatching {
                fetchFromFrankfurter(instrument, base, quoteCcy, accountType)
            }
            if (frankfurterAttempt.isSuccess) {
                return frankfurterAttempt.getOrThrow()
            }
        }

        throw yahooAttempt.exceptionOrNull()
            ?: IllegalStateException("Live market feeds unreachable for ${instrument.symbol}")
    }

    private fun parseYahooChart(
        rawJson: String,
        instrument: TradingInstrument,
        accountType: ExnessAccountType
    ): Triple<List<Candle>, MarketQuote, String> {
        val root = JSONObject(rawJson)
        val chart = root.getJSONObject("chart")
        val error = chart.optJSONObject("error")
        if (error != null) {
            throw IllegalStateException(error.optString("description", "Yahoo chart error"))
        }
        val result = chart.getJSONArray("result").getJSONObject(0)
        val meta = result.getJSONObject("meta")
        val timestamps = result.getJSONArray("timestamp")
        val quoteObj = result.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0)
        val opens = quoteObj.getJSONArray("open")
        val highs = quoteObj.getJSONArray("high")
        val lows = quoteObj.getJSONArray("low")
        val closes = quoteObj.getJSONArray("close")
        val volumes = quoteObj.optJSONArray("volume")

        val candles = mutableListOf<Candle>()
        for (i in 0 until timestamps.length()) {
            if (opens.isNull(i) || highs.isNull(i) || lows.isNull(i) || closes.isNull(i)) continue
            val o = opens.optDouble(i, Double.NaN)
            val h = highs.optDouble(i, Double.NaN)
            val l = lows.optDouble(i, Double.NaN)
            val c = closes.optDouble(i, Double.NaN)
            if (o.isNaN() || h.isNaN() || l.isNaN() || c.isNaN() || c <= 0.0) continue
            val v = if (volumes != null && !volumes.isNull(i)) volumes.optDouble(i, 0.0) else 0.0
            candles.add(
                Candle(
                    timestampEpochSec = timestamps.getLong(i),
                    open = o,
                    high = h,
                    low = l,
                    close = c,
                    volume = v
                )
            )
        }

        require(candles.isNotEmpty()) { "No valid OHLC candles returned for ${instrument.symbol}" }

        val livePrice = meta.optDouble("regularMarketPrice", candles.last().close)
            .let { if (it.isNaN() || it <= 0.0) candles.last().close else it }
        val prevClose = meta.optDouble("chartPreviousClose", candles.first().open)
            .let { if (it.isNaN() || it <= 0.0) candles.first().open else it }

        val spreadPips = when (accountType) {
            ExnessAccountType.RAW_SPREAD -> instrument.typicalRawSpreadPips
            ExnessAccountType.STANDARD -> instrument.typicalStandardSpreadPips
        }
        val halfSpreadPrice = (spreadPips * instrument.pipSize) / 2.0
        val bid = livePrice - halfSpreadPrice
        val ask = livePrice + halfSpreadPrice
        val changePct = if (prevClose > 0.0) ((livePrice - prevClose) / prevClose) * 100.0 else 0.0
        val recentSlice = candles.takeLast(24)

        val quote = MarketQuote(
            symbol = instrument.symbol,
            bid = bid,
            ask = ask,
            mid = livePrice,
            spreadPips = spreadPips,
            change24hPct = changePct,
            high24h = recentSlice.maxOf { it.high },
            low24h = recentSlice.minOf { it.low },
            sourceName = "Yahoo Finance Live",
            updatedAtEpochMs = System.currentTimeMillis()
        )
        return Triple(candles, quote, "Yahoo Finance Live")
    }

    private suspend fun fetchFromKraken(
        instrument: TradingInstrument,
        krakenPair: String,
        timeframe: Timeframe,
        accountType: ExnessAccountType
    ): Triple<List<Candle>, MarketQuote, String> {
        val ohlcRaw = api.getRawUrl(
            "https://api.kraken.com/0/public/OHLC?pair=$krakenPair&interval=${timeframe.krakenIntervalMinutes}"
        ).string()
        val tickerRaw = api.getRawUrl(
            "https://api.kraken.com/0/public/Ticker?pair=$krakenPair"
        ).string()

        val ohlcRoot = JSONObject(ohlcRaw).getJSONObject("result")
        val pairKey = ohlcRoot.keys().asSequence().first { it != "last" }
        val rows = ohlcRoot.getJSONArray(pairKey)
        val candles = mutableListOf<Candle>()
        for (i in 0 until rows.length()) {
            val row = rows.getJSONArray(i)
            candles.add(
                Candle(
                    timestampEpochSec = row.getLong(0),
                    open = row.getString(1).toDouble(),
                    high = row.getString(2).toDouble(),
                    low = row.getString(3).toDouble(),
                    close = row.getString(4).toDouble(),
                    volume = row.getString(6).toDouble()
                )
            )
        }
        require(candles.isNotEmpty()) { "Kraken returned empty OHLC" }

        val tickerRes = JSONObject(tickerRaw).getJSONObject("result")
        val tickerKey = tickerRes.keys().asSequence().first()
        val tObj = tickerRes.getJSONObject(tickerKey)
        val ask = tObj.getJSONArray("a").getString(0).toDouble()
        val bid = tObj.getJSONArray("b").getString(0).toDouble()
        val mid = (ask + bid) / 2.0
        val openToday = tObj.getString("o").toDouble()
        val changePct = if (openToday > 0.0) ((mid - openToday) / openToday) * 100.0 else 0.0
        val rawSpreadPips = max((ask - bid) / instrument.pipSize, instrument.typicalRawSpreadPips)
        val displaySpreadPips = if (accountType == ExnessAccountType.STANDARD) {
            max(rawSpreadPips, instrument.typicalStandardSpreadPips)
        } else rawSpreadPips
        val recentSlice = candles.takeLast(24)

        val quote = MarketQuote(
            symbol = instrument.symbol,
            bid = bid,
            ask = ask,
            mid = mid,
            spreadPips = displaySpreadPips,
            change24hPct = changePct,
            high24h = recentSlice.maxOf { it.high },
            low24h = recentSlice.minOf { it.low },
            sourceName = "Kraken Spot Live",
            updatedAtEpochMs = System.currentTimeMillis()
        )
        return Triple(candles, quote, "Kraken Spot Live")
    }

    private suspend fun fetchFromFrankfurter(
        instrument: TradingInstrument,
        base: String,
        quoteCcy: String,
        accountType: ExnessAccountType
    ): Triple<List<Candle>, MarketQuote, String> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val now = System.currentTimeMillis()
        val startMs = now - 90L * 24L * 3600L * 1000L
        val startStr = fmt.format(Date(startMs))
        val endStr = fmt.format(Date(now))
        val raw = api.getRawUrl("https://api.frankfurter.app/$startStr..$endStr?from=$base&to=$quoteCcy").string()
        val ratesObj = JSONObject(raw).getJSONObject("rates")
        val sortedDates = ratesObj.keys().asSequence().toList().sorted()
        val candles = mutableListOf<Candle>()
        var prevRate: Double? = null
        for (dateStr in sortedDates) {
            val rate = ratesObj.getJSONObject(dateStr).getDouble(quoteCcy)
            val open = prevRate ?: rate
            val high = maxOf(open, rate)
            val low = minOf(open, rate)
            val epochSec = (fmt.parse(dateStr)?.time ?: now) / 1000L
            candles.add(Candle(epochSec, open, high, low, rate, 0.0))
            prevRate = rate
        }
        require(candles.isNotEmpty()) { "Frankfurter returned no FX rates" }

        val live = candles.last().close
        val first = candles.first().close
        val spreadPips = if (accountType == ExnessAccountType.RAW_SPREAD) {
            instrument.typicalRawSpreadPips
        } else instrument.typicalStandardSpreadPips
        val halfSpread = (spreadPips * instrument.pipSize) / 2.0
        val quote = MarketQuote(
            symbol = instrument.symbol,
            bid = live - halfSpread,
            ask = live + halfSpread,
            mid = live,
            spreadPips = spreadPips,
            change24hPct = if (first > 0) ((live - first) / first) * 100.0 else 0.0,
            high24h = candles.takeLast(14).maxOf { it.high },
            low24h = candles.takeLast(14).minOf { it.low },
            sourceName = "ECB Frankfurter Live",
            updatedAtEpochMs = System.currentTimeMillis()
        )
        return Triple(candles, quote, "ECB Frankfurter Live")
    }

    companion object {
        private const val TAG = "MarketRepository"
    }
}
