package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.Direction
import com.example.domain.model.MarketInstrument
import com.example.domain.model.MultiTimeframeRow
import com.example.domain.model.SmcAnalysis
import com.example.domain.model.SmcOverlayConfig
import com.example.domain.model.Timeframe
import com.example.domain.model.TradeSide
import com.example.domain.model.TradeSignal
import com.example.ui.charts.SmcCandlestickChart
import com.example.ui.components.AssetClassBadge
import com.example.ui.components.MarketStatusPill
import com.example.ui.components.PremiumDiscountMeter
import com.example.ui.components.SignalDirectionBadge
import com.example.ui.components.ZonePill
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.QuantTheme
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartDetailScreen(
    instrument: MarketInstrument,
    selectedTimeframe: Timeframe,
    analysis: SmcAnalysis?,
    signal: TradeSignal?,
    mtfMatrix: List<MultiTimeframeRow>,
    overlayConfig: SmcOverlayConfig,
    onSelectTimeframe: (Timeframe) -> Unit,
    onUpdateOverlayConfig: ((SmcOverlayConfig) -> SmcOverlayConfig) -> Unit,
    onOpenAddAlert: (MarketInstrument, Double?) -> Unit,
    onOpenAddPosition: (MarketInstrument, TradeSide, Double, Double?, Double?) -> Unit,
    onBack: () -> Unit
) {
    val tradingColors = QuantTheme.tradingColors
    val up = instrument.changePct24h >= 0.0
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 900.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Price Banner
        item(key = "chart_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chart_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to markets")
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssetClassBadge(instrument.assetClass)
                            Text(instrument.symbol, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            MarketStatusPill(feedStatus = instrument.feedStatus)
                        }
                        Text(instrument.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = SmcTechnicalEngine.formatPrice(instrument.livePrice, instrument.decimals),
                        style = MaterialTheme.typography.headlineSmall.merge(MonoNumberStyle),
                        color = if (instrument.tickUp) tradingColors.bullish else tradingColors.bearish,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "%+.2f%% (24h)", instrument.changePct24h),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (up) tradingColors.bullish else tradingColors.bearish
                    )
                }
            }
        }

        // All Timeframes Bar (1m..1W)
        item(key = "tf_bar") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(Timeframe.entries, key = { it.name }) { tf ->
                    FilterChip(
                        selected = tf == selectedTimeframe,
                        onClick = { onSelectTimeframe(tf) },
                        label = { Text(tf.label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("tf_chip_${tf.label}")
                    )
                }
            }
        }

        // SMC & Below-Chart Indicator Overlay Toggles
        item(key = "overlay_toggles") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = overlayConfig.showOrderBlocks,
                        onClick = { onUpdateOverlayConfig { it.copy(showOrderBlocks = !it.showOrderBlocks) } },
                        label = { Text("Order Blocks") }
                    )
                }
                item {
                    FilterChip(
                        selected = overlayConfig.showFvg,
                        onClick = { onUpdateOverlayConfig { it.copy(showFvg = !it.showFvg) } },
                        label = { Text("FVG") }
                    )
                }
                item {
                    FilterChip(
                        selected = overlayConfig.showLiquiditySweeps,
                        onClick = { onUpdateOverlayConfig { it.copy(showLiquiditySweeps = !it.showLiquiditySweeps) } },
                        label = { Text("Liquidity Sweep") }
                    )
                }
                item {
                    FilterChip(
                        selected = overlayConfig.showBosChoch,
                        onClick = { onUpdateOverlayConfig { it.copy(showBosChoch = !it.showBosChoch) } },
                        label = { Text("BOS / CHoCH") }
                    )
                }
                item {
                    FilterChip(
                        selected = overlayConfig.showPremiumDiscount,
                        onClick = { onUpdateOverlayConfig { it.copy(showPremiumDiscount = !it.showPremiumDiscount) } },
                        label = { Text("Prem / Disc") }
                    )
                }
                item {
                    FilterChip(
                        selected = overlayConfig.showEma,
                        onClick = { onUpdateOverlayConfig { it.copy(showEma = !it.showEma) } },
                        label = { Text("EMA 20/50") }
                    )
                }
                item {
                    FilterChip(
                        selected = overlayConfig.showRsiPane,
                        onClick = { onUpdateOverlayConfig { it.copy(showRsiPane = !it.showRsiPane) } },
                        label = { Text("RSI") }
                    )
                }
                item {
                    FilterChip(
                        selected = overlayConfig.showMacdPane,
                        onClick = { onUpdateOverlayConfig { it.copy(showMacdPane = !it.showMacdPane) } },
                        label = { Text("MACD") }
                    )
                }
                item {
                    FilterChip(
                        selected = overlayConfig.showObvPane,
                        onClick = { onUpdateOverlayConfig { it.copy(showObvPane = !it.showObvPane) } },
                        label = { Text("OBV") }
                    )
                }
                item {
                    FilterChip(
                        selected = overlayConfig.showVolumePane,
                        onClick = { onUpdateOverlayConfig { it.copy(showVolumePane = !it.showVolumePane) } },
                        label = { Text("Vol") }
                    )
                }
            }
        }

        // Main Interactive SMC Chart + Below-Chart Indicators (RSI, MACD, OBV, Volume)
        item(key = "smc_chart") {
            if (analysis == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                SmcCandlestickChart(
                    analysis = analysis,
                    decimals = instrument.decimals,
                    overlayConfig = overlayConfig,
                    signal = signal
                )
            }
        }

        // Color-Coded SMC Legend & Active Level Summary
        if (analysis != null) {
            item(key = "smc_legend") {
                Surface(
                    color = tradingColors.glassSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Smart Money Concepts Breakdown (${selectedTimeframe.label})", style = MaterialTheme.typography.titleSmall)

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LegendDot("Order Block (OB+/OB-)", tradingColors.bullish)
                            LegendDot("FVG Imbalance", tradingColors.fvgBullish)
                            LegendDot("Liquidity Sweep", tradingColors.liquiditySweep)
                            LegendDot("BOS", tradingColors.structureBos)
                            LegendDot("CHoCH", tradingColors.structureChoch)
                            LegendDot("Discount (Buy)", tradingColors.bullish)
                            LegendDot("Premium (Sell)", tradingColors.bearish)
                        }

                        PremiumDiscountMeter(
                            pct = analysis.premiumDiscount.currentPricePct,
                            zone = analysis.premiumDiscount.currentZone
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Low ${SmcTechnicalEngine.formatPrice(analysis.premiumDiscount.swingLow, instrument.decimals)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tradingColors.bullish
                            )
                            Text(
                                text = "EQ ${SmcTechnicalEngine.formatPrice(analysis.premiumDiscount.equilibrium, instrument.decimals)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = "High ${SmcTechnicalEngine.formatPrice(analysis.premiumDiscount.swingHigh, instrument.decimals)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tradingColors.bearish
                            )
                        }

                        val openObs = analysis.orderBlocks.count { !it.mitigated }
                        val openFvgs = analysis.fvgs.count { !it.mitigated }
                        val sweepCount = analysis.sweeps.size
                        val lastBreak = analysis.structureBreaks.lastOrNull()
                        Text(
                            text = "Order Blocks: $openObs  •  Unmitigated FVGs: $openFvgs  •  Liquidity Sweeps: $sweepCount  •  Structure: ${
                                lastBreak?.let { "${it.kind.label} ${if (it.direction == Direction.BULLISH) "Bullish" else "Bearish"}" } ?: "Range"
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Technical Trade Signal & Recommendation Card
        if (signal != null) {
            item(key = "trade_signal_card") {
                Surface(
                    color = tradingColors.glassSurface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Technical Trade Recommendation", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Confidence ${signal.confidence}% • R:R 1:${String.format(Locale.US, "%.1f", signal.riskReward)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SignalDirectionBadge(signal.direction)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LevelBox("ENTRY", SmcTechnicalEngine.formatPrice(signal.entryPrice, instrument.decimals), MaterialTheme.colorScheme.onSurface)
                            LevelBox("STOP LOSS", SmcTechnicalEngine.formatPrice(signal.stopLoss, instrument.decimals), tradingColors.bearish)
                            LevelBox("TP 1", SmcTechnicalEngine.formatPrice(signal.takeProfit1, instrument.decimals), tradingColors.bullish)
                            LevelBox("TP 2", SmcTechnicalEngine.formatPrice(signal.takeProfit2, instrument.decimals), tradingColors.bullish)
                        }

                        signal.reasons.forEach { reason ->
                            Text("• $reason", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenAddAlert(instrument, signal.entryPrice) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chart_set_alert_button")
                            ) {
                                Icon(Icons.Rounded.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Set Alert")
                            }
                            Button(
                                onClick = {
                                    val side = if (signal.direction.name.contains("SELL")) TradeSide.SHORT else TradeSide.LONG
                                    onOpenAddPosition(instrument, side, signal.entryPrice, signal.stopLoss, signal.takeProfit2)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chart_log_trade_button")
                            ) {
                                Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Track Trade")
                            }
                        }
                    }
                }
            }
        }

        // Multi-Timeframe Confluence Table (All 7 Timeframes)
        if (mtfMatrix.isNotEmpty()) {
            item(key = "mtf_matrix") {
                Surface(
                    color = tradingColors.glassSurface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("All-Timeframe SMC Matrix", style = MaterialTheme.typography.titleMedium)
                        mtfMatrix.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(row.timeframe.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(36.dp))
                                ZonePill(row.zone, row.zonePct)
                                Text(row.structureSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "RSI ${String.format(Locale.US, "%.0f", row.rsi)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                SignalDirectionBadge(row.direction)
                            }
                            if (idx < mtfMatrix.lastIndex) HorizontalDivider(color = tradingColors.chartGrid)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LevelBox(title: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge.merge(MonoNumberStyle), color = color, fontWeight = FontWeight.Bold)
    }
}
