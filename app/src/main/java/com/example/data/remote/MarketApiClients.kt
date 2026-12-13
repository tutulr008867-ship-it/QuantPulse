package com.example.data.remote

import android.util.Xml
import com.example.domain.model.AssetClass
import com.example.domain.model.Candle
import com.example.domain.model.NewsArticle
import com.example.domain.model.NewsImpact
import com.example.domain.model.NewsSentiment
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

// ---- Binance Public Market Data API ----

@JsonClass(generateAdapter = true)
data class BinanceTicker24hDto(
    val symbol: String,
    val lastPrice: String,
    val openPrice: String,
    val highPrice: String,
    val lowPrice: String,
    val volume: String,
)

@JsonClass(generateAdapter = true)
data class BinanceStreamEnvelope(
    val stream: String? = null,
    val data: BinanceMiniTickerDto? = null
)

@JsonClass(generateAdapter = true)
data class BinanceMiniTickerDto(
    @Json(name = "s") val symbol: String? = null,
    @Json(name = "c") val closePrice: String? = null,
    @Json(name = "o") val openPrice: String? = null,
    @Json(name = "h") val highPrice: String? = null,
    @Json(name = "l") val lowPrice: String? = null,
    @Json(name = "v") val volume: String? = null,
)

interface BinanceApiService {
    @GET("api/v3/ticker/24hr")
    suspend fun getTickers24h(): List<BinanceTicker24hDto>

    @GET("api/v3/klines")
    suspend fun getKlines(
        @Query("symbol") symbol: String,
        @Query("interval") interval: String,
        @Query("limit") limit: Int = 110
    ): List<List<Any>>
}

// ---- Yahoo Finance Chart API (Forex, Metals, Energy) ----

@JsonClass(generateAdapter = true)
data class YahooChartResponse(val chart: YahooChartBlock?)

@JsonClass(generateAdapter = true)
data class YahooChartBlock(val result: List<YahooChartResult>?)

@JsonClass(generateAdapter = true)
data class YahooChartResult(
    val meta: YahooChartMeta?,
    val timestamp: List<Long>?,
    val indicators: YahooIndicators?
)

@JsonClass(generateAdapter = true)
data class YahooTradingPeriod(
    val start: Long? = null,
    val end: Long? = null
)

