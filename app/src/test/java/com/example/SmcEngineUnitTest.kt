package com.example

import com.example.data.remote.isMarketSessionOpen
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.AssetClass
import com.example.domain.model.Candle
import com.example.domain.model.MarketInstrument
import com.example.domain.model.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class SmcEngineUnitTest {

    @Test
    fun smcEngineDetectsAllSmartMoneyConceptsAndGeneratesSignal() {
        val inst = MarketInstrument(
            symbol = "XAU/USD",
            displayName = "Gold",
            assetClass = AssetClass.METAL,
            yahooTicker = "GC=F",
            decimals = 2,
            unitLabel = "oz",
            baseSeedPrice = 2650.0,
            livePrice = 2655.0
        )

        // Construct realistic wave + impulsive displacement candles
        val candles = mutableListOf<Candle>()
        var price = 2600.0
        val now = 1_700_000_000_000L
        for (i in 0 until 75) {
            val drift = sin(i * 0.28) * 6.5 + if (i in 45..52) 11.0 else 0.0
            val open = price
            val close = (open + drift).coerceAtLeast(2500.0)
            val high = maxOf(open, close) + 4.5
            val low = minOf(open, close) - 4.5
            candles += Candle(
                timestampMs = now + i * 3_600_000L,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 5000.0 + i * 100.0
            )
            price = close
        }

        val analysis = SmcTechnicalEngine.analyze(inst, Timeframe.H1, candles)
        val signal = SmcTechnicalEngine.generateSignal(inst, analysis)

        assertEquals("XAU/USD", analysis.symbol)
        assertEquals(candles.size, analysis.candles.size)
        assertTrue(analysis.premiumDiscount.swingHigh > analysis.premiumDiscount.swingLow)
        assertTrue(analysis.premiumDiscount.currentPricePct in 0f..100f)
        assertTrue(analysis.structureBreaks.isNotEmpty() || analysis.fvgs.isNotEmpty() || analysis.orderBlocks.isNotEmpty())
        assertTrue(signal.confidence in 40..99)
        assertTrue(signal.reasons.isNotEmpty())
        assertTrue(analysis.indicators.latestRsi in 0.0..100.0)
        assertEquals(candles.size, analysis.indicators.obv.size)
    }

    @Test
    fun marketSessionDetectsWeekendCloseVsCrypto24x7() {
        // Saturday 2026-12-12 18:00 UTC -> 1797098400L
        val saturdayUtcSec = 1_797_098_400L
        assertFalse(isMarketSessionOpen(meta = null, assetClass = AssetClass.FOREX, nowEpochSec = saturdayUtcSec))
        assertFalse(isMarketSessionOpen(meta = null, assetClass = AssetClass.METAL, nowEpochSec = saturdayUtcSec))
        assertFalse(isMarketSessionOpen(meta = null, assetClass = AssetClass.ENERGY, nowEpochSec = saturdayUtcSec))
        assertTrue(isMarketSessionOpen(meta = null, assetClass = AssetClass.CRYPTO, nowEpochSec = saturdayUtcSec))

        // Wednesday 2026-12-16 14:00 UTC -> 1797429600L (active London/NY overlap)
        val wednesdayUtcSec = 1_797_429_600L
        assertTrue(isMarketSessionOpen(meta = null, assetClass = AssetClass.FOREX, nowEpochSec = wednesdayUtcSec))
        assertTrue(isMarketSessionOpen(meta = null, assetClass = AssetClass.METAL, nowEpochSec = wednesdayUtcSec))
        assertTrue(isMarketSessionOpen(meta = null, assetClass = AssetClass.ENERGY, nowEpochSec = wednesdayUtcSec))
    }
}
