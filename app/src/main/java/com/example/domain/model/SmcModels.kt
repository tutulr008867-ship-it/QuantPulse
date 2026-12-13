package com.example.domain.model

enum class Direction {
    BULLISH,
    BEARISH
}

enum class ZoneType(val label: String, val actionHint: String) {
    DISCOUNT("DISCOUNT", "Potential Buy Area"),
    EQUILIBRIUM("EQUILIBRIUM", "Fair Value Equilibrium"),
    PREMIUM("PREMIUM", "Potential Sell Area")
}

enum class StructureKind(val label: String) {
    BOS("BOS"),
    CHOCH("CHoCH")
}

enum class SignalDirection(val label: String) {
    STRONG_BUY("STRONG BUY"),
    BUY("BUY"),
    NEUTRAL("NEUTRAL"),
    SELL("SELL"),
    STRONG_SELL("STRONG SELL")
}

data class OrderBlock(
    val id: String,
    val direction: Direction,
    val startIdx: Int,
    val endIdx: Int,
    val topPrice: Double,
    val bottomPrice: Double,
    val mitigated: Boolean,
    val strengthScore: Int
) {
    val midpoint: Double get() = (topPrice + bottomPrice) / 2.0
}

data class FairValueGap(
    val id: String,
    val direction: Direction,
    val startIdx: Int,
    val endIdx: Int,
    val topPrice: Double,
    val bottomPrice: Double,
    val mitigated: Boolean,
    val mitigationPct: Float
) {
    val midpoint: Double get() = (topPrice + bottomPrice) / 2.0
}

data class LiquiditySweep(
    val id: String,
    val direction: Direction, // BULLISH = swept Sell-Side Liquidity (lows) & reversed up; BEARISH = swept Buy-Side Liquidity (highs) & reversed down
    val candleIdx: Int,
    val sweptSwingIdx: Int,
    val poolPrice: Double,
    val extremeWick: Double,
    val closePrice: Double,
    val label: String
)

data class StructureBreak(
    val id: String,
    val kind: StructureKind,
    val direction: Direction,
    val pivotIdx: Int,
    val breakIdx: Int,
    val levelPrice: Double
)

data class PremiumDiscountZone(
    val swingHigh: Double,
    val swingLow: Double,
    val equilibrium: Double,
    val oteLow: Double,   // 0.618 retracement for bullish / 0.382
    val oteHigh: Double,  // 0.786 retracement
    val currentPricePct: Float, // 0f = swingLow, 100f = swingHigh
    val currentZone: ZoneType
)

data class IndicatorSeries(
    val rsi14: List<Double?>,
    val ema20: List<Double?>,
    val ema50: List<Double?>,
    val macdLine: List<Double?>,
    val macdSignal: List<Double?>,
    val macdHistogram: List<Double?>,
    val obv: List<Double> = emptyList()
) {
    val latestRsi: Double get() = rsi14.lastOrNull { it != null } ?: 50.0
    val latestEma20: Double? get() = ema20.lastOrNull { it != null }
    val latestEma50: Double? get() = ema50.lastOrNull { it != null }
    val latestMacdHist: Double get() = macdHistogram.lastOrNull { it != null } ?: 0.0
    val latestObv: Double get() = obv.lastOrNull() ?: 0.0
}

data class SmcOverlayConfig(
    val showOrderBlocks: Boolean = true,
    val showFvg: Boolean = true,
    val showLiquiditySweeps: Boolean = true,
    val showBosChoch: Boolean = true,
    val showPremiumDiscount: Boolean = true,
    val showEma: Boolean = true,
    val showRsiPane: Boolean = true,
    val showMacdPane: Boolean = true,
    val showObvPane: Boolean = false,
    val showVolumePane: Boolean = true
)

data class SmcAnalysis(
    val symbol: String,
    val timeframe: Timeframe,
    val candles: List<Candle>,
    val orderBlocks: List<OrderBlock>,
    val fvgs: List<FairValueGap>,
    val sweeps: List<LiquiditySweep>,
    val structureBreaks: List<StructureBreak>,
    val premiumDiscount: PremiumDiscountZone,
    val indicators: IndicatorSeries,
    val trendBias: Direction
)

data class TradeSignal(
    val id: String,
    val symbol: String,
    val assetClass: AssetClass,
    val timeframe: Timeframe,
    val direction: SignalDirection,
    val confidence: Int,
    val currentPrice: Double,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit1: Double,
    val takeProfit2: Double,
    val riskReward: Double,
    val zone: ZoneType,
    val zonePct: Float,
    val rsi: Double,
    val latestStructureLabel: String,
    val activeBadges: List<String>,
    val reasons: List<String>,
    val generatedAtMs: Long = System.currentTimeMillis()
)

data class MultiTimeframeRow(
    val timeframe: Timeframe,
    val direction: SignalDirection,
    val zone: ZoneType,
    val zonePct: Float,
    val rsi: Double,
    val structureSummary: String,
    val fvgCount: Int,
    val sweepCount: Int
)
