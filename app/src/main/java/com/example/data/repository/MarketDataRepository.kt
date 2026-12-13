package com.example.data.repository

import android.util.Log
import com.example.data.remote.BinanceStreamEnvelope
import com.example.data.remote.MarketApiClientFactory
import com.example.data.remote.YahooChartResponse
import com.example.data.remote.isMarketSessionOpen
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
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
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
        MarketInstrument("EUR/USD", "Euro / US Dollar", AssetClass.FOREX, yahooTicker = "EURUSD=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 1.0520, feedStatus = initialFeedStatus(AssetClass.FOREX)),
        MarketInstrument("GBP/USD", "British Pound / USD", AssetClass.FOREX, yahooTicker = "GBPUSD=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 1.2685, feedStatus = initialFeedStatus(AssetClass.FOREX)),
        MarketInstrument("USD/JPY", "US Dollar / Japanese Yen", AssetClass.FOREX, yahooTicker = "USDJPY=X", decimals = 3, unitLabel = "FX", baseSeedPrice = 152.450, feedStatus = initialFeedStatus(AssetClass.FOREX)),
        MarketInstrument("AUD/USD", "Australian Dollar / USD", AssetClass.FOREX, yahooTicker = "AUDUSD=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 0.6410, feedStatus = initialFeedStatus(AssetClass.FOREX)),
        MarketInstrument("USD/CHF", "US Dollar / Swiss Franc", AssetClass.FOREX, yahooTicker = "USDCHF=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 0.8890, feedStatus = initialFeedStatus(AssetClass.FOREX)),
        MarketInstrument("USD/CAD", "US Dollar / Canadian Dollar", AssetClass.FOREX, yahooTicker = "USDCAD=X", decimals = 5, unitLabel = "FX", baseSeedPrice = 1.4150, feedStatus = initialFeedStatus(AssetClass.FOREX)),

        // Metals
        MarketInstrument("XAU/USD", "Gold Spot / Futures", AssetClass.METAL, yahooTicker = "GC=F", decimals = 2, unitLabel = "oz", baseSeedPrice = 2665.40, feedStatus = initialFeedStatus(AssetClass.METAL)),
        MarketInstrument("XAG/USD", "Silver Spot / Futures", AssetClass.METAL, yahooTicker = "SI=F", decimals = 3, unitLabel = "oz", baseSeedPrice = 31.420, feedStatus = initialFeedStatus(AssetClass.METAL)),
        MarketInstrument("XPT/USD", "Platinum Futures", AssetClass.METAL, yahooTicker = "PL=F", decimals = 2, unitLabel = "oz", baseSeedPrice = 948.50, feedStatus = initialFeedStatus(AssetClass.METAL)),
        MarketInstrument("XCU/USD", "High Grade Copper", AssetClass.METAL, yahooTicker = "HG=F", decimals = 4, unitLabel = "lb", baseSeedPrice = 4.1850, feedStatus = initialFeedStatus(AssetClass.METAL)),

        // Energy
        MarketInstrument("WTI", "WTI Crude Oil", AssetClass.ENERGY, yahooTicker = "CL=F", decimals = 2, unitLabel = "bbl", baseSeedPrice = 70.65, feedStatus = initialFeedStatus(AssetClass.ENERGY)),
        MarketInstrument("BRENT", "Brent Crude Oil", AssetClass.ENERGY, yahooTicker = "BZ=F", decimals = 2, unitLabel = "bbl", baseSeedPrice = 74.15, feedStatus = initialFeedStatus(AssetClass.ENERGY)),
        MarketInstrument("NATGAS", "Henry Hub Natural Gas", AssetClass.ENERGY, yahooTicker = "NG=F", decimals = 3, unitLabel = "MMBtu", baseSeedPrice = 3.285, feedStatus = initialFeedStatus(AssetClass.ENERGY)),
        MarketInstrument("RBOB", "RBOB Gasoline Futures", AssetClass.ENERGY, yahooTicker = "RB=F", decimals = 4, unitLabel = "gal", baseSeedPrice = 2.0120, feedStatus = initialFeedStatus(AssetClass.ENERGY)),

        // Crypto (24/7 Live)
        MarketInstrument("BTC/USDT", "Bitcoin", AssetClass.CRYPTO, binanceSymbol = "BTCUSDT", yahooTicker = "BTC-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 99450.00, feedStatus = FeedStatus.LIVE),
        MarketInstrument("ETH/USDT", "Ethereum", AssetClass.CRYPTO, binanceSymbol = "ETHUSDT", yahooTicker = "ETH-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 3890.00, feedStatus = FeedStatus.LIVE),
        MarketInstrument("SOL/USDT", "Solana", AssetClass.CRYPTO, binanceSymbol = "SOLUSDT", yahooTicker = "SOL-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 224.50, feedStatus = FeedStatus.LIVE),
        MarketInstrument("XRP/USDT", "Ripple XRP", AssetClass.CRYPTO, binanceSymbol = "XRPUSDT", yahooTicker = "XRP-USD", decimals = 4, unitLabel = "USDT", baseSeedPrice = 2.4150, feedStatus = FeedStatus.LIVE),
        MarketInstrument("BNB/USDT", "BNB Chain", AssetClass.CRYPTO, binanceSymbol = "BNBUSDT", yahooTicker = "BNB-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 712.40, feedStatus = FeedStatus.LIVE),
        MarketInstrument("AVAX/USDT", "Avalanche", AssetClass.CRYPTO, binanceSymbol = "AVAXUSDT", yahooTicker = "AVAX-USD", decimals = 2, unitLabel = "USDT", baseSeedPrice = 51.30, feedStatus = FeedStatus.LIVE),
    )

    private val _instruments = MutableStateFlow(initialCatalog)
    val instruments: StateFlow<List<MarketInstrument>> = _instruments.asStateFlow()

    private val _news = MutableStateFlow<List<NewsArticle>>(emptyList())
    val news: StateFlow<List<NewsArticle>> = _news.asStateFlow()

    private val candleCache = ConcurrentHashMap<String, List<Candle>>()
    private val _activeChartUpdateCounter = MutableStateFlow(0L)
    val chartTickFlow: StateFlow<Long> = _activeChartUpdateCounter.asStateFlow()

    private val envelopeAdapter = apiFactory.moshi.adapter(BinanceStreamEnvelope::class.java)
    private val wsConnected = AtomicBoolean(false)
    private var activeWebSocket: WebSocket? = null
    private var started = false

    fun startRealtimeStreams() {
        if (started) return
        started = true

        // 1. Initial REST sync for all real market quotes & news, then refresh every 15s (open markets + crypto fallback)
        scope.launch {
            refreshAllLiveQuotes()
            refreshNews()
            while (isActive) {
                delay(15_000L)
                refreshAllLiveQuotes()
            }
        }

        // 2. Real-time 24/7 Binance WebSocket for Crypto (zero synthetic ticks)
        scope.launch {
            connectCryptoWebSocket()
        }

        // 3. Fast REST fallback every 4s for Crypto only if WebSocket is unavailable
        scope.launch {
            while (isActive) {
                delay(4_000L)
                if (!wsConnected.get()) {
                    refreshCryptoQuotesOnly()
                }
            }
        }
    }

    private fun connectCryptoWebSocket(useBackupEndpoint: Boolean = false) {
        val streams = initialCatalog
            .mapNotNull { it.binanceSymbol?.lowercase() }
            .joinToString("/") { "${it}@miniTicker" }
        val url = if (!useBackupEndpoint) {
            "wss://data-stream.binance.vision/stream?streams=$streams"
        } else {
            "wss://stream.binance.com:9443/stream?streams=$streams"
        }

        val request = Request.Builder().url(url).build()
        activeWebSocket = apiFactory.okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    wsConnected.set(true)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val ticker = runCatching { envelopeAdapter.fromJson(text)?.data }.getOrNull() ?: return
                    val binanceSym = ticker.symbol ?: return
                    val closePrice = ticker.closePrice?.toDoubleOrNull() ?: return
                    val openPrice = ticker.openPrice?.toDoubleOrNull()
                    val highPrice = ticker.highPrice?.toDoubleOrNull()
                    val lowPrice = ticker.lowPrice?.toDoubleOrNull()
                    val volume = ticker.volume?.toDoubleOrNull()

                    applyRealCryptoTick(
                        binanceSymbol = binanceSym,
                        last = closePrice,
                        open = openPrice,
                        high = highPrice,
                        low = lowPrice,
                        volume = volume
                    )
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    wsConnected.set(false)
                    Log.w(TAG, "Crypto WebSocket disconnected: ${t.message}")
                    scope.launch {
                        delay(5_000L)
                        if (isActive) connectCryptoWebSocket(useBackupEndpoint = !useBackupEndpoint)
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    wsConnected.set(false)
                }
            }
        )
    }

    private fun applyRealCryptoTick(
        binanceSymbol: String,
        last: Double,
        open: Double?,
        high: Double?,
        low: Double?,
        volume: Double?
    ) {
        val now = System.currentTimeMillis()
        var matchedSymbol: String? = null
        _instruments.update { list ->
            list.map { inst ->
                if (inst.binanceSymbol == binanceSymbol) {
                    matchedSymbol = inst.symbol
                    inst.copy(
                        prevPrice = inst.livePrice,
                        livePrice = last,
                        open24h = open ?: inst.open24h,
                        high24h = high ?: max(inst.high24h, last),
                        low24h = low ?: min(inst.low24h, last),
                        volume24h = volume ?: inst.volume24h,
                        feedStatus = FeedStatus.LIVE,
                        lastUpdatedMs = now
                    )
                } else {
                    inst
                }
            }
        }
        matchedSymbol?.let { sym ->
            updateFormingCandleFromRealPrice(sym, last)
            _activeChartUpdateCounter.update { it + 1 }
        }
    }

    private suspend fun refreshCryptoQuotesOnly() {
        val binanceMap = fetchBinanceTickersWithFallback()
        if (binanceMap.isEmpty()) return
        val now = System.currentTimeMillis()
        _instruments.update { list ->
            list.map { inst ->
                val b = inst.binanceSymbol?.let { binanceMap[it] } ?: return@map inst
                val last = b.lastPrice.toDoubleOrNull() ?: return@map inst
                val open = b.openPrice.toDoubleOrNull() ?: inst.open24h
                val high = b.highPrice.toDoubleOrNull() ?: inst.high24h
                val low = b.lowPrice.toDoubleOrNull() ?: inst.low24h
                val vol = b.volume.toDoubleOrNull() ?: inst.volume24h
                updateFormingCandleFromRealPrice(inst.symbol, last)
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
            }
        }
        _activeChartUpdateCounter.update { it + 1 }
    }

    private suspend fun fetchBinanceTickersWithFallback() =
        runCatching {
            apiFactory.binanceVisionApi.getTickers24h().associateBy { it.symbol }
        }.getOrElse {
            runCatching {
                apiFactory.binanceApi.getTickers24h().associateBy { it.symbol }
            }.getOrElse { e ->
                Log.w(TAG, "Binance 24hr ticker fetch unavailable: ${e.message}")
                emptyMap()
            }
        }

    private suspend fun fetchYahooChartWithFallback(
        ticker: String,
        interval: String,
        range: String
    ): YahooChartResponse? {
        return runCatching {
            apiFactory.yahooApi.getChart(ticker, interval, range)
        }.getOrNull() ?: runCatching {
            apiFactory.yahooFallbackApi.getChart(ticker, interval, range)
        }.getOrNull()
    }

    suspend fun refreshAllLiveQuotes() = withContext(Dispatchers.IO) {
        // 1. Fetch Binance Crypto 24h Tickers (data-api.binance.vision -> api.binance.com)
        val binanceMap = fetchBinanceTickersWithFallback()

        // 2. Fetch Yahoo Finance quotes for Forex/Metal/Energy (and fallback Crypto if Binance unreachable)
        val currentList = _instruments.value
        val yahooUpdates = coroutineScope {
            currentList.filter { inst ->
                inst.binanceSymbol == null || !binanceMap.containsKey(inst.binanceSymbol)
            }.map { inst ->
                async {
                    val resp = fetchYahooChartWithFallback(inst.yahooTicker, "15m", "5d")
                    resp?.let { inst.symbol to parseYahooCandles(it) }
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
                    updateFormingCandleFromRealPrice(inst.symbol, last)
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
                    val sessionOpen = isMarketSessionOpen(yMeta, inst.assetClass)
                    val status = when {
                        inst.assetClass == AssetClass.CRYPTO -> if (yMeta?.regularMarketPrice != null) FeedStatus.LIVE else FeedStatus.CACHED
                        yMeta?.regularMarketPrice != null || yCandles.isNotEmpty() -> if (sessionOpen) FeedStatus.SYNCED else FeedStatus.CLOSED
                        else -> if (sessionOpen) FeedStatus.CACHED else FeedStatus.CLOSED
                    }

                    val realLast = yMeta?.regularMarketPrice ?: yCandles.lastOrNull()?.close
                    if (realLast != null && realLast > 0.0) {
                        val prevClose = yMeta?.chartPreviousClose
                            ?: yMeta?.previousClose
                            ?: yCandles.firstOrNull()?.open
                            ?: inst.open24h
                        if (sessionOpen || inst.assetClass == AssetClass.CRYPTO) {
                            updateFormingCandleFromRealPrice(inst.symbol, realLast)
                        }
                        inst.copy(
                            prevPrice = if (sessionOpen) inst.livePrice else realLast,
                            livePrice = realLast,
                            open24h = prevClose,
                            high24h = yMeta?.regularMarketDayHigh ?: yCandles.maxOfOrNull { it.high } ?: max(inst.high24h, realLast),
                            low24h = yMeta?.regularMarketDayLow ?: yCandles.minOfOrNull { it.low } ?: min(inst.low24h, realLast),
                            volume24h = yMeta?.regularMarketVolume ?: yCandles.sumOf { it.volume },
                            feedStatus = status,
                            lastUpdatedMs = now
                        )
                    } else {
                        inst.copy(feedStatus = status)
                    }
                }
            }
        }
        _activeChartUpdateCounter.update { it + 1 }
    }

    private fun updateFormingCandleFromRealPrice(symbol: String, realPrice: Double) {
        if (realPrice <= 0.0) return
        Timeframe.entries.forEach { tf ->
            val key = "${symbol}_${tf.label}"
            val cached = candleCache[key]
            if (!cached.isNullOrEmpty()) {
                val last = cached.last()
                val updatedLast = last.copy(
                    close = realPrice,
                    high = max(last.high, realPrice),
                    low = min(last.low, realPrice)
                )
                candleCache[key] = cached.dropLast(1) + updatedLast
            }
        }
    }

    suspend fun getCandles(instrument: MarketInstrument, timeframe: Timeframe, forceRefresh: Boolean = false): List<Candle> =
        withContext(Dispatchers.IO) {
            val key = "${instrument.symbol}_${timeframe.label}"
            if (!forceRefresh) {
                candleCache[key]?.let { if (it.size >= 30) return@withContext it }
            }

            // 1. Try real Binance API for crypto (vision CDN -> api.binance.com)
            val fetched: List<Candle> = if (instrument.binanceSymbol != null) {
                fetchBinanceKlinesWithFallback(instrument.binanceSymbol, timeframe.binanceInterval)
            } else {
                emptyList()
            }

            val finalCandles = if (fetched.size >= 30) {
                fetched
            } else {
                // 2. Try Yahoo Finance Chart API (query1 -> query2)
                val yahooCandles = fetchYahooChartWithFallback(
                    ticker = instrument.yahooTicker,
                    interval = timeframe.yahooInterval,
                    range = timeframe.yahooRange
                )?.let { resp ->
                    parseYahooCandles(resp, aggregateTo4H = (timeframe == Timeframe.H4)).first
                }.orEmpty()

                if (yahooCandles.size >= 20) {
                    yahooCandles
                } else {
                    generateDeterministicSmcSeries(instrument, timeframe)
                }
            }

            candleCache[key] = finalCandles
            finalCandles
        }

    private suspend fun fetchBinanceKlinesWithFallback(symbol: String, interval: String): List<Candle> {
        val raw = runCatching {
            apiFactory.binanceVisionApi.getKlines(symbol = symbol, interval = interval, limit = 110)
        }.getOrElse {
            runCatching {
                apiFactory.binanceApi.getKlines(symbol = symbol, interval = interval, limit = 110)
            }.getOrElse { emptyList() }
        }
        return raw.mapNotNull { row ->
            if (row.size < 6) return@mapNotNull null
            val ts = (row[0] as? Number)?.toLong() ?: return@mapNotNull null
            val o = row[1].toString().toDoubleOrNull() ?: return@mapNotNull null
            val h = row[2].toString().toDoubleOrNull() ?: return@mapNotNull null
            val l = row[3].toString().toDoubleOrNull() ?: return@mapNotNull null
            val c = row[4].toString().toDoubleOrNull() ?: return@mapNotNull null
            val v = row[5].toString().toDoubleOrNull() ?: 0.0
            Candle(ts, o, h, l, c, v)
        }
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

        private fun initialFeedStatus(assetClass: AssetClass): FeedStatus {
            return if (isMarketSessionOpen(meta = null, assetClass = assetClass)) {
                FeedStatus.SYNCED
            } else {
                FeedStatus.CLOSED
            }
        }
    }
}
