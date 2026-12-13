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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.AssetClass
import com.example.domain.model.Candle
import com.example.domain.model.DashboardPreferences
import com.example.domain.model.DashboardWidgetId
import com.example.domain.model.MarketInstrument
import com.example.domain.model.ThemeMode
import com.example.domain.model.TradeSignal
import com.example.ui.components.AssetSymbolAvatar
import com.example.ui.components.MiniSparkline
import com.example.ui.components.SignalConfidencePill
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.QuantTheme
import java.util.Locale

@Composable
fun MoreScreen(
    instruments: List<MarketInstrument>,
    signals: List<TradeSignal>,
    sparklines: Map<String, List<Candle>>,
    preferences: DashboardPreferences,
    activeAlertsCount: Int,
    openPositionsCount: Int,
    onTogglePin: (String) -> Unit,
    onOpenChart: (String) -> Unit,
    onOpenPortfolio: () -> Unit,
    onOpenAlertsSheet: () -> Unit,
    onOpenCustomizeWidgets: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit
) {
    var selectedCategory by remember { mutableStateOf<AssetClass?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val signalBySymbol = remember(signals) { signals.associateBy { it.symbol } }
    val tradingColors = QuantTheme.tradingColors

    val filtered = remember(instruments, selectedCategory, searchQuery) {
        instruments.filter { inst ->
            val catMatch = selectedCategory == null || inst.assetClass == selectedCategory
            val q = searchQuery.trim().lowercase(Locale.US)
            val textMatch = q.isEmpty() ||
                inst.symbol.lowercase(Locale.US).contains(q) ||
                inst.displayName.lowercase(Locale.US).contains(q)
            catMatch && textMatch
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Quick Controls: Alerts Center + Customize Widgets + Theme Mode
        item(key = "more_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = tradingColors.glassSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenPortfolio)
                        .testTag("settings_portfolio_card")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = tradingColors.bullish)
                            Column {
                                Text("Portfolio Tracker", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("$openPositionsCount Open Positions • P&L & Margin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open portfolio", tint = tradingColors.activeBlue)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = tradingColors.glassSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenAlertsSheet)
                            .testTag("more_alerts_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = tradingColors.brandGold)
                            Column {
                                Text("SMC Alerts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("$activeAlertsCount Active", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    Surface(
                        color = tradingColors.glassSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenCustomizeWidgets)
                            .testTag("customize_widgets_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, tint = tradingColors.activeBlue)
                            Column {
                                Text("Widgets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${preferences.pinnedSymbols.size} Pinned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Theme Selector Row
                Surface(
                    color = tradingColors.glassSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Theme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val icon = when (mode) {
                                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                                }
                                FilterChip(
                                    selected = preferences.parsedThemeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Market Watch Header + Search + Category Tabs (Matches Screen 4 in Reference)
        item(key = "market_watch_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Market Watch",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Forex, Gold, Oil, Bitcoin...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("markets_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "all_markets") {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All (${instruments.size})") }
                        )
                    }
                    items(AssetClass.entries, key = { it.name }) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category.label) }
                        )
                    }
                }
            }
        }

        items(filtered, key = { it.symbol }) { inst ->
            val sig = signalBySymbol[inst.symbol]
            val up = inst.changePct24h >= 0.0
            val isPinned = inst.symbol in preferences.pinnedSymbols

            Surface(
                color = tradingColors.glassSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(14.dp))
                    .clickable { onOpenChart(inst.symbol) }
                    .testTag("market_card_${inst.symbol}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1.25f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AssetSymbolAvatar(inst.symbol, inst.assetClass, size = 32.dp)
                        Column {
                            Text(inst.symbol.replace("/", ""), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = inst.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    MiniSparkline(
                        candles = sparklines[inst.symbol].orEmpty(),
                        positive = up,
                        showAreaFill = false,
                        modifier = Modifier
                            .width(70.dp)
                            .height(26.dp)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = SmcTechnicalEngine.formatPrice(inst.livePrice, inst.decimals),
                                style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = String.format(Locale.US, "%+.2f%%", inst.changePct24h),
                                style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                                color = if (up) tradingColors.bullish else tradingColors.bearish
                            )
                            if (sig != null) {
                                Spacer(Modifier.height(2.dp))
                                SignalConfidencePill(signal = sig, compact = true)
                            }
                        }
                        IconButton(onClick = { onTogglePin(inst.symbol) }) {
                            Icon(
                                imageVector = if (isPinned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (isPinned) "Unpin widget" else "Pin to custom widgets",
                                tint = if (isPinned) tradingColors.brandGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeWidgetsModal(
    preferences: DashboardPreferences,
    instruments: List<MarketInstrument>,
    onTogglePinSymbol: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (List<DashboardWidgetId>, Set<DashboardWidgetId>) -> Unit
) {
    var order by remember(preferences) { mutableStateOf(preferences.orderedAllWidgets()) }
    var hidden by remember(preferences) {
        mutableStateOf(preferences.hiddenWidgets.mapNotNull { DashboardWidgetId.fromRaw(it) }.toSet())
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Custom Widgets & Pinned Markets", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Pin tickers to your Custom Widgets tray or configure terminal modules.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(instruments, key = { it.symbol }) { inst ->
                    val pinned = inst.symbol in preferences.pinnedSymbols
                    FilterChip(
                        selected = pinned,
                        onClick = { onTogglePinSymbol(inst.symbol) },
                        label = { Text(inst.symbol) }
                    )
                }
            }

            HorizontalDivider()

            order.take(4).forEachIndexed { idx, widget ->
                val isVisible = widget !in hidden
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(widget.title, style = MaterialTheme.typography.titleSmall)
                            Text(widget.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                enabled = idx > 0,
                                onClick = {
                                    val mutable = order.toMutableList()
                                    val item = mutable.removeAt(idx)
                                    mutable.add(idx - 1, item)
                                    order = mutable
                                }
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                            }
                            IconButton(
                                enabled = idx < order.lastIndex,
                                onClick = {
                                    val mutable = order.toMutableList()
                                    val item = mutable.removeAt(idx)
                                    mutable.add(idx + 1, item)
                                    order = mutable
                                }
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                            }
                            Switch(
                                checked = isVisible,
                                onCheckedChange = { checked ->
                                    hidden = if (checked) hidden - widget else hidden + widget
                                }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onSave(order, hidden) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp)
                    .testTag("save_widgets_button")
            ) {
                Text("Save Widget Preferences")
            }
        }
    }
}
