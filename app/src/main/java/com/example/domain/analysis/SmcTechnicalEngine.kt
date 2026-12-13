package com.example.domain.analysis

import com.example.domain.model.Candle
import com.example.domain.model.Direction
import com.example.domain.model.FairValueGap
import com.example.domain.model.IndicatorSeries
import com.example.domain.model.LiquiditySweep
import com.example.domain.model.MarketInstrument
import com.example.domain.model.MultiTimeframeRow
import com.example.domain.model.OrderBlock
import com.example.domain.model.PremiumDiscountZone
import com.example.domain.model.SignalDirection
import com.example.domain.model.SmcAnalysis
import com.example.domain.model.StructureBreak
import com.example.domain.model.StructureKind
import com.example.domain.model.Timeframe
import com.example.domain.model.TradeSignal
import com.example.domain.model.ZoneType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object SmcTechnicalEngine {

    private data class SwingPoint(
        val index: Int,
        val price: Double,
        val isHigh: Boolean
    )

    fun analyze(
        instrument: MarketInstrument,
        timeframe: Timeframe,
        candles: List<Candle>
    ): SmcAnalysis {
        if (candles.size < 15) {
            val lastPrice = candles.lastOrNull()?.close ?: instrument.livePrice
            return SmcAnalysis(
                symbol = instrument.symbol,
                timeframe = timeframe,
                candles = candles,
                orderBlocks = emptyList(),
                fvgs = emptyList(),
                sweeps = emptyList(),
                structureBreaks = emptyList(),
                premiumDiscount = PremiumDiscountZone(
                    swingHigh = lastPrice * 1.01,
                    swingLow = lastPrice * 0.99,
                    equilibrium = lastPrice,
                    oteLow = lastPrice * 0.994,
                    oteHigh = lastPrice * 0.997,
                    currentPricePct = 50f,
                    currentZone = ZoneType.EQUILIBRIUM
                ),
                indicators = IndicatorSeries(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
                trendBias = Direction.BULLISH
            )
        }

        val atr = computeAtr(candles, period = 14)
        val swings = detectSwings(candles, lookback = 3)
        val (structureBreaks, trendBias) = detectStructureBreaks(candles, swings)
        val fvgs = detectFairValueGaps(candles, atr)
        val orderBlocks = detectOrderBlocks(candles, structureBreaks, fvgs, atr)
        val sweeps = detectLiquiditySweeps(candles, swings)
        val premiumDiscount = computePremiumDiscount(candles)
        val indicators = computeIndicators(candles)

        return SmcAnalysis(
            symbol = instrument.symbol,
            timeframe = timeframe,
            candles = candles,
            orderBlocks = orderBlocks,
            fvgs = fvgs,
            sweeps = sweeps,
            structureBreaks = structureBreaks,
            premiumDiscount = premiumDiscount,
            indicators = indicators,
            trendBias = trendBias
        )
    }

    fun generateSignal(
        instrument: MarketInstrument,
        analysis: SmcAnalysis
    ): TradeSignal {
        val candles = analysis.candles
        val currentPrice = candles.lastOrNull()?.close ?: instrument.livePrice
        val atr = computeAtr(candles, 14).coerceAtLeast(currentPrice * 0.0015)
        val zone = analysis.premiumDiscount

        var bullScore = 0
        var bearScore = 0
        val bullReasons = mutableListOf<String>()
        val bearReasons = mutableListOf<String>()
        val badges = mutableListOf<String>()

        // 1. Premium & Discount Zone (28 pts max)
        when (zone.currentZone) {
            ZoneType.DISCOUNT -> {
                val depthPts = if (zone.currentPricePct <= 28f) 28 else 20
                bullScore += depthPts
                bullReasons += "Price in Discount Zone (${zone.currentPricePct.roundToInt()}% of range) — ideal buying area"
                badges += "DISCOUNT ${zone.currentPricePct.roundToInt()}%"
            }
            ZoneType.PREMIUM -> {
                val depthPts = if (zone.currentPricePct >= 72f) 28 else 20
                bearScore += depthPts
                bearReasons += "Price in Premium Zone (${zone.currentPricePct.roundToInt()}% of range) — ideal selling area"
                badges += "PREMIUM ${zone.currentPricePct.roundToInt()}%"
            }
            ZoneType.EQUILIBRIUM -> {
                badges += "EQ 50%"
            }
        }

        // 2. BOS / CHoCH Market Structure (24 pts max)
        val latestBreak = analysis.structureBreaks.lastOrNull()
        if (latestBreak != null) {
            val isRecent = (candles.lastIndex - latestBreak.breakIdx) <= 22
            val pts = if (latestBreak.kind == StructureKind.CHOCH) 24 else 18
            val recencyBonus = if (isRecent) 4 else 0
            if (latestBreak.direction == Direction.BULLISH) {
                bullScore += pts + recencyBonus
                bullReasons += "${latestBreak.kind.label} Bullish break at ${formatPrice(latestBreak.levelPrice, instrument.decimals)}"
                badges += "${latestBreak.kind.label} ↑"
            } else {
                bearScore += pts + recencyBonus
                bearReasons += "${latestBreak.kind.label} Bearish break at ${formatPrice(latestBreak.levelPrice, instrument.decimals)}"
                badges += "${latestBreak.kind.label} ↓"
            }
        }

        // 3. Liquidity Sweep (22 pts max)
        val latestSweep = analysis.sweeps.lastOrNull { (candles.lastIndex - it.candleIdx) <= 25 }
        if (latestSweep != null) {
            if (latestSweep.direction == Direction.BULLISH) {
                bullScore += 22
                bullReasons += "Sell-Side Liquidity swept below ${formatPrice(latestSweep.poolPrice, instrument.decimals)} & reversed"
                badges += "SSL SWEEP"
            } else {
                bearScore += 22
                bearReasons += "Buy-Side Liquidity swept above ${formatPrice(latestSweep.poolPrice, instrument.decimals)} & reversed"
                badges += "BSL SWEEP"
            }
        }

        // 4. Institutional Order Block Confluence (16 pts max)
        val openBullOb = analysis.orderBlocks.lastOrNull { it.direction == Direction.BULLISH && !it.mitigated }
        val openBearOb = analysis.orderBlocks.lastOrNull { it.direction == Direction.BEARISH && !it.mitigated }
        if (openBullOb != null && abs(currentPrice - openBullOb.midpoint) <= atr * 3.5) {
            bullScore += 16
            bullReasons += "Unmitigated Bullish Order Block demand at ${formatPrice(openBullOb.bottomPrice, instrument.decimals)}–${formatPrice(openBullOb.topPrice, instrument.decimals)}"
            badges += "BULL OB"
        }
        if (openBearOb != null && abs(currentPrice - openBearOb.midpoint) <= atr * 3.5) {
            bearScore += 16
            bearReasons += "Unmitigated Bearish Order Block supply at ${formatPrice(openBearOb.bottomPrice, instrument.decimals)}–${formatPrice(openBearOb.topPrice, instrument.decimals)}"
            badges += "BEAR OB"
        }

        // 5. Unmitigated Fair Value Gap (FVG) proximity (16 pts max)
        val openBullFvg = analysis.fvgs.lastOrNull { it.direction == Direction.BULLISH && !it.mitigated }
        val openBearFvg = analysis.fvgs.lastOrNull { it.direction == Direction.BEARISH && !it.mitigated }
        if (openBullFvg != null && abs(currentPrice - openBullFvg.midpoint) <= atr * 3.5) {
            bullScore += 16
            bullReasons += "Bullish FVG imbalance magnet at ${formatPrice(openBullFvg.bottomPrice, instrument.decimals)}–${formatPrice(openBullFvg.topPrice, instrument.decimals)}"
            badges += "BULL FVG"
        }
        if (openBearFvg != null && abs(currentPrice - openBearFvg.midpoint) <= atr * 3.5) {
            bearScore += 16
            bearReasons += "Bearish FVG imbalance magnet at ${formatPrice(openBearFvg.bottomPrice, instrument.decimals)}–${formatPrice(openBearFvg.topPrice, instrument.decimals)}"
            badges += "BEAR FVG"
        }

        // 5. RSI(14) + EMA 20/50 + MACD Confluence (16 pts max)
        val rsi = analysis.indicators.latestRsi
        val ema20 = analysis.indicators.latestEma20
        val ema50 = analysis.indicators.latestEma50
        val macdHist = analysis.indicators.latestMacdHist

        if (rsi < 38.0) {
            bullScore += 10
            bullReasons += "RSI(14) oversold recovery (${String.format("%.1f", rsi)})"
        } else if (rsi > 62.0) {
            bearScore += 10
            bearReasons += "RSI(14) overbought pressure (${String.format("%.1f", rsi)})"
        }

        if (ema20 != null && ema50 != null) {
            if (ema20 > ema50 && macdHist >= 0) {
                bullScore += 8
                bullReasons += "EMA20 > EMA50 with positive MACD momentum"
            } else if (ema20 < ema50 && macdHist <= 0) {
                bearScore += 8
                bearReasons += "EMA20 < EMA50 with negative MACD momentum"
            }
        }

        val net = bullScore - bearScore
        val direction = when {
            net >= 38 -> SignalDirection.STRONG_BUY
            net >= 16 -> SignalDirection.BUY
            net <= -38 -> SignalDirection.STRONG_SELL
            net <= -16 -> SignalDirection.SELL
            else -> SignalDirection.NEUTRAL
        }

        val rawConfidence = (50 + abs(net) * 0.72).roundToInt().coerceIn(46, 95)
        val isBuyBias = direction == SignalDirection.STRONG_BUY || direction == SignalDirection.BUY || (direction == SignalDirection.NEUTRAL && net >= 0)

        val stopLoss: Double
        val tp1: Double
        val tp2: Double

        if (isBuyBias) {
            val structLow = min(
                latestSweep?.takeIf { it.direction == Direction.BULLISH }?.extremeWick ?: currentPrice - atr * 1.6,
                zone.swingLow
            )
            val risk = (currentPrice - max(structLow, currentPrice - atr * 2.4)).coerceAtLeast(atr * 1.1)
            stopLoss = (currentPrice - risk).coerceAtLeast(currentPrice * 0.5)
            tp1 = max(zone.equilibrium, currentPrice + risk * 1.6)
            tp2 = max(zone.swingHigh, currentPrice + risk * 2.8)
        } else {
            val structHigh = max(
                latestSweep?.takeIf { it.direction == Direction.BEARISH }?.extremeWick ?: currentPrice + atr * 1.6,
                zone.swingHigh
            )
            val risk = (min(structHigh, currentPrice + atr * 2.4) - currentPrice).coerceAtLeast(atr * 1.1)
            stopLoss = currentPrice + risk
            tp1 = min(zone.equilibrium, currentPrice - risk * 1.6).coerceAtLeast(currentPrice * 0.2)
            tp2 = min(zone.swingLow, currentPrice - risk * 2.8).coerceAtLeast(currentPrice * 0.1)
        }

        val slDist = abs(currentPrice - stopLoss).coerceAtLeast(1e-9)
        val tpDist = abs(tp2 - currentPrice)
        val rr = (tpDist / slDist).coerceIn(1.2, 5.5)

        val finalReasons = when {
            isBuyBias && bullReasons.isNotEmpty() -> bullReasons
            !isBuyBias && bearReasons.isNotEmpty() -> bearReasons
            else -> listOf("Price consolidating near Equilibrium (${zone.currentPricePct.roundToInt()}%); awaiting BOS or Liquidity Sweep")
        }

        val structureLabel = latestBreak?.let { "${it.kind.label} ${if (it.direction == Direction.BULLISH) "↑" else "↓"}" }
            ?: if (analysis.trendBias == Direction.BULLISH) "Bullish Flow" else "Bearish Flow"

        return TradeSignal(
            id = "${instrument.symbol}_${analysis.timeframe.label}",
            symbol = instrument.symbol,
            assetClass = instrument.assetClass,
            timeframe = analysis.timeframe,
            direction = direction,
            confidence = rawConfidence,
            currentPrice = currentPrice,
            entryPrice = currentPrice,
            stopLoss = stopLoss,
            takeProfit1 = tp1,
            takeProfit2 = tp2,
            riskReward = rr,
            zone = zone.currentZone,
            zonePct = zone.currentPricePct,
            rsi = rsi,
            latestStructureLabel = structureLabel,
            activeBadges = badges.distinct().take(4),
            reasons = finalReasons.take(4)
        )
    }

    fun toMultiTimeframeRow(analysis: SmcAnalysis, signal: TradeSignal): MultiTimeframeRow {
        return MultiTimeframeRow(
            timeframe = analysis.timeframe,
            direction = signal.direction,
            zone = analysis.premiumDiscount.currentZone,
            zonePct = analysis.premiumDiscount.currentPricePct,
            rsi = analysis.indicators.latestRsi,
            structureSummary = signal.latestStructureLabel,
            fvgCount = analysis.fvgs.count { !it.mitigated },
            sweepCount = analysis.sweeps.size
        )
    }

    private fun detectSwings(candles: List<Candle>, lookback: Int): List<SwingPoint> {
        val swings = mutableListOf<SwingPoint>()
        if (candles.size <= lookback * 2) return swings
        for (i in lookback until candles.size - lookback) {
            val c = candles[i]
            var isHigh = true
            var isLow = true
            for (j in (i - lookback)..(i + lookback)) {
                if (j == i) continue
                if (candles[j].high >= c.high) isHigh = false
                if (candles[j].low <= c.low) isLow = false
            }
            if (isHigh) swings += SwingPoint(i, c.high, isHigh = true)
            if (isLow) swings += SwingPoint(i, c.low, isHigh = false)
        }
        return swings
    }

    private fun detectStructureBreaks(
        candles: List<Candle>,
        swings: List<SwingPoint>
    ): Pair<List<StructureBreak>, Direction> {
        val breaks = mutableListOf<StructureBreak>()
        var currentTrend = if (candles.last().close >= candles.first().close) Direction.BULLISH else Direction.BEARISH
        var lastSwingHigh: SwingPoint? = null
        var lastSwingLow: SwingPoint? = null
        val brokenHighIndices = mutableSetOf<Int>()
        val brokenLowIndices = mutableSetOf<Int>()

        val swingByIdx = swings.groupBy { it.index }

        for (i in candles.indices) {
            swingByIdx[i]?.forEach { sp ->
                if (sp.isHigh) lastSwingHigh = sp else lastSwingLow = sp
            }
            val c = candles[i]
            val sh = lastSwingHigh
            if (sh != null && i > sh.index + 1 && sh.index !in brokenHighIndices && c.close > sh.price) {
                brokenHighIndices += sh.index
                val kind = if (currentTrend == Direction.BULLISH) StructureKind.BOS else StructureKind.CHOCH
                breaks += StructureBreak(
                    id = "brk_h_${sh.index}_$i",
                    kind = kind,
                    direction = Direction.BULLISH,
                    pivotIdx = sh.index,
                    breakIdx = i,
                    levelPrice = sh.price
                )
                currentTrend = Direction.BULLISH
            }
            val sl = lastSwingLow
            if (sl != null && i > sl.index + 1 && sl.index !in brokenLowIndices && c.close < sl.price) {
                brokenLowIndices += sl.index
                val kind = if (currentTrend == Direction.BEARISH) StructureKind.BOS else StructureKind.CHOCH
                breaks += StructureBreak(
                    id = "brk_l_${sl.index}_$i",
                    kind = kind,
                    direction = Direction.BEARISH,
                    pivotIdx = sl.index,
                    breakIdx = i,
                    levelPrice = sl.price
                )
                currentTrend = Direction.BEARISH
            }
        }
        return breaks.takeLast(6) to currentTrend
    }

    private fun detectFairValueGaps(candles: List<Candle>, atr: Double): List<FairValueGap> {
        val result = mutableListOf<FairValueGap>()
        val minGap = (atr * 0.14).coerceAtLeast(candles.last().close * 0.00025)
        for (i in 1 until candles.lastIndex) {
            val prev = candles[i - 1]
            val curr = candles[i]
            val next = candles[i + 1]

            // Bullish FVG: candle[i-1].high < candle[i+1].low
            if (curr.isBullish && prev.high < next.low && (next.low - prev.high) >= minGap) {
                val bottom = prev.high
                val top = next.low
                var minLowAfter = Double.MAX_VALUE
                var endIdx = candles.lastIndex
                var mitigated = false
                for (j in (i + 2) until candles.size) {
                    minLowAfter = min(minLowAfter, candles[j].low)
                    if (candles[j].low <= bottom) {
                        mitigated = true
                        endIdx = j
                        break
                    }
                }
                val mitPct = if (mitigated) 1f else if (minLowAfter < top) ((top - minLowAfter) / (top - bottom)).toFloat().coerceIn(0f, 1f) else 0f
                result += FairValueGap(
                    id = "fvg_b_$i",
                    direction = Direction.BULLISH,
                    startIdx = i - 1,
                    endIdx = endIdx,
                    topPrice = top,
                    bottomPrice = bottom,
                    mitigated = mitigated,
                    mitigationPct = mitPct
                )
            }

            // Bearish FVG: candle[i-1].low > candle[i+1].high
            if (!curr.isBullish && prev.low > next.high && (prev.low - next.high) >= minGap) {
                val top = prev.low
                val bottom = next.high
                var maxHighAfter = Double.MIN_VALUE
                var endIdx = candles.lastIndex
                var mitigated = false
                for (j in (i + 2) until candles.size) {
                    maxHighAfter = max(maxHighAfter, candles[j].high)
                    if (candles[j].high >= top) {
                        mitigated = true
                        endIdx = j
                        break
                    }
                }
                val mitPct = if (mitigated) 1f else if (maxHighAfter > bottom) ((maxHighAfter - bottom) / (top - bottom)).toFloat().coerceIn(0f, 1f) else 0f
                result += FairValueGap(
                    id = "fvg_s_$i",
                    direction = Direction.BEARISH,
                    startIdx = i - 1,
                    endIdx = endIdx,
                    topPrice = top,
                    bottomPrice = bottom,
                    mitigated = mitigated,
                    mitigationPct = mitPct
                )
            }
        }
        val unmitigated = result.filter { !it.mitigated }.takeLast(5)
        val recentMitigated = result.filter { it.mitigated }.takeLast(2)
        return (recentMitigated + unmitigated).sortedBy { it.startIdx }
    }

    /**
     * Identifies Bullish and Bearish Institutional Order Blocks:
     * - Bullish OB: last opposing down-close candle preceding an impulsive upward displacement
     *   (linked to a Bullish BOS/CHoCH or Bullish FVG).
     * - Bearish OB: last opposing up-close candle preceding an impulsive downward displacement
     *   (linked to a Bearish BOS/CHoCH or Bearish FVG).
     */
    private fun detectOrderBlocks(
        candles: List<Candle>,
        structureBreaks: List<StructureBreak>,
        fvgs: List<FairValueGap>,
        atr: Double
    ): List<OrderBlock> {
        val obs = mutableListOf<OrderBlock>()
        val usedIndices = mutableSetOf<Int>()

        // Candidate displacement starts from structure breaks and FVGs
        val bullAnchors = (structureBreaks.filter { it.direction == Direction.BULLISH }.map { it.breakIdx } +
            fvgs.filter { it.direction == Direction.BULLISH }.map { it.startIdx + 1 }).distinct().sorted()

        for (anchor in bullAnchors) {
            val searchStart = (anchor - 6).coerceAtLeast(1)
            for (idx in anchor - 1 downTo searchStart) {
                val c = candles[idx]
                if (!c.isBullish && idx !in usedIndices) {
                    val disp = candles.getOrNull(idx + 1)
                    if (disp != null && disp.isBullish && (disp.close - disp.open) >= atr * 0.45) {
                        usedIndices += idx
                        val top = c.high
                        val bottom = c.low
                        var mitigated = false
                        var endIdx = candles.lastIndex
                        for (j in (idx + 2) until candles.size) {
                            if (candles[j].close < bottom) {
                                mitigated = true
                                endIdx = j
                                break
                            }
                        }
                        obs += OrderBlock(
                            id = "ob_bull_$idx",
                            direction = Direction.BULLISH,
                            startIdx = idx,
                            endIdx = endIdx,
                            topPrice = top,
                            bottomPrice = bottom,
                            mitigated = mitigated,
                            strengthScore = if (fvgs.any { it.startIdx in idx..(idx + 2) }) 90 else 75
                        )
                        break
                    }
                }
            }
        }

        val bearAnchors = (structureBreaks.filter { it.direction == Direction.BEARISH }.map { it.breakIdx } +
            fvgs.filter { it.direction == Direction.BEARISH }.map { it.startIdx + 1 }).distinct().sorted()

        for (anchor in bearAnchors) {
            val searchStart = (anchor - 6).coerceAtLeast(1)
            for (idx in anchor - 1 downTo searchStart) {
                val c = candles[idx]
                if (c.isBullish && idx !in usedIndices) {
                    val disp = candles.getOrNull(idx + 1)
                    if (disp != null && !disp.isBullish && (disp.open - disp.close) >= atr * 0.45) {
                        usedIndices += idx
                        val top = c.high
                        val bottom = c.low
                        var mitigated = false
                        var endIdx = candles.lastIndex
                        for (j in (idx + 2) until candles.size) {
                            if (candles[j].close > top) {
                                mitigated = true
                                endIdx = j
                                break
                            }
                        }
                        obs += OrderBlock(
                            id = "ob_bear_$idx",
                            direction = Direction.BEARISH,
                            startIdx = idx,
                            endIdx = endIdx,
                            topPrice = top,
                            bottomPrice = bottom,
                            mitigated = mitigated,
                            strengthScore = if (fvgs.any { it.startIdx in idx..(idx + 2) }) 90 else 75
                        )
                        break
                    }
                }
            }
        }

        val unmitigated = obs.filter { !it.mitigated }.takeLast(4)
        val recentMitigated = obs.filter { it.mitigated }.takeLast(1)
        return (recentMitigated + unmitigated).sortedBy { it.startIdx }
    }

    private fun detectLiquiditySweeps(candles: List<Candle>, swings: List<SwingPoint>): List<LiquiditySweep> {
        val sweeps = mutableListOf<LiquiditySweep>()
        val swingHighs = swings.filter { it.isHigh }
        val swingLows = swings.filter { !it.isHigh }

        for (i in 4 until candles.size) {
            val c = candles[i]
            val priorHigh = swingHighs.lastOrNull { it.index in (i - 35) until (i - 1) }
            if (priorHigh != null && c.high > priorHigh.price && c.close < priorHigh.price) {
                sweeps += LiquiditySweep(
                    id = "swp_h_$i",
                    direction = Direction.BEARISH,
                    candleIdx = i,
                    sweptSwingIdx = priorHigh.index,
                    poolPrice = priorHigh.price,
                    extremeWick = c.high,
                    closePrice = c.close,
                    label = "BSL Sweep"
                )
            }

            val priorLow = swingLows.lastOrNull { it.index in (i - 35) until (i - 1) }
            if (priorLow != null && c.low < priorLow.price && c.close > priorLow.price) {
                sweeps += LiquiditySweep(
                    id = "swp_l_$i",
                    direction = Direction.BULLISH,
                    candleIdx = i,
                    sweptSwingIdx = priorLow.index,
                    poolPrice = priorLow.price,
                    extremeWick = c.low,
                    closePrice = c.close,
                    label = "SSL Sweep"
                )
            }
        }
        return sweeps.takeLast(5)
    }

    private fun computePremiumDiscount(candles: List<Candle>): PremiumDiscountZone {
        val window = candles.takeLast(min(65, candles.size))
        val swingHigh = window.maxOf { it.high }
        val swingLow = window.minOf { it.low }
        val range = (swingHigh - swingLow).coerceAtLeast(1e-9)
        val equilibrium = (swingHigh + swingLow) / 2.0
        val currentClose = candles.last().close
        val pct = (((currentClose - swingLow) / range) * 100.0).toFloat().coerceIn(0f, 100f)
        val zone = when {
            pct < 46f -> ZoneType.DISCOUNT
            pct > 54f -> ZoneType.PREMIUM
            else -> ZoneType.EQUILIBRIUM
        }
        return PremiumDiscountZone(
            swingHigh = swingHigh,
            swingLow = swingLow,
            equilibrium = equilibrium,
            oteLow = swingLow + range * 0.214,
            oteHigh = swingLow + range * 0.382,
            currentPricePct = pct,
            currentZone = zone
        )
    }

    private fun computeIndicators(candles: List<Candle>): IndicatorSeries {
        val closes = candles.map { it.close }
        val ema20 = computeEma(closes, 20)
        val ema50 = computeEma(closes, 50)
        val rsi14 = computeRsi(closes, 14)

        val ema12 = computeEma(closes, 12)
        val ema26 = computeEma(closes, 26)
        val macdLine = closes.indices.map { i ->
            val a = ema12[i]
            val b = ema26[i]
            if (a != null && b != null) a - b else null
        }
        val validMacd = macdLine.map { it ?: 0.0 }
        val rawSignal = computeEma(validMacd, 9)
        val macdSignal = closes.indices.map { i -> if (macdLine[i] != null) rawSignal[i] else null }
        val macdHist = closes.indices.map { i ->
            val m = macdLine[i]
            val s = macdSignal[i]
            if (m != null && s != null) m - s else null
        }

        val obv = computeObv(candles)

        return IndicatorSeries(
            rsi14 = rsi14,
            ema20 = ema20,
            ema50 = ema50,
            macdLine = macdLine,
            macdSignal = macdSignal,
            macdHistogram = macdHist,
            obv = obv
        )
    }

    private fun computeObv(candles: List<Candle>): List<Double> {
        if (candles.isEmpty()) return emptyList()
        val out = MutableList(candles.size) { 0.0 }
        var running = candles.first().volume.coerceAtLeast(1000.0)
        out[0] = running
        for (i in 1 until candles.size) {
            val prevClose = candles[i - 1].close
            val close = candles[i].close
            val vol = candles[i].volume.coerceAtLeast(100.0)
            running = when {
                close > prevClose -> running + vol
                close < prevClose -> running - vol
                else -> running
            }
            out[i] = running
        }
        return out
    }

    private fun computeEma(values: List<Double>, period: Int): List<Double?> {
        if (values.size < period) return List(values.size) { null }
        val out = MutableList<Double?>(values.size) { null }
        val k = 2.0 / (period + 1)
        var ema = values.take(period).average()
        out[period - 1] = ema
        for (i in period until values.size) {
            ema = values[i] * k + ema * (1.0 - k)
            out[i] = ema
        }
        return out
    }

    private fun computeRsi(closes: List<Double>, period: Int): List<Double?> {
        if (closes.size <= period) return List(closes.size) { null }
        val out = MutableList<Double?>(closes.size) { null }
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) gainSum += diff else lossSum -= diff
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        out[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))

        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
            out[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return out
    }

    private fun computeAtr(candles: List<Candle>, period: Int): Double {
        if (candles.size < 2) return 0.0
        val trs = mutableListOf<Double>()
        for (i in 1 until candles.size) {
            val c = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(c.high - c.low, max(abs(c.high - prevClose), abs(c.low - prevClose)))
            trs += tr
        }
        return trs.takeLast(period).average()
    }

    fun formatPrice(price: Double, decimals: Int): String {
        return String.format("%.${decimals}f", price)
    }
}
