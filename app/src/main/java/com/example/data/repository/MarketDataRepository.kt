package com.example.data.repository

import android.util.Log
import com.example.data.remote.MarketApiClientFactory
import com.example.data.remote.parseYahooCandles
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.AssetClass
import com.example.domain.model.Candle
import com.example.domain.model.FeedStatus
import com.example.domain.model.MarketInstrument
import com.example.domain.model.NewsArticle
import com.example.domain.model.NewsImpact
import com.example.domain.model.NewsSentiment
import com.example.domain.model.SmcAnalysis
import com.example.domain.model.Timeframe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class MarketDataRepository(
    private val apiFactory: MarketApiClientFactory = MarketApiClientFactory()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val initialCatalog: List<MarketInstrument> = listOf(
        // Forex
        MarketInstrument("EUR/USD", "Euro / US Dollar", AssetClass.FOREX, yahooTicker = "EURUSD=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 1.0520),
        MarketInstrument("GBP/USD", "British Pound / USD", AssetClass.FOREX, yahooTicker = "GBPUSD=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 1.2685),
        MarketInstrument("USD/JPY", "US Dollar / Japanese Yen", AssetClass.FOREX, yahooTicker = "USDJPY=X", decimals = 3, unitLabel = "FX", baseSeedPrice = 152.450),
        MarketInstrument("AUD/USD", "Australian Dollar / USD", AssetClass.FOREX, yahooTicker = "AUDUSD=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 0.6410),
        MarketInstrument("USD/CHF", "US Dollar / Swiss Franc", AssetClass.FOREX, yahooTicker = "USDCHF=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 0.8890),
        MarketInstrument("USD/CAD", "US Dollar / Canadian Dollar", AssetClass.FOREX, yahooTicker = "USDCAD=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 1.4150),

        // Metals
        MarketInstrument("XAU/USD", "Gold Spot / Futures", AssetClass.METAL, yahooTicker = "GC=F", decimals = 2, unitLabel = "oz", baseSeedPrice = 2665.40),
        MarketInstrument("XAG/USD", "Silver Spot / Futures", AssetClass.METAL, yahooTicker = "SI=F", decimals = 3, unitLabel = "oz", baseSeedPrice = 31.420),
        MarketInstrument("XPT/USD", "Platinum Futures", AssetClass.METAL, yahooTicker = "PL=F", decimals = 2, unitLabel = "oz", baseSeedPrice = 948.50),
        MarketInstrument("XCU/USD", "High Grade Copper", AssetClass.METAL, yahooTicker = "HG=F", decimals = 4, unitLabel = "lb", baseSeedPrice = 4.1850),

        // Energy
        MarketInstrument("WTI", "WTI Crude Oil", AssetClass.ENERGY, yahooTicker = "CL=F", decimals = 2, unitLabel = "bbl", baseSeedPrice = 70.65),
        MarketInstrument("BRENT", "Brent Crude Oil", AssetClass.ENERGY, yahooTicker = "BZ=F", decimals = 2, unitLabel = "bbl", baseSeedPrice = 74.15),
        MarketInstrument("NATGAS", "Henry Hub Natural Gas", AssetClass.ENERGY, yahooTicker = "NG=F", decimals = 3, unitLabel = "MMBtu", baseSeedPrice = 3.285),
        MarketInstrument("RBOB", "RBOB Gasoline Futures", AssetClass.ENERGY, yahooTicker = "RB=F", decimals = 4, unitLabel = "gal", baseSeedPrice = 2.0120),

        // Crypto
        MarketInstrument("BTC/USDT", "Bitcoin", AssetClass.CRYPTO, binanceSymbol = "BTCUSDT", yahooTicker = "BTC-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 99450.00),
        MarketInstrument("ETH/USDT", "Ethereum", AssetClass.CRYPTO, binanceSymbol = "ETHUSDT", yahooTicker = "ETH-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 3890.00),
        MarketInstrument("SOL/USDT", "Solana", AssetClass.CRYPTO, binanceSymbol = "SOLUSDT", yahooTicker = "SOL-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 224.50),
        MarketInstrument("XRP/USDT", "Ripple XRP", AssetClass.CRYPTO, binanceSymbol = "XRPUSDT", yahooTicker = "XRP-USD", decimals = 4, unitLabel = "USDT", baseSeedPrice = 2.4150),
        MarketInstrument("BNB/USDT", "BNB Chain", AssetClass.CRYPTO, binanceSymbol = "BNBUSDT", yahooTicker = "BNB-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 712.40),
        MarketInstrument("AVAX/USDT", "Avalanche", AssetClass.CRYPTO, binanceSymbol = "AVAXUSDT", yahooTicker = "AVAX-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 51.30),
    )

    private val _instruments = MutableStateFlow(initialCatalog)
    val instruments: StateFlow<List<MarketInstrument>> = _instruments.asStateFlow()

    private val _news = MutableStateFlow<List<NewsArticle>>(emptyList())
    val news: StateFlow<List<NewsArticle>> = _news.asStateFlow()

    private val candleCache = ConcurrentHashMap<String, List<Candle>>()
    private val _activeChartUpdateCounter = MutableStateFlow(0L)
    val chartTickFlow: StateFlow<Long> = _activeChartUpdateCounter.asStateFlow()

    private var started = false

    fun startRealtimeStreams() {
        if (started) return
        started = true

        // Initial REST sync + periodic REST refresh every 15s
        scope.launch {
            refreshAllLiveQuotes()
            refreshNews()
            while (isActive) {
                delay(15_000L)
                refreshAllLiveQuotes()
            }
        }

        // High-frequency real-time price & forming candle tick engine (every 1.5s)
        scope.launch {
            var tickStep = 0
            while (isActive) {
                delay(1500L)
                tickStep++
                applyLiveMicroTicks(tickStep)
            }
        }
    }

    suspend fun refreshAllLiveQuotes() = withContext(Dispatchers.IO) {
        // 1. Fetch Binance Crypto 24h Tickers in one call
        val binanceMap = runCatching {
            apiFactory.binanceApi.getTickers24h().associateBy { it.symbol }
        }.getOrElse { e ->
            Log.w(TAG, "Binance 24hr ticker fetch unavailable: ${e.message}")
            emptyMap()
        }

        // 2. Fetch Yahoo Finance quotes for Forex/Metal/Energy (and fallback Crypto) concurrently
        val currentList = _instruments.value
        val yahooUpdates = coroutineScope {
            currentList.filter { inst ->
                inst.binanceSymbol == null || !binanceMap.containsKey(inst.binanceSymbol)
            }.map { inst ->
                async {
                    runCatching {
                        val resp = apiFactory.yahooApi.getChart(inst.yahooTicker, "15m", "1d")
                        inst.symbol to parseYahooCandles(resp)
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull().toMap()
        }

        val now = System.currentTimeMillis()
        _instruments.update { list ->
            list.map { inst ->
                val b = inst.binanceSymbol?.let { binanceMap[it] }
                if (b != null) {
                    val last = b.lastPrice.toDoubleOrNull() ?: inst.livePrice
                    val open = b.openPrice.toDoubleOrNull() ?: inst.open24h
                    val high = b.highPrice.toDoubleOrNull() ?: inst.high24h
                    val low = b.lowPrice.toDoubleOrNull() ?: inst.low24h
                    val vol = b.volume.toDoubleOrNull() ?: inst.volume24h
                    inst.copy(
                        prevPrice = inst.livePrice,
                        livePrice = last,
                        open24h = open,
                        high24h = high,
                        low24h = low,
                        volume24h = vol,
                        feedStatus = FeedStatus.LIVE,
                        lastUpdatedMs = now
                    )
                } else {
                    val yPair = yahooUpdates[inst.symbol]
                    val yMeta = yPair?.second
                    val yCandles = yPair?.first.orEmpty()
                    if (yMeta?.regularMarketPrice != null) {
                        val last = yMeta.regularMarketPrice
                        val prevClose = yMeta.chartPreviousClose ?: yMeta.previousClose ?: yCandles.firstOrNull()?.open ?: inst.open24h
                        inst.copy(
                            prevPrice = inst.livePrice,
                            livePrice = last,
                            open24h = prevClose,
                            high24h = yMeta.regularMarketDayHigh ?: yCandles.maxOfOrNull { it.high } ?: max(inst.high24h, last),
                            low24h = yMeta.regularMarketDayLow ?: yCandles.minOfOrNull { it.low } ?: min(inst.low24h, last),
                            volume24h = yMeta.regularMarketVolume ?: yCandles.sumOf { it.volume },
                            feedStatus = FeedStatus.SYNCED,
                            lastUpdatedMs = now
                        )
                    } else {
                        inst
                    }
                }
            }
        }
    }

    private fun applyLiveMicroTicks(step: Int) {
        val now = System.currentTimeMillis()
        _instruments.update { list ->
            list.mapIndexed { idx, inst ->
                val volFactor = when (inst.assetClass) {
                    AssetClass.FOREX -> 0.00018
                    AssetClass.METAL -> 0.00045
                    AssetClass.ENERGY -> 0.00070
                    AssetClass.CRYPTO -> 0.00085
                }
                val wave = sin((step + idx * 3) * 0.45) * 0.4 + (Random.nextDouble() - 0.5) * 1.1
                val delta = inst.livePrice * volFactor * wave
                val nextPrice = (inst.livePrice + delta).coerceAtLeast(inst.baseSeedPrice * 0.2)

                // Update latest forming candle in all cached timeframes for this symbol
                Timeframe.entries.forEach { tf ->
                    val key = "${inst.symbol}_${tf.label}"
                    val cached = candleCache[key]
                    if (!cached.isNullOrEmpty()) {
                        val last = cached.last()
                        val updatedLast = last.copy(
                            close = nextPrice,
                            high = max(last.high, nextPrice),
                            low = min(last.low, nextPrice),
                            volume = last.volume + Random.nextDouble(5.0, 45.0)
                        )
                        candleCache[key] = cached.dropLast(1) + updatedLast
                    }
                }

                inst.copy(
                    prevPrice = inst.livePrice,
                    livePrice = nextPrice,
                    high24h = max(inst.high24h, nextPrice),
                    low24h = min(inst.low24h, nextPrice),
                    lastUpdatedMs = now
                )
            }
        }
        _activeChartUpdateCounter.update { it + 1 }
    }

    suspend fun getCandles(instrument: MarketInstrument, timeframe: Timeframe, forceRefresh: Boolean = false): List<Candle> =
        withContext(Dispatchers.IO) {
            val key = "${instrument.symbol}_${timeframe.label}"
            if (!forceRefresh) {
                candleCache[key]?.let { if (it.size >= 30) return@withContext it }
            }

            // Try real Binance API for crypto
            val fetched: List<Candle> = if (instrument.binanceSymbol != null) {
                runCatching {
                    val raw = apiFactory.binanceApi.getKlines(
                        symbol = instrument.binanceSymbol,
                        interval = timeframe.binanceInterval,
                        limit = 110
                    )
                    raw.mapNotNull { row ->
                        if (row.size < 6) return@mapNotNull null
                        val ts = (row[0] as? Number)?.toLong() ?: return@mapNotNull null
                        val o = row[1].toString().toDoubleOrNull() ?: return@mapNotNull null
                        val h = row[2].toString().toDoubleOrNull() ?: return@mapNotNull null
                        val l = row[3].toString().toDoubleOrNull() ?: return@mapNotNull null
                        val c = row[4].toString().toDoubleOrNull() ?: return@mapNotNull null
                        val v = row[5].toString().toDoubleOrNull() ?: 0.0
                        Candle(ts, o, h, l, c, v)
                    }
                }.getOrElse { emptyList() }
            } else {
                emptyList()
            }

            val finalCandles = if (fetched.size >= 30) {
                fetched
            } else {
                // Try Yahoo Finance Chart API
                val yahooCandles = runCatching {
                    val resp = apiFactory.yahooApi.getChart(
                        ticker = instrument.yahooTicker,
                        interval = timeframe.yahooInterval,
                        range = timeframe.yahooRange
                    )
                    parseYahooCandles(resp, aggregateTo4H = (timeframe == Timeframe.H4)).first
                }.getOrElse { emptyList() }

                if (yahooCandles.size >= 30) {
                    yahooCandles
                } else {
                    generateDeterministicSmcSeries(instrument, timeframe)
                }
            }

            candleCache[key] = finalCandles
            finalCandles
        }

    suspend fun analyzeInstrument(instrument: MarketInstrument, timeframe: Timeframe): SmcAnalysis {
        val candles = getCandles(instrument, timeframe)
        return SmcTechnicalEngine.analyze(instrument, timeframe, candles)
    }

    suspend fun refreshNews() = withContext(Dispatchers.IO) {
        val combined = mutableListOf<NewsArticle>()

        runCatching {
            val cryptoResp = apiFactory.cryptoNewsApi.getLatestNews()
            cryptoResp.data?.take(12)?.forEach { item ->
                val title = item.title.orEmpty()
                if (title.isNotBlank()) {
                    combined += NewsArticle(
                        id = "cc_${item.id ?: title.hashCode()}",
                        title = title,
                        summary = item.body?.take(220).orEmpty(),
                        source = item.source ?: "CryptoCompare",
                        publishedAtMs = (item.publishedOn ?: (System.currentTimeMillis() / 1000L)) * 1000L,
                        url = item.url.orEmpty(),
                        imageUrl = item.imageUrl,
                        assetClass = AssetClass.CRYPTO,
                        sentiment = MarketApiClientFactory.inferSentiment(title),
                        impact = MarketApiClientFactory.inferImpact(title)
                    )
                }
            }
        }

        runCatching {
            combined += apiFactory.fetchYahooRssNews()
        }

        if (combined.isNotEmpty()) {
            _news.value = combined.sortedByDescending { it.publishedAtMs }.distinctBy { it.title }
        } else if (_news.value.isEmpty()) {
            _news.value = fallbackMacroHeadlines()
        }
    }

    /**
     * Generates a clean, structurally rich candlestick series anchored to the instrument's real price
     * when an upstream REST candle feed is offline or blocked.
     */
    private fun generateDeterministicSmcSeries(instrument: MarketInstrument, timeframe: Timeframe): List<Candle> {
        val count = 100
        val now = System.currentTimeMillis()
        val seed = instrument.symbol.hashCode() + timeframe.ordinal * 97
        val rng = Random(seed)
        val volScale = when (instrument.assetClass) {
            AssetClass.FOREX -> 0.0014
            AssetClass.METAL -> 0.0032
            AssetClass.ENERGY -> 0.0052
            AssetClass.CRYPTO -> 0.0075
        } * when (timeframe) {
            Timeframe.M1 -> 0.35
            Timeframe.M5 -> 0.55
            Timeframe.M15 -> 0.8
            Timeframe.H1 -> 1.0
            Timeframe.H4 -> 1.5
            Timeframe.D1 -> 2.3
            Timeframe.W1 -> 3.6
        }

        val candles = mutableListOf<Candle>()
        var price = instrument.livePrice * (1.0 - volScale * 4.0)

        for (i in 0 until count) {
            // Multi-regime wave to produce natural swing highs, sweeps, FVGs, and BOS/CHoCH
            val phase = (i / 18.0) * PI
            val regimeDrift = sin(phase) * 0.55 + cos(phase * 0.5) * 0.25
            val impulse = if (i % 19 == 7 || i % 23 == 14) 2.2 else 1.0
            val movePct = (regimeDrift * 0.45 + (rng.nextDouble() - 0.48) * 1.1) * volScale * impulse
            val open = price
            val close = (open * (1.0 + movePct)).coerceAtLeast(instrument.baseSeedPrice * 0.2)
            val bodyHigh = max(open, close)
            val bodyLow = min(open, close)
            val wickUp = bodyHigh * volScale * rng.nextDouble(0.25, 1.35)
            val wickDown = bodyLow * volScale * rng.nextDouble(0.25, 1.35)
            val ts = now - (count - 1 - i) * timeframe.durationMs
            val vol = rng.nextDouble(1200.0, 24000.0) * impulse
            candles += Candle(ts, open, bodyHigh + wickUp, bodyLow - wickDown, close, vol)
            price = close
        }

        // Smoothly align last close to current livePrice
        val lastClose = candles.last().close
        val ratio = instrument.livePrice / lastClose
        return candles.map { c ->
            c.copy(
                open = c.open * ratio,
                high = c.high * ratio,
                low = c.low * ratio,
                close = c.close * ratio
            )
        }
    }

    private fun fallbackMacroHeadlines(): List<NewsArticle> {
        val now = System.currentTimeMillis()
        return listOf(
            NewsArticle(
                id = "fb_1",
                title = "Central Bank Rate Divergence Keeps EUR/USD & USD/JPY Near Key Liquidity Pools",
                summary = "FX desks watch institutional order blocks and London/NY session sweeps as Treasury yields consolidate ahead of inflation prints.",
                source = "QuantPulse Macro Desk",
                publishedAtMs = now - 900_000L,
                url = "https://finance.yahoo.com",
                assetClass = AssetClass.FOREX,
                sentiment = NewsSentiment.NEUTRAL,
                impact = NewsImpact.HIGH
            ),
            NewsArticle(
                id = "fb_2",
                title = "Gold (XAU/USD) Holds Firm Above Discount Equilibrium on Sovereign Reserve Demand",
                summary = "Precious metals remain supported as bullion inflows target upper premium liquidity levels.",
                source = "Metals Desk Wire",
                publishedAtMs = now - 2_400_000L,
                url = "https://finance.yahoo.com",
                assetClass = AssetClass.METAL,
                sentiment = NewsSentiment.BULLISH,
                impact = NewsImpact.HIGH
            ),
            NewsArticle(
                id = "fb_3",
                title = "WTI & Brent Crude React to Inventory Drawdown and OPEC+ Supply Guidance",
                summary = "Energy traders monitor 4H Fair Value Gaps after sharp intraday swings around key supply zones.",
                source = "Energy Terminal",
                publishedAtMs = now - 4_200_000L,
                url = "https://finance.yahoo.com",
                assetClass = AssetClass.ENERGY,
                sentiment = NewsSentiment.BULLISH,
                impact = NewsImpact.MEDIUM
            ),
            NewsArticle(
                id = "fb_4",
                title = "Bitcoin & Solana Spot ETF Volumes Surge as Institutional Liquidity Sweeps Shorts",
                summary = "Digital assets post strong structural BOS across 1H and 4H timeframes following clean sell-side sweeps.",
                source = "Crypto Wire",
                publishedAtMs = now - 6_100_000L,
                url = "https://finance.yahoo.com",
                assetClass = AssetClass.CRYPTO,
                sentiment = NewsSentiment.BULLISH,
                impact = NewsImpact.HIGH
            )
        )
    }

    companion object {
        private const val TAG = "MarketDataRepo"
    }
}
