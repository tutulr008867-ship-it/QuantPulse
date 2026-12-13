package com.example.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.Direction
import com.example.domain.model.SmcAnalysis
import com.example.domain.model.SmcOverlayConfig
import com.example.domain.model.StructureKind
import com.example.domain.model.TradeSignal
import com.example.ui.components.SignalConfidencePill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.QuantTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun SmcCandlestickChart(
    analysis: SmcAnalysis,
    decimals: Int,
    overlayConfig: SmcOverlayConfig,
    signal: TradeSignal? = null,
    chartHeight: Dp = 250.dp,
    modifier: Modifier = Modifier
) {
    val candles = analysis.candles
    if (candles.isEmpty()) return

    val tradingColors = QuantTheme.tradingColors
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    var visibleCount by remember(analysis.symbol, analysis.timeframe) {
        mutableIntStateOf(min(48, candles.size).coerceAtLeast(18))
    }
    var panOffset by remember(analysis.symbol, analysis.timeframe) {
        mutableFloatStateOf(0f)
    }
    var selectedCandleIdx by remember(analysis.symbol, analysis.timeframe) {
        mutableStateOf<Int?>(null)
    }

    val total = candles.size
    val maxPan = (total - visibleCount).coerceAtLeast(0).toFloat()
    val clampedPan = panOffset.coerceIn(0f, maxPan)
    val endIdx = (total - clampedPan.roundToInt()).coerceIn(visibleCount.coerceAtMost(total), total)
    val startIdx = (endIdx - visibleCount).coerceAtLeast(0)
    val visibleCandles = candles.subList(startIdx, endIdx)

    val labelStyle = remember(onSurfaceVariant) {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            color = onSurfaceVariant
        )
    }
    val timeFormatter = remember { SimpleDateFormat("MM/dd HH:mm", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tradingColors.chartBg)
            .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(16.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // OHLCV Readout + Signal Confidence Pill + Zoom Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val inspected = selectedCandleIdx?.let { candles.getOrNull(it) } ?: candles.last()
            Column(modifier = Modifier.weight(1f)) {
                val bull = inspected.isBullish
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedCandleIdx != null) timeFormatter.format(Date(inspected.timestampMs)) else "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedCandleIdx != null) tradingColors.brandGold else tradingColors.bullish,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "O ${SmcTechnicalEngine.formatPrice(inspected.open, decimals)} H ${SmcTechnicalEngine.formatPrice(inspected.high, decimals)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant
                    )
                }
                Text(
                    text = "L ${SmcTechnicalEngine.formatPrice(inspected.low, decimals)} C ${SmcTechnicalEngine.formatPrice(inspected.close, decimals)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bull) tradingColors.bullish else tradingColors.bearish,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (signal != null) {
                    SignalConfidencePill(
                        signal = signal,
                        compact = true,
                        modifier = Modifier.testTag("chart_confidence_pill")
                    )
                }
                if (selectedCandleIdx != null) {
                    IconButton(
                        onClick = { selectedCandleIdx = null },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear crosshair", tint = onSurfaceVariant, modifier = Modifier.size(15.dp))
                    }
                }
                IconButton(
                    onClick = { visibleCount = (visibleCount - 8).coerceAtLeast(18) },
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("chart_zoom_in")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Zoom in", tint = onSurface, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = { visibleCount = (visibleCount + 8).coerceAtMost(candles.size.coerceAtLeast(24)) },
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("chart_zoom_out")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", tint = onSurface, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Main Candlestick + Luminous SMC Overlays Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            tradingColors.chartBg,
                            tradingColors.auroraMidRight.copy(alpha = 0.45f),
                            tradingColors.chartBg
                        )
                    )
                )
                .pointerInput(total, visibleCount) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val candlesPerPx = visibleCount.toFloat() / size.width.coerceAtLeast(1)
                        panOffset = (panOffset + dragAmount.x * candlesPerPx * 1.15f).coerceIn(0f, maxPan)
                    }
                }
                .pointerInput(startIdx, visibleCandles.size) {
                    detectTapGestures { tap ->
                        val chartWidth = size.width - 66f
                        if (chartWidth > 0 && visibleCandles.isNotEmpty()) {
                            val relX = (tap.x / chartWidth).coerceIn(0f, 0.999f)
                            val idx = startIdx + (relX * visibleCandles.size).toInt()
                            selectedCandleIdx = if (selectedCandleIdx == idx) null else idx.coerceIn(0, candles.lastIndex)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val axisWidth = 64.dp.toPx()
                val plotWidth = (size.width - axisWidth).coerceAtLeast(40f)
                val plotHeight = size.height

                var minPrice = visibleCandles.minOf { it.low }
                var maxPrice = visibleCandles.maxOf { it.high }
                if (overlayConfig.showPremiumDiscount) {
                    minPrice = min(minPrice, analysis.premiumDiscount.swingLow)
                    maxPrice = max(maxPrice, analysis.premiumDiscount.swingHigh)
                }
                val pad = (maxPrice - minPrice).coerceAtLeast(1e-6) * 0.08
                minPrice -= pad
                maxPrice += pad
                val priceRange = (maxPrice - minPrice).coerceAtLeast(1e-6)

                fun priceToY(p: Double): Float {
                    return plotHeight - (((p - minPrice) / priceRange).toFloat() * plotHeight)
                }

                // 1. Subtle Grid & Right Price Axis Labels
                val gridLines = 5
                for (g in 0..gridLines) {
                    val frac = g.toFloat() / gridLines
                    val y = plotHeight * frac
                    val priceVal = maxPrice - priceRange * frac
                    drawLine(
                        color = tradingColors.chartGrid,
                        start = Offset(0f, y),
                        end = Offset(plotWidth, y),
                        strokeWidth = 1f
                    )
                    if (g in 1 until gridLines) {
                        drawText(
                            textMeasurer = textMeasurer,
                            text = SmcTechnicalEngine.formatPrice(priceVal, decimals),
                            topLeft = Offset(plotWidth + 4.dp.toPx(), (y - 6.dp.toPx()).coerceIn(0f, plotHeight - 14.dp.toPx())),
                            style = labelStyle
                        )
                    }
                }

                // 2. Luminous Premium & Discount Zones Overlay
                if (overlayConfig.showPremiumDiscount) {
                    val pd = analysis.premiumDiscount
                    val yHigh = priceToY(pd.swingHigh).coerceIn(0f, plotHeight)
                    val yEq = priceToY(pd.equilibrium).coerceIn(0f, plotHeight)
                    val yLow = priceToY(pd.swingLow).coerceIn(0f, plotHeight)

                    val premBandBot = (yHigh + (yEq - yHigh) * 0.55f).coerceIn(yHigh + 20.dp.toPx(), yEq)
                    if (premBandBot > yHigh) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(tradingColors.bearish.copy(alpha = 0.28f), tradingColors.bearish.copy(alpha = 0.12f))
                            ),
                            topLeft = Offset(0f, yHigh),
                            size = Size(plotWidth, premBandBot - yHigh)
                        )
                        drawLine(
                            color = tradingColors.premiumBorder,
                            start = Offset(0f, yHigh),
                            end = Offset(plotWidth, yHigh),
                            strokeWidth = 1.4f
                        )
                        drawLine(
                            color = tradingColors.premiumBorder.copy(alpha = 0.6f),
                            start = Offset(0f, premBandBot),
                            end = Offset(plotWidth, premBandBot),
                            strokeWidth = 1.1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        )
                        drawText(
                            textMeasurer = textMeasurer,
                            text = "PREMIUM ZONE",
                            topLeft = Offset(6.dp.toPx(), yHigh + 3.dp.toPx()),
                            style = TextStyle(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = tradingColors.bearish)
                        )
                    }

                    val discBandTop = (yLow - (yLow - yEq) * 0.55f).coerceIn(yEq, (yLow - 20.dp.toPx()).coerceAtLeast(yEq))
                    if (yLow > discBandTop) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(tradingColors.structureBos.copy(alpha = 0.14f), tradingColors.bullish.copy(alpha = 0.26f))
                            ),
                            topLeft = Offset(0f, discBandTop),
                            size = Size(plotWidth, yLow - discBandTop)
                        )
                        drawLine(
                            color = tradingColors.discountBorder,
                            start = Offset(0f, yLow),
                            end = Offset(plotWidth, yLow),
                            strokeWidth = 1.4f
                        )
                        drawLine(
                            color = tradingColors.structureBos.copy(alpha = 0.65f),
                            start = Offset(0f, discBandTop),
                            end = Offset(plotWidth, discBandTop),
                            strokeWidth = 1.1f
                        )
                        drawText(
                            textMeasurer = textMeasurer,
                            text = "DISCOUNT ZONE",
                            topLeft = Offset(6.dp.toPx(), (yLow - 13.dp.toPx()).coerceAtLeast(discBandTop)),
                            style = TextStyle(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = tradingColors.structureBos)
                        )
                        drawText(
                            textMeasurer = textMeasurer,
                            text = "BUY ZONE (Discount)",
                            topLeft = Offset((plotWidth - 96.dp.toPx()).coerceAtLeast(6.dp.toPx()), (yLow - 13.dp.toPx()).coerceAtLeast(discBandTop)),
                            style = TextStyle(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = tradingColors.bullish)
                        )
                    }

                    drawLine(
                        color = tradingColors.equilibriumLine.copy(alpha = 0.45f),
                        start = Offset(0f, yEq),
                        end = Offset(plotWidth, yEq),
                        strokeWidth = 1f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                }

                val slotWidth = plotWidth / visibleCandles.size.coerceAtLeast(1)
                fun idxToX(globalIdx: Int): Float = ((globalIdx - startIdx) + 0.5f) * slotWidth

                // 3. Order Blocks
                if (overlayConfig.showOrderBlocks) {
                    analysis.orderBlocks.forEach { ob ->
                        if (ob.endIdx >= startIdx && ob.startIdx < endIdx) {
                            val x1 = idxToX(max(ob.startIdx, startIdx)).coerceIn(0f, plotWidth)
                            val x2 = if (ob.mitigated) idxToX(min(ob.endIdx, endIdx - 1)).coerceIn(x1 + 8f, plotWidth) else plotWidth
                            val yTop = priceToY(ob.topPrice).coerceIn(0f, plotHeight)
                            val yBot = priceToY(ob.bottomPrice).coerceIn(0f, plotHeight)
                            val h = (yBot - yTop).coerceAtLeast(4.dp.toPx())
                            val obColor = if (ob.direction == Direction.BULLISH) tradingColors.bullish else tradingColors.bearish

                            drawRect(
                                color = obColor.copy(alpha = if (ob.mitigated) 0.06f else 0.14f),
                                topLeft = Offset(x1, yTop),
                                size = Size((x2 - x1).coerceAtLeast(10f), h)
                            )
                            drawRect(
                                color = obColor.copy(alpha = if (ob.mitigated) 0.25f else 0.72f),
                                topLeft = Offset(x1, yTop),
                                size = Size((x2 - x1).coerceAtLeast(10f), h),
                                style = Stroke(width = 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))
                            )
                        }
                    }
                }

                // 4. Fair Value Gaps / Price Imbalance (Glowing Blue Box with Range)
                if (overlayConfig.showFvg) {
                    analysis.fvgs.forEach { fvg ->
                        if (fvg.endIdx >= startIdx && fvg.startIdx < endIdx) {
                            val x1 = idxToX(max(fvg.startIdx, startIdx)).coerceIn(0f, plotWidth)
                            val x2 = if (fvg.mitigated) idxToX(min(fvg.endIdx, endIdx - 1)).coerceIn(x1 + 6f, plotWidth) else plotWidth
                            val yTop = priceToY(fvg.topPrice).coerceIn(0f, plotHeight)
                            val yBot = priceToY(fvg.bottomPrice).coerceIn(0f, plotHeight)
                            val h = (yBot - yTop).coerceAtLeast(3.dp.toPx())
                            val fvgColor = if (fvg.direction == Direction.BULLISH) tradingColors.fvgBullish else tradingColors.fvgBearish

                            drawRect(
                                color = fvgColor.copy(alpha = if (fvg.mitigated) 0.08f else 0.24f),
                                topLeft = Offset(x1, yTop),
                                size = Size((x2 - x1).coerceAtLeast(8f), h)
                            )
                            drawLine(fvgColor.copy(alpha = 0.75f), Offset(x1, yTop), Offset(x2, yTop), 1f)
                            drawLine(fvgColor.copy(alpha = 0.75f), Offset(x1, yBot), Offset(x2, yBot), 1f)
                            if (!fvg.mitigated) {
                                drawText(
                                    textMeasurer = textMeasurer,
                                    text = "FVG / Imbalance",
                                    topLeft = Offset((x1 + 4.dp.toPx()).coerceAtMost(plotWidth - 82.dp.toPx()), (yTop + 2.dp.toPx()).coerceIn(2f, plotHeight - 13.dp.toPx())),
                                    style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.9f))
                                )
                            }
                        }
                    }
                }

                // 5. EMA 20 & EMA 50
                if (overlayConfig.showEma) {
                    drawLineSeries(analysis.indicators.ema20, startIdx, endIdx, slotWidth, ::priceToY, tradingColors.fvgBullish, 1.6f)
                    drawLineSeries(analysis.indicators.ema50, startIdx, endIdx, slotWidth, ::priceToY, tradingColors.brandGold, 1.6f)
                }

                // 6. Candlesticks
                val bodyWidth = (slotWidth * 0.60f).coerceIn(3f, 16f)
                visibleCandles.forEachIndexed { localIdx, candle ->
                    val cx = (localIdx + 0.5f) * slotWidth
                    val color = if (candle.isBullish) tradingColors.bullish else tradingColors.bearish
                    val yHigh = priceToY(candle.high)
                    val yLow = priceToY(candle.low)
                    val yOpen = priceToY(candle.open)
                    val yClose = priceToY(candle.close)

                    drawLine(color, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    val bodyTop = min(yOpen, yClose)
                    val bodyH = abs(yClose - yOpen).coerceAtLeast(2.dp.toPx())
                    drawRect(color, Offset(cx - bodyWidth / 2f, bodyTop), Size(bodyWidth, bodyH))
                }

                // 7. BOS / CHoCH Labels
                if (overlayConfig.showBosChoch) {
                    analysis.structureBreaks.forEach { sb ->
                        if (sb.breakIdx >= startIdx && sb.pivotIdx < endIdx) {
                            val xStart = idxToX(max(sb.pivotIdx, startIdx)).coerceIn(0f, plotWidth)
                            val xEnd = idxToX(min(sb.breakIdx, endIdx - 1)).coerceIn(xStart + 10f, plotWidth)
                            val y = priceToY(sb.levelPrice).coerceIn(10f, plotHeight - 10f)
                            val lineColor = if (sb.kind == StructureKind.CHOCH) tradingColors.structureChoch else tradingColors.structureBos
                            drawLine(
                                color = lineColor,
                                start = Offset(xStart, y),
                                end = Offset(xEnd, y),
                                strokeWidth = 1.8f,
                                pathEffect = if (sb.kind == StructureKind.CHOCH) PathEffect.dashPathEffect(floatArrayOf(6f, 5f)) else null
                            )
                            val desc = if (sb.kind == StructureKind.CHOCH) "CHoCH" else "BOS"
                            drawBadge(
                                textMeasurer = textMeasurer,
                                text = desc,
                                topLeft = Offset(((xStart + xEnd) / 2f - 14.dp.toPx()).coerceIn(4f, plotWidth - 40.dp.toPx()), (y - 14.dp.toPx()).coerceAtLeast(2f)),
                                bgColor = lineColor.copy(alpha = 0.85f),
                                textColor = Color(0xFF041020)
                            )
                        }
                    }
                }

                // 8. Liquidity Sweeps
                if (overlayConfig.showLiquiditySweeps) {
                    analysis.sweeps.forEach { sweep ->
                        if (sweep.candleIdx in startIdx until endIdx) {
                            val xPool = idxToX(max(sweep.sweptSwingIdx, startIdx)).coerceIn(0f, plotWidth)
                            val xSweep = idxToX(sweep.candleIdx).coerceIn(xPool, plotWidth)
                            val yPool = priceToY(sweep.poolPrice).coerceIn(8f, plotHeight - 8f)
                            val yWick = priceToY(sweep.extremeWick).coerceIn(6f, plotHeight - 6f)

                            drawLine(
                                color = tradingColors.brandGold,
                                start = Offset(xPool, yPool),
                                end = Offset(xSweep, yPool),
                                strokeWidth = 1.6f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                            )
                            drawCircle(tradingColors.brandGold, radius = 3.8.dp.toPx(), center = Offset(xSweep, yWick))
                            val badgeY = if (sweep.direction == Direction.BEARISH) {
                                (yWick - 16.dp.toPx()).coerceAtLeast(2f)
                            } else {
                                (yWick + 5.dp.toPx()).coerceAtMost(plotHeight - 15.dp.toPx())
                            }
                            drawBadge(
                                textMeasurer = textMeasurer,
                                text = "Sweep ⚡",
                                topLeft = Offset((xSweep - 24.dp.toPx()).coerceIn(2f, plotWidth - 54.dp.toPx()), badgeY),
                                bgColor = tradingColors.brandGold,
                                textColor = Color(0xFF091220)
                            )
                        }
                    }
                }

                // 9. Live Price Line & Amber Pill on Right Axis
                val lastClose = candles.last().close
                val yLast = priceToY(lastClose).coerceIn(8f, plotHeight - 8f)
                drawLine(
                    color = tradingColors.brandGold.copy(alpha = 0.75f),
                    start = Offset(0f, yLast),
                    end = Offset(plotWidth, yLast),
                    strokeWidth = 1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                )
                drawBadge(
                    textMeasurer = textMeasurer,
                    text = SmcTechnicalEngine.formatPrice(lastClose, decimals),
                    topLeft = Offset(plotWidth + 2.dp.toPx(), (yLast - 8.dp.toPx()).coerceIn(0f, plotHeight - 16.dp.toPx())),
                    bgColor = tradingColors.brandGold,
                    textColor = Color(0xFF091220)
                )

                selectedCandleIdx?.let { sel ->
                    if (sel in startIdx until endIdx) {
                        val cx = idxToX(sel)
                        val cy = priceToY(candles[sel].close)
                        drawLine(onSurface.copy(alpha = 0.45f), Offset(cx, 0f), Offset(cx, plotHeight), strokeWidth = 1.4f)
                        drawCircle(onSurface, radius = 3.8.dp.toPx(), center = Offset(cx, cy))
                    }
                }
            }
        }

        // ---- BELOW-CHART INDICATORS (Volume, RSI(14), MACD(12, 26, 9), optional OBV) ----
        if (overlayConfig.showVolumePane) {
            VolumeSubChart(
                candles = visibleCandles,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (overlayConfig.showRsiPane) {
            RsiSubChart(
                rsiSeries = analysis.indicators.rsi14,
                startIdx = startIdx,
                endIdx = endIdx,
                latestRsi = analysis.indicators.latestRsi,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (overlayConfig.showMacdPane) {
            MacdSubChart(
                macdLine = analysis.indicators.macdLine,
                signalLine = analysis.indicators.macdSignal,
                histogram = analysis.indicators.macdHistogram,
                startIdx = startIdx,
                endIdx = endIdx,
                latestHist = analysis.indicators.latestMacdHist,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (overlayConfig.showObvPane) {
            ObvSubChart(
                obvSeries = analysis.indicators.obv,
                startIdx = startIdx,
                endIdx = endIdx,
                latestObv = analysis.indicators.latestObv,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun DrawScope.drawBadge(
    textMeasurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    bgColor: Color,
    textColor: Color
) {
    val measured = textMeasurer.measure(
        text = text,
        style = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    )
    val padX = 4.dp.toPx()
    val padY = 1.5.dp.toPx()
    drawRoundRect(
        color = bgColor,
        topLeft = topLeft,
        size = Size(measured.size.width + padX * 2, measured.size.height + padY * 2),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(topLeft.x + padX, topLeft.y + padY)
    )
}
