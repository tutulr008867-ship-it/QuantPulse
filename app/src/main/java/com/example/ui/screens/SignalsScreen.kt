package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.AssetClass
import com.example.domain.model.MarketInstrument
import com.example.domain.model.SignalDirection
import com.example.domain.model.SmcAnalysis
import com.example.domain.model.Timeframe
import com.example.domain.model.TradeSide
import com.example.domain.model.TradeSignal
import com.example.ui.charts.MiniSmcZonesChart
import com.example.ui.components.AssetSymbolAvatar
import com.example.ui.components.PremiumDiscountMeter
import com.example.ui.components.SignalConfidencePill
import com.example.ui.components.ZonePill
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.QuantTheme
import java.util.Locale

private enum class SignalBiasFilter(val label: String) {
    ALL("All"),
    BUY("Buy Setups"),
    SELL("Sell Setups")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignalsScreen(
    signals: List<TradeSignal>,
    analysesBySymbol: Map<String, SmcAnalysis>,
    instruments: List<MarketInstrument>,
    selectedSymbol: String,
    scannerTimeframe: Timeframe,
    onSelectScannerTimeframe: (Timeframe) -> Unit,
    onOpenChart: (String) -> Unit,
    onOpenAddAlert: (MarketInstrument, Double?) -> Unit,
    onOpenAddPosition: (MarketInstrument, TradeSide, Double, Double?, Double?) -> Unit
) {
    var selectedAsset by remember { mutableStateOf<AssetClass?>(null) }
    var biasFilter by remember { mutableStateOf(SignalBiasFilter.ALL) }
    val instMap = remember(instruments) { instruments.associateBy { it.symbol } }
    val tradingColors = QuantTheme.tradingColors

    val filtered = remember(signals, selectedAsset, biasFilter) {
        signals.filter { sig ->
            val assetOk = selectedAsset == null || sig.assetClass == selectedAsset
            val biasOk = when (biasFilter) {
                SignalBiasFilter.ALL -> true
                SignalBiasFilter.BUY -> sig.direction == SignalDirection.STRONG_BUY || sig.direction == SignalDirection.BUY
                SignalBiasFilter.SELL -> sig.direction == SignalDirection.STRONG_SELL || sig.direction == SignalDirection.SELL
            }
            assetOk && biasOk
        }
    }

    val heroSignal = remember(filtered, signals, selectedSymbol) {
        filtered.firstOrNull { it.symbol == selectedSymbol }
            ?: filtered.firstOrNull()
            ?: signals.firstOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(Timeframe.entries, key = { it.name }) { tf ->
                FilterChip(
                    selected = tf == scannerTimeframe,
                    onClick = { onSelectScannerTimeframe(tf) },
                    label = { Text(tf.label, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SignalBiasFilter.entries, key = { it.name }) { f ->
                FilterChip(
                    selected = biasFilter == f,
                    onClick = { biasFilter = f },
                    label = { Text(f.label) }
                )
            }
            item(key = "asset_all") {
                FilterChip(
                    selected = selectedAsset == null,
                    onClick = { selectedAsset = null },
                    label = { Text("All Markets") }
                )
            }
            items(AssetClass.entries, key = { it.name }) { ac ->
                FilterChip(
                    selected = selectedAsset == ac,
                    onClick = { selectedAsset = ac },
                    label = { Text(ac.label) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Trade Signal Card + Smart Money Zones Mini-Chart (Matches Screen 3 in Reference)
            if (heroSignal != null) {
                item(key = "hero_signal") {
                    val heroInst = instMap[heroSignal.symbol]
                    val dec = heroInst?.decimals ?: 2
                    val isSell = heroSignal.direction == SignalDirection.SELL || heroSignal.direction == SignalDirection.STRONG_SELL
                    val accent = if (isSell) tradingColors.bearish else tradingColors.bullish

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            accent.copy(alpha = 0.34f),
                                            tradingColors.glassSurface
                                        )
                                    )
                                )
                                .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                // Glowing circular arrow badge + BUY/SELL + Confidence %
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(accent, accent.copy(alpha = 0.45f))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isSell) Icons.AutoMirrored.Rounded.TrendingDown else Icons.AutoMirrored.Rounded.TrendingUp,
                                            contentDescription = heroSignal.direction.label,
                                            tint = Color.White,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = heroSignal.direction.label,
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            color = accent,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.testTag("hero_signal_confidence")
                                        ) {
                                            Text(
                                                text = "Confidence ${heroSignal.confidence}%",
                                                style = MaterialTheme.typography.labelLarge.merge(MonoNumberStyle),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                // Symbol + Live Price bar
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            AssetSymbolAvatar(heroSignal.symbol, heroSignal.assetClass, size = 24.dp)
                                            Text(heroSignal.symbol, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = SmcTechnicalEngine.formatPrice(heroInst?.livePrice ?: heroSignal.currentPrice, dec),
                                                style = MaterialTheme.typography.titleMedium.merge(MonoNumberStyle),
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (heroInst != null) {
                                                val up = heroInst.changePct24h >= 0.0
                                                Text(
                                                    text = String.format(Locale.US, "%+.2f%%", heroInst.changePct24h),
                                                    style = MaterialTheme.typography.labelMedium.merge(MonoNumberStyle),
                                                    color = if (up) tradingColors.bullish else tradingColors.bearish
                                                )
                                            }
                                        }
                                    }
                                }

                                // Trade Recommendation Checkmarks
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Trade Recommendation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val bandLow = minOf(heroSignal.entryPrice, (heroSignal.entryPrice + heroSignal.stopLoss) * 0.5 + heroSignal.entryPrice * 0.5)
                                    val bandHigh = heroSignal.entryPrice
                                    RecommendationCheckRow(
                                        text = "Entry: ${SmcTechnicalEngine.formatPrice(bandLow, dec)} – ${SmcTechnicalEngine.formatPrice(bandHigh, dec)}",
                                        tint = tradingColors.bullish
                                    )
                                    RecommendationCheckRow(
                                        text = "SL: ${SmcTechnicalEngine.formatPrice(heroSignal.stopLoss, dec)}",
                                        tint = tradingColors.bullish
                                    )
                                    RecommendationCheckRow(
                                        text = "TP1: ${SmcTechnicalEngine.formatPrice(heroSignal.takeProfit1, dec)}  |  TP2: ${SmcTechnicalEngine.formatPrice(heroSignal.takeProfit2, dec)}",
                                        tint = tradingColors.bullish
                                    )
                                }

                                // Analysis Summary
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Analysis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = heroSignal.reasons.joinToString(". "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // View Full Analysis ->
                                OutlinedButton(
                                    onClick = { onOpenChart(heroSignal.symbol) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("view_full_analysis_button")
                                ) {
                                    Text("View Full Analysis")
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                }

                                if (heroInst != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onOpenAddAlert(heroInst, heroSignal.entryPrice) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.AddAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Arm Alert")
                                        }
                                        Button(
                                            onClick = {
                                                val side = if (isSell) TradeSide.SHORT else TradeSide.LONG
                                                onOpenAddPosition(heroInst, side, heroSignal.entryPrice, heroSignal.stopLoss, heroSignal.takeProfit2)
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Track Trade")
                                        }
                                    }
                                }
                            }
                        }

                        // Mini Smart Money Zones Chart with Confidence % Badge
                        analysesBySymbol[heroSignal.symbol]?.let { heroAnalysis ->
                            MiniSmcZonesChart(
                                analysis = heroAnalysis,
                                signal = heroSignal,
                                modifier = Modifier
                                    .clickable { onOpenChart(heroSignal.symbol) }
                                    .testTag("mini_smc_zones_chart")
                            )
                        }
                    }
                }
            }

