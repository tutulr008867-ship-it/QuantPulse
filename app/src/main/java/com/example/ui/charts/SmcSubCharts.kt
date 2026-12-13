package com.example.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Candle
import com.example.domain.model.SmcAnalysis
import com.example.domain.model.TradeSignal
import com.example.ui.components.SignalConfidencePill
import com.example.ui.components.formatCompactNumber
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.QuantTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
fun RsiSubChart(
    rsiSeries: List<Double?>,
    startIdx: Int,
    endIdx: Int,
    latestRsi: Double,
    modifier: Modifier = Modifier
) {
    val tradingColors = QuantTheme.tradingColors
    val rsiColor = when {
        latestRsi >= 70.0 -> tradingColors.bearish
        latestRsi <= 30.0 -> tradingColors.bullish
        else -> tradingColors.rsiLine
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tradingColors.chartBg)
            .border(0.6.dp, tradingColors.cardBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("RSI (14)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = String.format(Locale.US, "%.2f", latestRsi),
                    style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                    color = rsiColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Text("70 / 30", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(3.dp))
        Box(modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val axisPad = 56.dp.toPx()
                val w = (size.width - axisPad).coerceAtLeast(30f)
                val y70 = size.height * 0.30f
                val y50 = size.height * 0.50f
                val y30 = size.height * 0.70f

                drawLine(tradingColors.chartGrid, Offset(0f, y70), Offset(w, y70), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                drawLine(tradingColors.chartGrid, Offset(0f, y50), Offset(w, y50), 0.8f)
                drawLine(tradingColors.chartGrid, Offset(0f, y30), Offset(w, y30), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))

                val count = (endIdx - startIdx).coerceAtLeast(1)
                val slot = w / count
                drawAreaLineSeries(
                    series = rsiSeries,
                    startIdx = startIdx,
                    endIdx = endIdx,
                    slotWidth = slot,
                    priceToY = { r -> size.height - ((r.toFloat().coerceIn(0f, 100f) / 100f) * size.height) },
                    color = rsiColor,
                    strokeWidth = 2.1f,
                    fillBottomY = size.height
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("70", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Text("30", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun MacdSubChart(
    macdLine: List<Double?>,
    signalLine: List<Double?>,
    histogram: List<Double?>,
    startIdx: Int,
    endIdx: Int,
    latestHist: Double,
    modifier: Modifier = Modifier
) {
    val tradingColors = QuantTheme.tradingColors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tradingColors.chartBg)
            .border(0.6.dp, tradingColors.cardBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("MACD (12, 26, 9)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = String.format(Locale.US, "%+.4f", latestHist),
                    style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                    color = if (latestHist >= 0) tradingColors.activeBlue else tradingColors.bearish,
                    fontWeight = FontWeight.Bold
                )
            }
            Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(3.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            val axisPad = 56.dp.toPx()
            val w = (size.width - axisPad).coerceAtLeast(30f)
            val sliceVals = (startIdx until endIdx).flatMap { i ->
                listOfNotNull(macdLine.getOrNull(i), signalLine.getOrNull(i), histogram.getOrNull(i))
            }
            val maxAbs = sliceVals.maxOfOrNull { abs(it) }?.coerceAtLeast(1e-6) ?: 1.0
            val midY = size.height / 2f

            fun valToY(v: Double): Float {
                return midY - ((v / maxAbs).toFloat().coerceIn(-1f, 1f) * (size.height * 0.45f))
            }

            drawLine(tradingColors.chartGrid, Offset(0f, midY), Offset(w, midY), 1.2f)

            val count = (endIdx - startIdx).coerceAtLeast(1)
            val slot = w / count
            val barW = (slot * 0.56f).coerceIn(2f, 14f)

            for (i in startIdx until endIdx) {
                val hVal = histogram.getOrNull(i) ?: continue
                val localIdx = i - startIdx
                val x = (localIdx + 0.5f) * slot - barW / 2f
                val y = valToY(hVal)
                val barTop = min(midY, y)
                val barH = abs(y - midY).coerceAtLeast(1.5f)
                val c = if (hVal >= 0) tradingColors.bullish.copy(alpha = 0.72f) else tradingColors.bearish.copy(alpha = 0.72f)
                drawRect(color = c, topLeft = Offset(x, barTop), size = Size(barW, barH))
            }

            drawLineSeries(macdLine, startIdx, endIdx, slot, ::valToY, tradingColors.activeBlue, 2f)
            drawLineSeries(signalLine, startIdx, endIdx, slot, ::valToY, tradingColors.brandGold, 2f)
        }
    }
}

@Composable
fun ObvSubChart(
    obvSeries: List<Double>,
    startIdx: Int,
    endIdx: Int,
    latestObv: Double,
    modifier: Modifier = Modifier
) {
    val tradingColors = QuantTheme.tradingColors
    val obvFormatted = formatCompactNumber(latestObv)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tradingColors.chartBg)
            .border(0.6.dp, tradingColors.cardBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("OBV", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = obvFormatted,
                    style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                    color = tradingColors.obvLine,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(obvFormatted, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(3.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            if (obvSeries.isEmpty()) return@Canvas
            val axisPad = 56.dp.toPx()
            val w = (size.width - axisPad).coerceAtLeast(30f)
            val slice = (startIdx until endIdx).mapNotNull { obvSeries.getOrNull(it) }
            if (slice.size < 2) return@Canvas
            val minV = slice.min()
            val maxV = slice.max()
            val range = (maxV - minV).coerceAtLeast(1e-6)
            val slot = w / slice.size.coerceAtLeast(1)

            drawAreaLineSeries(
                series = obvSeries.map { it as Double? },
                startIdx = startIdx,
                endIdx = endIdx,
                slotWidth = slot,
                priceToY = { v -> size.height - (((v - minV) / range).toFloat() * (size.height * 0.85f)) - size.height * 0.08f },
                color = tradingColors.obvLine,
                strokeWidth = 2.1f,
                fillBottomY = size.height
            )
        }
    }
}

@Composable
fun VolumeSubChart(
    candles: List<Candle>,
    modifier: Modifier = Modifier
) {
    val tradingColors = QuantTheme.tradingColors
    val lastVol = candles.lastOrNull()?.volume ?: 0.0
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tradingColors.chartBg)
            .border(0.6.dp, tradingColors.cardBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("VOLUME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatCompactNumber(lastVol), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            val axisPad = 56.dp.toPx()
            val w = (size.width - axisPad).coerceAtLeast(30f)
            val maxV = candles.maxOfOrNull { it.volume }?.coerceAtLeast(1.0) ?: 1.0
            val slot = w / candles.size.coerceAtLeast(1)
            val barW = (slot * 0.62f).coerceIn(2f, 16f)
            candles.forEachIndexed { idx, c ->
                val h = ((c.volume / maxV) * size.height).toFloat().coerceAtLeast(2f)
                val x = (idx + 0.5f) * slot - barW / 2f
                val color = if (c.isBullish) tradingColors.bullish.copy(alpha = 0.65f) else tradingColors.bearish.copy(alpha = 0.65f)
                drawRect(color = color, topLeft = Offset(x, size.height - h), size = Size(barW, h))
            }
        }
    }
}

@Composable
fun MiniSmcZonesChart(
    analysis: SmcAnalysis,
    signal: TradeSignal?,
    modifier: Modifier = Modifier
) {
    val tradingColors = QuantTheme.tradingColors
    val candles = analysis.candles.takeLast(42)
    if (candles.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, tradingColors.cardBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Smart Money Zones", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(tradingColors.bearish))
                        Text("Premium Zone", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(tradingColors.bullish))
                        Text("Discount Zone", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (signal != null) {
                SignalConfidencePill(signal = signal, compact = false)
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tradingColors.chartBg)
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            val pd = analysis.premiumDiscount
            val minP = min(candles.minOf { it.low }, pd.swingLow)
            val maxP = max(candles.maxOf { it.high }, pd.swingHigh)
            val pad = (maxP - minP).coerceAtLeast(1e-6) * 0.08
            val lo = minP - pad
            val hi = maxP + pad
            val range = (hi - lo).coerceAtLeast(1e-6)

            fun pToY(p: Double): Float = size.height - (((p - lo) / range).toFloat() * size.height)

            val yHigh = pToY(pd.swingHigh).coerceIn(0f, size.height)
            val yEq = pToY(pd.equilibrium).coerceIn(0f, size.height)
            val yLow = pToY(pd.swingLow).coerceIn(0f, size.height)

            if (yEq > yHigh) {
                drawRect(
                    color = tradingColors.premiumZone,
                    topLeft = Offset(0f, yHigh),
                    size = Size(size.width, yEq - yHigh)
                )
            }
            if (yLow > yEq) {
                drawRect(
                    color = tradingColors.discountZone,
                    topLeft = Offset(0f, yEq),
                    size = Size(size.width, yLow - yEq)
                )
            }

            val slot = size.width / candles.size.coerceAtLeast(1)
            val bodyW = (slot * 0.58f).coerceIn(2f, 10f)
            candles.forEachIndexed { idx, c ->
                val cx = (idx + 0.5f) * slot
                val col = if (c.isBullish) tradingColors.bullish else tradingColors.bearish
                drawLine(col, Offset(cx, pToY(c.high)), Offset(cx, pToY(c.low)), strokeWidth = 1.4f)
                val top = min(pToY(c.open), pToY(c.close))
                val h = abs(pToY(c.close) - pToY(c.open)).coerceAtLeast(1.5.dp.toPx())
                drawRect(col, Offset(cx - bodyW / 2f, top), Size(bodyW, h))
            }
        }
    }
}

internal fun DrawScope.drawLineSeries(
    series: List<Double?>,
    startIdx: Int,
    endIdx: Int,
    slotWidth: Float,
    priceToY: (Double) -> Float,
    color: Color,
    strokeWidth: Float
) {
    val path = Path()
    var started = false
    for (i in startIdx until endIdx) {
        val v = series.getOrNull(i)
        if (v != null) {
            val x = ((i - startIdx) + 0.5f) * slotWidth
            val y = priceToY(v)
            if (!started) {
                path.moveTo(x, y)
                started = true
            } else {
                path.lineTo(x, y)
            }
        }
    }
    if (started) {
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

internal fun DrawScope.drawAreaLineSeries(
    series: List<Double?>,
    startIdx: Int,
    endIdx: Int,
    slotWidth: Float,
    priceToY: (Double) -> Float,
    color: Color,
    strokeWidth: Float,
    fillBottomY: Float
) {
    val linePath = Path()
    val areaPath = Path()
    var started = false
    var firstX = 0f
    var lastX = 0f
    for (i in startIdx until endIdx) {
        val v = series.getOrNull(i)
        if (v != null) {
            val x = ((i - startIdx) + 0.5f) * slotWidth
            val y = priceToY(v)
            if (!started) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, fillBottomY)
                areaPath.lineTo(x, y)
                firstX = x
                started = true
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
            lastX = x
        }
    }
    if (started && lastX > firstX) {
        areaPath.lineTo(lastX, fillBottomY)
        areaPath.close()
        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.25f), color.copy(alpha = 0.0f))
            )
        )
        drawPath(path = linePath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}
