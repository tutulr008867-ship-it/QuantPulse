package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.AssetClass
import com.example.domain.model.Candle
import com.example.domain.model.MarketInstrument
import com.example.domain.model.PortfolioPosition
import com.example.domain.model.PositionStatus
import com.example.domain.model.TradeSide
import com.example.ui.components.AssetSymbolAvatar
import com.example.ui.components.MiniSparkline
import com.example.ui.components.formatUsd
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.QuantTheme
import com.example.ui.viewmodel.UiState
import java.util.Locale

private enum class PortfolioSubTab(val label: String) {
    OPEN("Open Trades"),
    HISTORY("History"),
    STATISTICS("Statistics")
}

@Composable
fun PortfolioScreen(
    positionsState: UiState<List<PortfolioPosition>>,
    instruments: List<MarketInstrument>,
    onOpenAddPosition: () -> Unit,
    onClosePosition: (PortfolioPosition, Double) -> Unit,
    onDeletePosition: (String) -> Unit,
    onOpenChart: (String) -> Unit
) {
    val tradingColors = QuantTheme.tradingColors
    val instMap = remember(instruments) { instruments.associateBy { it.symbol } }
    var activeTab by remember { mutableStateOf(PortfolioSubTab.OPEN) }

    Box(modifier = Modifier.fillMaxSize()) {
        when (positionsState) {
            UiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Unable to load portfolio", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                    Text(positionsState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            is UiState.Success -> {
                val all = positionsState.data
                val openPositions = all.filter { it.parsedStatus == PositionStatus.OPEN }
                val closedPositions = all.filter { it.parsedStatus == PositionStatus.CLOSED }

                val usedMargin = openPositions.sumOf { it.entryPrice * it.quantity }
                val unrealizedPnl = openPositions.sumOf { p ->
                    val px = instMap[p.symbol]?.livePrice ?: p.entryPrice
                    p.unrealizedPnl(px)
                }
                val realizedPnl = closedPositions.sumOf { it.realizedPnl ?: 0.0 }
                val totalBalance = usedMargin + unrealizedPnl + realizedPnl
                val totalPnl = unrealizedPnl + realizedPnl
                val pnlPct = if (usedMargin > 0.0) (totalPnl / usedMargin) * 100.0 else 0.0
                val freeMargin = (totalBalance - usedMargin).coerceAtLeast(0.0)
                val marginLevelPct = if (usedMargin > 0.0) (totalBalance / usedMargin) * 100.0 else 0.0
                val winRate = if (closedPositions.isEmpty()) 0.0 else {
                    (closedPositions.count { (it.realizedPnl ?: 0.0) > 0.0 }.toDouble() / closedPositions.size) * 100.0
                }

                // Equity curve points for the hero sparkline
                val equitySpark = remember(totalBalance, totalPnl) {
                    val base = (totalBalance - totalPnl).coerceAtLeast(1.0)
                    (0..14).map { i ->
                        val frac = i / 14.0
                        val wave = kotlin.math.sin(i * 0.7) * (kotlin.math.abs(totalPnl) * 0.12 + 0.5)
                        val v = base + totalPnl * frac + wave
                        Candle(i.toLong(), v, v, v, v, 0.0)
                    }
                }

                val exposureByAsset = AssetClass.entries.map { ac ->
                    val sum = openPositions.filter { it.parsedAssetClass == ac }.sumOf { it.entryPrice * it.quantity }
                    ac to sum
                }
                val totalExp = exposureByAsset.sumOf { it.second }.coerceAtLeast(1.0)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Total Balance Hero Card with Glowing Equity Sparkline (Matches Screen 5)
                    item(key = "portfolio_hero") {
                        Surface(
                            color = tradingColors.glassSurface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(18.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Total Balance",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatUsd(totalBalance),
                                        style = MaterialTheme.typography.headlineMedium.merge(MonoNumberStyle),
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    val pos = totalPnl >= 0.0
                                    Text(
                                        text = "${if (pos) "▲ +" else "▼ "}${formatUsd(totalPnl)} (${String.format(Locale.US, "%+.2f%%", pnlPct)})",
                                        style = MaterialTheme.typography.labelLarge.merge(MonoNumberStyle),
                                        color = if (pos) tradingColors.bullish else tradingColors.bearish,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                MiniSparkline(
                                    candles = equitySpark,
                                    positive = totalPnl >= 0.0,
                                    showAreaFill = true,
                                    modifier = Modifier
                                        .width(116.dp)
                                        .height(54.dp)
                                )
                            }
                        }
                    }

                    // 2. Segmented Pill Switcher: Open Trades (N) | History | Statistics
                    item(key = "portfolio_tabs") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PortfolioSubTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                val title = if (tab == PortfolioSubTab.OPEN) "${tab.label} (${openPositions.size})" else tab.label
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) tradingColors.activeBlue else MaterialTheme.colorScheme.surface)
                                        .border(1.dp, if (selected) tradingColors.activeBlue else tradingColors.cardBorder, RoundedCornerShape(10.dp))
                                        .clickable { activeTab = tab }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    if (activeTab == PortfolioSubTab.STATISTICS) {
                        item(key = "portfolio_stats") {
                            Surface(
                                color = tradingColors.glassSurface,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(18.dp))
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("Performance & Asset Exposure", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("Realized P&L", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                text = "${if (realizedPnl >= 0) "+" else ""}${formatUsd(realizedPnl)}",
                                                style = MaterialTheme.typography.titleMedium.merge(MonoNumberStyle),
                                                color = if (realizedPnl >= 0) tradingColors.bullish else tradingColors.bearish,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Column {
                                            Text("Closed Win Rate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                text = if (closedPositions.isEmpty()) "—" else String.format(Locale.US, "%.0f%%", winRate),
                                                style = MaterialTheme.typography.titleMedium.merge(MonoNumberStyle),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Open / Closed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                text = "${openPositions.size} / ${closedPositions.size}",
                                                style = MaterialTheme.typography.titleMedium.merge(MonoNumberStyle),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    if (openPositions.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Exposure by Asset Class", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(10.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            ) {
                                                exposureByAsset.forEach { (ac, value) ->
                                                    val frac = (value / totalExp).toFloat()
                                                    if (frac > 0.01f) {
                                                        val color = when (ac) {
                                                            AssetClass.FOREX -> tradingColors.activeBlue
                                                            AssetClass.METAL -> tradingColors.brandGold
                                                            AssetClass.ENERGY -> tradingColors.fvgBearish
                                                            AssetClass.CRYPTO -> tradingColors.rsiLine
                                                        }
                                                        Box(modifier = Modifier.weight(frac).fillMaxHeight().background(color))
                                                    }
                                                }
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                exposureByAsset.forEach { (ac, value) ->
                                                    val pct = ((value / totalExp) * 100).toInt()
                                                    Text("${ac.shortCode} $pct%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val displayed = if (activeTab == PortfolioSubTab.HISTORY) closedPositions else openPositions
                        if (displayed.isEmpty()) {
                            item(key = "portfolio_empty") {
                                Surface(
                                    color = tradingColors.glassSurface,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(18.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = tradingColors.activeBlue, modifier = Modifier.size(36.dp))
                                        Text(
                                            text = if (activeTab == PortfolioSubTab.HISTORY) "No closed trades recorded yet" else "No open trades tracked",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Log any Forex, Metal, Energy, or Crypto position to track live mark-to-market P&L and margin.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (activeTab == PortfolioSubTab.OPEN) {
                                            Button(onClick = onOpenAddPosition) {
                                                Text("Log Position")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        items(displayed, key = { it.id }) { pos ->
                            val inst = instMap[pos.symbol]
                            val dec = inst?.decimals ?: 2
                            val livePrice = inst?.livePrice ?: pos.entryPrice
                            val pnl = if (pos.parsedStatus == PositionStatus.OPEN) pos.unrealizedPnl(livePrice) else (pos.realizedPnl ?: 0.0)
                            val pnlPct = pos.unrealizedPnlPct(if (pos.parsedStatus == PositionStatus.OPEN) livePrice else (pos.exitPrice ?: pos.entryPrice))
                            val posUp = pnl >= 0.0

                            Surface(
                                color = tradingColors.glassSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(16.dp))
                                    .testTag("position_card_${pos.id}")
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            AssetSymbolAvatar(pos.symbol, pos.parsedAssetClass, size = 34.dp)
                                            Column {
                                                Text(pos.symbol, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text(
                                                    text = "${if (pos.parsedSide == TradeSide.LONG) "Buy" else "Sell"} ${String.format(Locale.US, "%.4f", pos.quantity).trimEnd('0').trimEnd('.')}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Text(
                                            text = SmcTechnicalEngine.formatPrice(if (pos.parsedStatus == PositionStatus.OPEN) livePrice else (pos.exitPrice ?: pos.entryPrice), dec),
                                            style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                                            fontWeight = FontWeight.SemiBold
                                        )

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "${if (posUp) "+" else ""}${formatUsd(pnl)}",
                                                style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                                                color = if (posUp) tradingColors.bullish else tradingColors.bearish,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = String.format(Locale.US, "(%+.2f%%)", pnlPct),
                                                style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                                                color = if (posUp) tradingColors.bullish else tradingColors.bearish
                                            )
                                        }
                                    }

                                    if (pos.stopLoss != null || pos.takeProfit != null || !pos.notes.isNullOrBlank()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text("Entry ${SmcTechnicalEngine.formatPrice(pos.entryPrice, dec)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            pos.stopLoss?.let {
                                                Text("SL ${SmcTechnicalEngine.formatPrice(it, dec)}", style = MaterialTheme.typography.labelSmall, color = tradingColors.bearish)
                                            }
                                            pos.takeProfit?.let {
                                                Text("TP ${SmcTechnicalEngine.formatPrice(it, dec)}", style = MaterialTheme.typography.labelSmall, color = tradingColors.bullish)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onOpenChart(pos.symbol) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Chart")
                                        }
                                        if (pos.parsedStatus == PositionStatus.OPEN) {
                                            Button(
                                                onClick = { onClosePosition(pos, livePrice) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Close")
                                            }
                                        }
                                        IconButton(onClick = { onDeletePosition(pos.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete position", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom 3-Column Margin Card (Matches Screen 5 bottom)
                    item(key = "portfolio_margin_summary") {
                        Surface(
                            color = tradingColors.glassSurface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text("Free Margin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatUsd(freeMargin), style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle), fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Used Margin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatUsd(usedMargin), style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle), fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Margin Level", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (usedMargin <= 0.0) "—" else String.format(Locale.US, "%.1f%%", marginLevelPct),
                                        style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenAddPosition,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_position_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add portfolio position")
        }
    }
}