            item(key = "scanner_header") {
                Text(
                    text = "All Markets Scanner (${scannerTimeframe.label})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(filtered, key = { it.id }) { sig ->
                val inst = instMap[sig.symbol]
                val dec = inst?.decimals ?: 2

                Surface(
                    color = tradingColors.glassSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(16.dp))
                        .clickable { onOpenChart(sig.symbol) }
                        .testTag("signal_card_${sig.symbol}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                AssetSymbolAvatar(sig.symbol, sig.assetClass, size = 30.dp)
                                Column {
                                    Text("${sig.symbol} • ${sig.timeframe.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "R:R 1:${String.format(Locale.US, "%.1f", sig.riskReward)} • RSI ${String.format(Locale.US, "%.1f", sig.rsi)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            SignalConfidencePill(signal = sig, compact = false)
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ZonePill(sig.zone, sig.zonePct)
                            sig.activeBadges.forEach { badge ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        PremiumDiscountMeter(pct = sig.zonePct, zone = sig.zone)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("ENTRY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(SmcTechnicalEngine.formatPrice(sig.entryPrice, dec), style = MaterialTheme.typography.labelLarge.merge(MonoNumberStyle))
                            }
                            Column {
                                Text("STOP LOSS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(SmcTechnicalEngine.formatPrice(sig.stopLoss, dec), style = MaterialTheme.typography.labelLarge.merge(MonoNumberStyle), color = tradingColors.bearish)
                            }
                            Column {
                                Text("TP 1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(SmcTechnicalEngine.formatPrice(sig.takeProfit1, dec), style = MaterialTheme.typography.labelLarge.merge(MonoNumberStyle), color = tradingColors.bullish)
                            }
                            Column {
                                Text("TP 2", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(SmcTechnicalEngine.formatPrice(sig.takeProfit2, dec), style = MaterialTheme.typography.labelLarge.merge(MonoNumberStyle), color = tradingColors.bullish)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationCheckRow(text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium.merge(MonoNumberStyle), color = MaterialTheme.colorScheme.onSurface)
    }
}
