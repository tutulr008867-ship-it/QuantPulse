package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.AlertRule
import com.example.domain.model.AssetClass
import com.example.domain.model.FeedStatus
import com.example.domain.model.MarketInstrument
import com.example.domain.model.NewsArticle
import com.example.domain.model.SignalDirection
import com.example.domain.model.SmcAnalysis
import com.example.domain.model.SmcOverlayConfig
import com.example.domain.model.Timeframe
import com.example.domain.model.TradeSignal
import com.example.ui.charts.SmcCandlestickChart
import com.example.ui.components.GlassPanel
import com.example.ui.components.MarketStatusPill
import com.example.ui.components.SignalConfidencePill
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.QuantTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketsTerminalScreen(
    instruments: List<MarketInstrument>,
    selectedSymbol: String,
    selectedTimeframe: Timeframe,
    activeAnalysis: SmcAnalysis?,
    activeSignal: TradeSignal?,
    marketSignals: List<TradeSignal>,
    alerts: List<AlertRule>,
    news: List<NewsArticle>,
    overlayConfig: SmcOverlayConfig,
    onSelectInstrument: (String) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onUpdateOverlayConfig: ((SmcOverlayConfig) -> SmcOverlayConfig) -> Unit,
    onOpenChart: (String) -> Unit,
    onOpenSignalsTab: () -> Unit,
    onOpenNewsTab: () -> Unit,
    onOpenAddAlert: (MarketInstrument, Double?) -> Unit,
    onRefresh: () -> Unit
) {
    val tradingColors = QuantTheme.tradingColors
    var activeCategory by remember { mutableStateOf<AssetClass?>(null) }
    var symbolMenuExpanded by remember { mutableStateOf(false) }
    var showOverlaySheet by remember { mutableStateOf(false) }

    val selectedInst = remember(instruments, selectedSymbol) {
        instruments.firstOrNull { it.symbol == selectedSymbol } ?: instruments.first()
    }

    val quickStripInstruments = remember(instruments, activeCategory) {
        val flagships = listOf("EUR/USD", "XAU/USD", "BTC/USDT", "WTI")
        val flagshipItems = flagships.mapNotNull { sym -> instruments.firstOrNull { it.symbol == sym } }
        val filtered = if (activeCategory == null) {
            (flagshipItems + instruments).distinctBy { it.symbol }
        } else {
            val catItems = instruments.filter { it.assetClass == activeCategory }
            (catItems + flagshipItems).distinctBy { it.symbol }
        }
        filtered
    }

    val featuredSignals = remember(marketSignals, activeCategory) {
        val pool = if (activeCategory == null) marketSignals else marketSignals.filter { it.assetClass == activeCategory }
        val effective = pool.ifEmpty { marketSignals }
        val bestBuy = effective.firstOrNull {
            it.direction == SignalDirection.STRONG_BUY || it.direction == SignalDirection.BUY
        }
        val bestSell = effective.firstOrNull {
            it.direction == SignalDirection.STRONG_SELL || it.direction == SignalDirection.SELL
        }
        listOfNotNull(bestBuy, bestSell)
            .ifEmpty { effective.take(2) }
            .distinctBy { it.id }
            .let { list ->
                if (list.size < 2) (list + effective.filter { it !in list }).take(2) else list
            }
    }

    val activeSymbolAlert = remember(alerts, selectedInst.symbol) {
        alerts.firstOrNull { it.enabled && it.symbol == selectedInst.symbol }
            ?: alerts.firstOrNull { it.enabled }
    }

    val instBySymbol = remember(instruments) { instruments.associateBy { it.symbol } }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Glowing Category Pills (ALL | FOREX | METALS | ENERGY | CRYPTO)
            item(key = "category_pills") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "cat_all") {
                        CategoryPillChip(
                            label = "ALL",
                            accent = tradingColors.magentaAccent,
                            selected = activeCategory == null,
                            onClick = { activeCategory = null },
                            modifier = Modifier.testTag("tab_ALL")
                        )
                    }
                    items(AssetClass.entries, key = { it.name }) { cat ->
                        val accent = when (cat) {
                            AssetClass.FOREX -> tradingColors.activeBlue
                            AssetClass.METAL -> tradingColors.fvgBearish
                            AssetClass.ENERGY -> tradingColors.fvgBullish
                            AssetClass.CRYPTO -> tradingColors.brandGold
                        }
                        CategoryPillChip(
                            label = cat.label.uppercase(Locale.US),
                            accent = accent,
                            selected = activeCategory == cat,
                            onClick = {
                                activeCategory = cat
                                val firstInCat = instruments.firstOrNull { it.assetClass == cat }
                                if (firstInCat != null && selectedInst.assetClass != cat) {
                                    onSelectInstrument(firstInCat.symbol)
                                }
                            },
                            modifier = Modifier.testTag("tab_${cat.name}")
                        )
                    }
                }
            }

            // 2. Neon-Bordered Quick Ticker Strip (EUR/USD, XAU/USD, BTC/USD, CRUDE OIL...)
            item(key = "neon_quick_tickers") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickStripInstruments, key = { it.symbol }) { inst ->
                        val isSelected = inst.symbol == selectedInst.symbol
                        val up = inst.changePct24h >= 0.0
                        val cardAccent = when (inst.assetClass) {
                            AssetClass.FOREX -> tradingColors.fvgBearish
                            AssetClass.METAL -> tradingColors.bullish
                            AssetClass.CRYPTO -> tradingColors.rsiLine
                            AssetClass.ENERGY -> tradingColors.structureBos
                        }
                        val tickerTitle = if (inst.symbol == "WTI") "CRUDE OIL" else inst.symbol
                        Box(
                            modifier = Modifier
                                .width(136.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            cardAccent.copy(alpha = if (isSelected) 0.28f else 0.14f),
                                            tradingColors.glassSurface
                                        )
                                    )
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = cardAccent.copy(alpha = if (isSelected) 0.95f else 0.55f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectInstrument(inst.symbol) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("quick_ticker_${inst.symbol}")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tickerTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (inst.feedStatus == FeedStatus.CLOSED) {
                                        Text(
                                            text = "CLOSED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tradingColors.brandGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = SmcTechnicalEngine.formatPrice(inst.livePrice, inst.decimals),
                                        style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = String.format(Locale.US, "(%+.2f%%)", inst.changePct24h),
                                        style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                                        color = if (up) tradingColors.bullish else tradingColors.bearish,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Hero Interactive SMC Chart Glass Card (Title + Confidence Pill + Alert Strip + Chart + Volume/RSI/MACD)
            item(key = "hero_chart_panel") {
                val up = selectedInst.changePct24h >= 0.0
                val deltaColor = if (up) tradingColors.bullish else tradingColors.bearish
                val currentAnalysis = activeAnalysis?.takeIf { it.symbol == selectedInst.symbol }
                val currentSignal = activeSignal?.takeIf { it.symbol == selectedInst.symbol }

                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top Symbol Title & Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { symbolMenuExpanded = true }
                                        .padding(vertical = 2.dp)
                                        .testTag("symbol_dropdown_button"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${selectedInst.symbol} • ${selectedInst.displayName} • ${selectedTimeframe.label} • ${
                                            SmcTechnicalEngine.formatPrice(selectedInst.livePrice, selectedInst.decimals)
                                        }",
                                        style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = String.format(Locale.US, "(%+.2f%%)", selectedInst.changePct24h),
                                        style = MaterialTheme.typography.labelMedium.merge(MonoNumberStyle),
                                        fontWeight = FontWeight.Bold,
                                        color = deltaColor,
                                        maxLines = 1
                                    )
                                }
                                DropdownMenu(
                                    expanded = symbolMenuExpanded,
                                    onDismissRequest = { symbolMenuExpanded = false }
                                ) {
                                    instruments.forEach { item ->
                                        DropdownMenuItem(
                                            text = { Text("${item.symbol} — ${item.displayName}") },
                                            onClick = {
                                                onSelectInstrument(item.symbol)
                                                symbolMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showOverlaySheet = true },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("terminal_overlays_button")
                                ) {
                                    Icon(Icons.Rounded.Tune, contentDescription = "Toggle chart indicators and SMC overlays", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh quotes", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onOpenChart(selectedInst.symbol) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("terminal_expand_chart_button")
                                ) {
                                    Icon(Icons.Rounded.OpenInFull, contentDescription = "Open full analysis chart", modifier = Modifier.size(17.dp))
                                }
                            }
                        }

                        // Confidence % Pill + Market Open/Closed Badge + Active Price Alert Banner
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (currentSignal != null) {
                                    SignalConfidencePill(
                                        signal = currentSignal,
                                        compact = false,
                                        modifier = Modifier.testTag("terminal_signal_confidence")
                                    )
                                }
                                MarketStatusPill(
                                    feedStatus = selectedInst.feedStatus,
                                    modifier = Modifier.testTag("terminal_market_status")
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenAddAlert(selectedInst, selectedInst.livePrice) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("terminal_quick_alert_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (activeSymbolAlert != null) Icons.Rounded.NotificationsActive else Icons.Rounded.AddAlert,
                                    contentDescription = "Arm price alert",
                                    tint = tradingColors.brandGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (activeSymbolAlert != null) {
                                        val pxTxt = if (activeSymbolAlert.targetPrice > 0.0) {
                                            " • ${SmcTechnicalEngine.formatPrice(activeSymbolAlert.targetPrice, selectedInst.decimals)}"
                                        } else ""
                                        "Alert Active$pxTxt"
                                    } else {
                                        "Arm Alert"
                                    },
                                    style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        // Compact Timeframe Selector Pills
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(Timeframe.entries, key = { it.name }) { tf ->
                                val selected = tf == selectedTimeframe
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) tradingColors.activeBlue else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                        .clickable { onSelectTimeframe(tf) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                        .testTag("terminal_tf_${tf.label}")
                                ) {
                                    Text(
                                        text = tf.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // Interactive SMC Chart + Volume + RSI(14) + MACD(12, 26, 9)
                        if (currentAnalysis == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(250.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        } else {
                            SmcCandlestickChart(
                                analysis = currentAnalysis,
                                decimals = selectedInst.decimals,
                                overlayConfig = overlayConfig,
                                signal = currentSignal,
                                chartHeight = 236.dp
                            )
                        }
                    }
                }
            }

            // 4. TECHNICAL SIGNALS & RECOMMENDATIONS Section
            item(key = "technical_signals_section") {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TECHNICAL SIGNALS & RECOMMENDATIONS (${selectedTimeframe.label})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "All Signals",
                                style = MaterialTheme.typography.labelMedium,
                                color = tradingColors.activeBlue,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onOpenSignalsTab)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("view_all_signals_link")
                            )
                        }

                        featuredSignals.forEach { sig ->
                            val decimals = instBySymbol[sig.symbol]?.decimals ?: 2
                            val isSell = sig.direction == SignalDirection.SELL || sig.direction == SignalDirection.STRONG_SELL
                            val isBuy = sig.direction == SignalDirection.BUY || sig.direction == SignalDirection.STRONG_BUY
                            val cardColor = when {
                                isBuy -> tradingColors.bullish
                                isSell -> tradingColors.bearish
                                else -> tradingColors.activeBlue
                            }
                            val orderLabel = when (sig.direction) {
                                SignalDirection.STRONG_BUY -> "BUY LIMIT"
                                SignalDirection.BUY -> "BUY SETUP"
                                SignalDirection.STRONG_SELL -> "SELL LIMIT"
                                SignalDirection.SELL -> "SELL SETUP"
                                SignalDirection.NEUTRAL -> "WATCH"
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                cardColor.copy(alpha = 0.42f),
                                                cardColor.copy(alpha = 0.22f)
                                            )
                                        )
                                    )
                                    .border(1.dp, cardColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                    .clickable { onOpenChart(sig.symbol) }
                                    .padding(12.dp)
                                    .testTag("featured_signal_${sig.symbol}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "SIGNAL: $orderLabel • ${sig.symbol}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            color = cardColor.copy(alpha = 0.30f),
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.border(1.dp, cardColor.copy(alpha = 0.7f), RoundedCornerShape(50))
                                        ) {
                                            Text(
                                                text = "${sig.confidence}% CONFIDENCE",
                                                style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Text(
                                            text = SmcTechnicalEngine.formatPrice(sig.entryPrice, decimals),
                                            style = MaterialTheme.typography.titleLarge.merge(MonoNumberStyle),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "SL: ${SmcTechnicalEngine.formatPrice(sig.stopLoss, decimals)}   TP1: ${
                                                SmcTechnicalEngine.formatPrice(sig.takeProfit1, decimals)
                                            }   TP2: ${SmcTechnicalEngine.formatPrice(sig.takeProfit2, decimals)}",
                                            style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Text(
                                        text = sig.reasons.firstOrNull() ?: "${sig.zone.label} zone confluence",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. REAL-TIME MARKET NEWS Compact Glass Panel
            item(key = "realtime_news_panel") {
                val topArticles = news.take(2)
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Newspaper, contentDescription = null, tint = tradingColors.activeBlue, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "REAL-TIME MARKET NEWS",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = "View All News",
                                style = MaterialTheme.typography.labelMedium,
                                color = tradingColors.activeBlue,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onOpenNewsTab)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("view_all_news_link")
                            )
                        }

                        if (topArticles.isEmpty()) {
                            Text(
                                text = "Syncing breaking Forex, Metals, Energy & Crypto headlines…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                val first = topArticles.first()
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(onClick = onOpenNewsTab),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "BREAKING: ${first.title}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "• ${formatRelativeTime(first.publishedAtMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!first.imageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = first.imageUrl,
                                            contentDescription = first.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(R.drawable.img_terminal_hero_1797120949091),
                                            contentDescription = first.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    }
                                }

                                topArticles.getOrNull(1)?.let { second ->
                                    Column(
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .clickable(onClick = onOpenNewsTab),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Bolt,
                                                contentDescription = null,
                                                tint = tradingColors.brandGold,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "${second.assetClass?.shortCode ?: "MKT"}: ${second.title}",
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "• ${formatRelativeTime(second.publishedAtMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                            Text(
                                text = "Real-time alert feed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOverlaySheet) {
        ModalBottomSheet(onDismissRequest = { showOverlaySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Chart Overlays & Indicators", style = MaterialTheme.typography.headlineSmall)
                OverlayToggleRow("Premium & Discount Zones", overlayConfig.showPremiumDiscount) {
                    onUpdateOverlayConfig { c -> c.copy(showPremiumDiscount = !c.showPremiumDiscount) }
                }
                OverlayToggleRow("Liquidity Sweeps", overlayConfig.showLiquiditySweeps) {
                    onUpdateOverlayConfig { c -> c.copy(showLiquiditySweeps = !c.showLiquiditySweeps) }
                }
                OverlayToggleRow("BOS / CHoCH Structure", overlayConfig.showBosChoch) {
                    onUpdateOverlayConfig { c -> c.copy(showBosChoch = !c.showBosChoch) }
                }
                OverlayToggleRow("Order Blocks (OB+/OB-)", overlayConfig.showOrderBlocks) {
                    onUpdateOverlayConfig { c -> c.copy(showOrderBlocks = !c.showOrderBlocks) }
                }
                OverlayToggleRow("Fair Value Gaps (FVG)", overlayConfig.showFvg) {
                    onUpdateOverlayConfig { c -> c.copy(showFvg = !c.showFvg) }
                }
                OverlayToggleRow("EMA 20 / 50", overlayConfig.showEma) {
                    onUpdateOverlayConfig { c -> c.copy(showEma = !c.showEma) }
                }
                HorizontalDivider(color = tradingColors.chartGrid)
                OverlayToggleRow("Volume Bars Below Chart", overlayConfig.showVolumePane) {
                    onUpdateOverlayConfig { c -> c.copy(showVolumePane = !c.showVolumePane) }
                }
                OverlayToggleRow("RSI (14) Below Chart", overlayConfig.showRsiPane) {
                    onUpdateOverlayConfig { c -> c.copy(showRsiPane = !c.showRsiPane) }
                }
                OverlayToggleRow("MACD (12, 26, 9) Below Chart", overlayConfig.showMacdPane) {
                    onUpdateOverlayConfig { c -> c.copy(showMacdPane = !c.showMacdPane) }
                }
                OverlayToggleRow("OBV (On-Balance Volume) Below Chart", overlayConfig.showObvPane) {
                    onUpdateOverlayConfig { c -> c.copy(showObvPane = !c.showObvPane) }
                }
                Button(
                    onClick = { showOverlaySheet = false },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp)
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun CategoryPillChip(
    label: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) accent.copy(alpha = 0.22f) else QuantTheme.tradingColors.glassSurface)
                .border(
                    width = if (selected) 1.4.dp else 1.dp,
                    color = if (selected) accent else accent.copy(alpha = 0.50f),
                    shape = RoundedCornerShape(50)
                )
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) MaterialTheme.colorScheme.onSurface else accent
            )
        }
        if (selected) {
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
        }
    }
}

@Composable
private fun OverlayToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