@JsonClass(generateAdapter = true)
data class YahooTradingPeriods(
    val pre: YahooTradingPeriod? = null,
    val regular: YahooTradingPeriod? = null,
    val post: YahooTradingPeriod? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartMeta(
    val regularMarketPrice: Double? = null,
    val chartPreviousClose: Double? = null,
    val previousClose: Double? = null,
    val regularMarketDayHigh: Double? = null,
    val regularMarketDayLow: Double? = null,
    val regularMarketVolume: Double? = null,
    val regularMarketTime: Long? = null,
    val marketState: String? = null,
    val currentTradingPeriod: YahooTradingPeriods? = null
)

@JsonClass(generateAdapter = true)
data class YahooIndicators(val quote: List<YahooQuote>?)

@JsonClass(generateAdapter = true)
data class YahooQuote(
    val open: List<Double?>?,
    val high: List<Double?>?,
    val low: List<Double?>?,
    val close: List<Double?>?,
    val volume: List<Double?>?
)

interface YahooFinanceApiService {
    @GET("v8/finance/chart/{ticker}")
    suspend fun getChart(
        @Path("ticker") ticker: String,
        @Query("interval") interval: String,
        @Query("range") range: String
    ): YahooChartResponse
}

// ---- CryptoCompare Public News API ----

@JsonClass(generateAdapter = true)
data class CryptoCompareNewsResponse(
    @Json(name = "Data") val data: List<CryptoCompareNewsItem>?
)

@JsonClass(generateAdapter = true)
data class CryptoCompareNewsItem(
    val id: String?,
    val title: String?,
    val body: String?,
    val source: String?,
    @Json(name = "published_on") val publishedOn: Long?,
    val url: String?,
    @Json(name = "imageurl") val imageUrl: String?,
    val categories: String?
)

interface CryptoNewsApiService {
    @GET("data/v2/news/")
    suspend fun getLatestNews(
        @Query("lang") lang: String = "EN"
    ): CryptoCompareNewsResponse
}

class MarketApiClientFactory {

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "application/json, text/plain, */*")
                .build()
            chain.proceed(req)
        }
        .build()

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // Binance public market-data CDN (does not geo-block like api.binance.com)
    val binanceVisionApi: BinanceApiService = Retrofit.Builder()
        .baseUrl("https://data-api.binance.vision/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(BinanceApiService::class.java)

    val binanceApi: BinanceApiService = Retrofit.Builder()
        .baseUrl("https://api.binance.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(BinanceApiService::class.java)

    val yahooApi: YahooFinanceApiService = Retrofit.Builder()
        .baseUrl("https://query1.finance.yahoo.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YahooFinanceApiService::class.java)

    val yahooFallbackApi: YahooFinanceApiService = Retrofit.Builder()
        .baseUrl("https://query2.finance.yahoo.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YahooFinanceApiService::class.java)

    val cryptoNewsApi: CryptoNewsApiService = Retrofit.Builder()
        .baseUrl("https://min-api.cryptocompare.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(CryptoNewsApiService::class.java)

    suspend fun fetchYahooRssNews(): List<NewsArticle> = withContext(Dispatchers.IO) {
        val url = "https://feeds.finance.yahoo.com/rss/2.0/headline?s=GC=F,CL=F,EURUSD=X,SI=F,NG=F&region=US&lang=en-US"
        val request = Request.Builder().url(url).build()
        val body = okHttpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            resp.body?.string().orEmpty()
        }
        if (body.isBlank()) return@withContext emptyList()
        parseRssXml(body)
    }

    private fun parseRssXml(xml: String): List<NewsArticle> {
        val articles = mutableListOf<NewsArticle>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        var event = parser.eventType
        var inItem = false
        var title = ""
        var link = ""
        var desc = ""
        var pubDate = ""
        var guid = ""

        val dateFmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase(Locale.US)) {
                        "item" -> {
                            inItem = true
                            title = ""; link = ""; desc = ""; pubDate = ""; guid = ""
                        }
                        "title" -> if (inItem) title = parser.nextText().trim()
                        "link" -> if (inItem) link = parser.nextText().trim()
                        "description" -> if (inItem) desc = parser.nextText().replace(Regex("<[^>]*>"), "").trim()
                        "pubdate" -> if (inItem) pubDate = parser.nextText().trim()
                        "guid" -> if (inItem) guid = parser.nextText().trim()
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true) && inItem) {
                        inItem = false
                        if (title.isNotBlank()) {
                            val ts = runCatching { dateFmt.parse(pubDate)?.time }.getOrNull() ?: System.currentTimeMillis()
                            val cat = inferAssetClass(title + " " + desc)
                            articles += NewsArticle(
                                id = guid.ifBlank { title.hashCode().toString() },
                                title = title,
                                summary = desc.ifBlank { title }.take(220),
                                source = "Yahoo Finance Wire",
                                publishedAtMs = ts,
                                url = link,
                                assetClass = cat,
                                sentiment = inferSentiment(title),
                                impact = inferImpact(title)
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return articles.take(20)
    }

    companion object {
        fun inferAssetClass(text: String): AssetClass {
            val t = text.lowercase(Locale.US)
            return when {
                t.contains("gold") || t.contains("silver") || t.contains("xau") || t.contains("platinum") || t.contains("copper") -> AssetClass.METAL
                t.contains("oil") || t.contains("crude") || t.contains("wti") || t.contains("brent") || t.contains("gas") || t.contains("opec") || t.contains("energy") -> AssetClass.ENERGY
                t.contains("bitcoin") || t.contains("btc") || t.contains("eth") || t.contains("crypto") || t.contains("solana") || t.contains("xrp") -> AssetClass.CRYPTO
                else -> AssetClass.FOREX
            }
        }

        fun inferSentiment(text: String): NewsSentiment {
            val t = text.lowercase(Locale.US)
            val bullWords = listOf("surge", "rally", "gain", "rise", "jump", "high", "bull", "soar", "breakout", "boost")
            val bearWords = listOf("drop", "fall", "plunge", "slip", "decline", "bear", "crash", "cut", "slump", "fear")
            val bull = bullWords.count { t.contains(it) }
            val bear = bearWords.count { t.contains(it) }
            return when {
                bull > bear -> NewsSentiment.BULLISH
                bear > bull -> NewsSentiment.BEARISH
                else -> NewsSentiment.NEUTRAL
            }
        }

        fun inferImpact(text: String): NewsImpact {
            val t = text.lowercase(Locale.US)
            return if (t.contains("fed") || t.contains("cpi") || t.contains("rate") || t.contains("opec") || t.contains("etf") || t.contains("inflation") || t.contains("jobs")) {
                NewsImpact.HIGH
            } else {
                NewsImpact.MEDIUM
            }
        }
    }
}

fun isMarketSessionOpen(
    meta: YahooChartMeta?,
    assetClass: AssetClass,
    nowEpochSec: Long = System.currentTimeMillis() / 1000L
): Boolean {
    if (assetClass == AssetClass.CRYPTO) return true

    // 1. Check UTC weekend / CME maintenance schedule
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = nowEpochSec * 1000L
    }
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val hourUtc = cal.get(Calendar.HOUR_OF_DAY)

    val isWeekendClosed = when (dayOfWeek) {
        Calendar.SATURDAY -> true
        Calendar.FRIDAY -> hourUtc >= 22
        Calendar.SUNDAY -> if (assetClass == AssetClass.FOREX) hourUtc < 22 else hourUtc < 23
        else -> (assetClass == AssetClass.METAL || assetClass == AssetClass.ENERGY) && hourUtc == 22
    }
    if (isWeekendClosed) return false

    // 2. Also verify against Yahoo's reported trading period & market state when available
    if (meta != null) {
        val state = meta.marketState?.uppercase(Locale.US)
        if (state == "CLOSED" || state == "POSTPOST" || state == "PREPRE") return false
        val regular = meta.currentTradingPeriod?.regular
        if (regular?.start != null && regular.end != null && nowEpochSec !in regular.start..regular.end) {
            return false
        }
        val lastTrade = meta.regularMarketTime
        if (lastTrade != null && (nowEpochSec - lastTrade) > 1800L) {
            return false
        }
    }
    return true
}

fun parseYahooCandles(resp: YahooChartResponse, aggregateTo4H: Boolean = false): Pair<List<Candle>, YahooChartMeta?> {
    val result = resp.chart?.result?.firstOrNull() ?: return emptyList<Candle>() to null
    val timestamps = result.timestamp ?: return emptyList<Candle>() to result.meta
    val quote = result.indicators?.quote?.firstOrNull() ?: return emptyList<Candle>() to result.meta
    val opens = quote.open ?: emptyList()
    val highs = quote.high ?: emptyList()
    val lows = quote.low ?: emptyList()
    val closes = quote.close ?: emptyList()
    val volumes = quote.volume ?: emptyList()

    val raw = mutableListOf<Candle>()
    for (i in timestamps.indices) {
        val o = opens.getOrNull(i) ?: continue
        val h = highs.getOrNull(i) ?: continue
        val l = lows.getOrNull(i) ?: continue
        val c = closes.getOrNull(i) ?: continue
        val v = volumes.getOrNull(i) ?: 0.0
        if (o > 0 && h > 0 && l > 0 && c > 0) {
            raw += Candle(
                timestampMs = timestamps[i] * 1000L,
                open = o,
                high = h,
                low = l,
                close = c,
                volume = v
            )
        }
    }

    if (!aggregateTo4H || raw.size < 8) return raw.takeLast(110) to result.meta

    val grouped = raw.chunked(4).map { chunk ->
        Candle(
            timestampMs = chunk.first().timestampMs,
            open = chunk.first().open,
            high = chunk.maxOf { it.high },
            low = chunk.minOf { it.low },
            close = chunk.last().close,
            volume = chunk.sumOf { it.volume }
        )
    }
    return grouped.takeLast(110) to result.meta
}
