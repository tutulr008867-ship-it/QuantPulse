package com.example.domain.model

enum class AssetClass(val label: String, val shortCode: String) {
    FOREX("Forex", "FX"),
    METAL("Metals", "MTL"),
    ENERGY("Energy", "NRG"),
    CRYPTO("Crypto", "CRY");

    companion object {
        fun fromRaw(raw: String?): AssetClass =
            entries.firstOrNull { it.name == raw } ?: FOREX
    }
}

enum class Timeframe(
    val label: String,
    val binanceInterval: String,
    val yahooInterval: String,
    val yahooRange: String,
    val durationMs: Long
) {
    M1("1m", "1m", "1m", "1d", 60_000L),
    M5("5m", "5m", "5m", "5d", 300_000L),
    M15("15m", "15m", "15m", "5d", 900_000L),
    H1("1H", "1h", "1h", "1mo", 3_600_000L),
    H4("4H", "4h", "1h", "3mo", 14_400_000L),
    D1("1D", "1d", "1d", "6mo", 86_400_000L),
    W1("1W", "1w", "1wk", "2y", 604_800_000L);

    companion object {
        fun fromLabel(label: String?): Timeframe =
            entries.firstOrNull { it.label == label || it.name == label } ?: H1
    }
}

data class Candle(
    val timestampMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
) {
    val isBullish: Boolean get() = close >= open
}

enum class FeedStatus(val label: String) {
    LIVE("LIVE 24/7"),
    SYNCED("OPEN"),
    CLOSED("CLOSED"),
    CACHED("OFFLINE")
}

data class MarketInstrument(
    val symbol: String,
    val displayName: String,
    val assetClass: AssetClass,
    val binanceSymbol: String? = null,
    val yahooTicker: String,
    val decimals: Int,
    val unitLabel: String,
    val baseSeedPrice: Double,
    val livePrice: Double = baseSeedPrice,
    val prevPrice: Double = baseSeedPrice,
    val open24h: Double = baseSeedPrice,
    val high24h: Double = baseSeedPrice * 1.008,
    val low24h: Double = baseSeedPrice * 0.992,
    val volume24h: Double = 0.0,
    val feedStatus: FeedStatus = FeedStatus.SYNCED,
    val lastUpdatedMs: Long = System.currentTimeMillis()
) {
    val change24h: Double get() = livePrice - open24h
    val changePct24h: Double get() = if (open24h != 0.0) ((livePrice - open24h) / open24h) * 100.0 else 0.0
    val tickUp: Boolean get() = livePrice >= prevPrice
}

enum class NewsSentiment(val label: String) {
    BULLISH("BULLISH"),
    BEARISH("BEARISH"),
    NEUTRAL("NEUTRAL")
}

enum class NewsImpact(val label: String) {
    HIGH("HIGH IMPACT"),
    MEDIUM("MED IMPACT"),
    LOW("INFO")
}

data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val source: String,
    val publishedAtMs: Long,
    val url: String,
    val imageUrl: String? = null,
    val assetClass: AssetClass? = null,
    val sentiment: NewsSentiment = NewsSentiment.NEUTRAL,
    val impact: NewsImpact = NewsImpact.MEDIUM
)
