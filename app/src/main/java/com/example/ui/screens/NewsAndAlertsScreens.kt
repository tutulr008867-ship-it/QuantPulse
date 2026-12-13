package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.AlertRule
import com.example.domain.model.AlertType
import com.example.domain.model.AssetClass
import com.example.domain.model.MarketInstrument
import com.example.domain.model.NewsArticle
import com.example.domain.model.NewsImpact
import com.example.domain.model.NewsSentiment
import com.example.domain.model.Timeframe
import com.example.domain.model.TradeSide
import com.example.ui.components.AssetClassBadge
import com.example.ui.components.AssetSymbolAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.QuantTheme
import com.example.ui.viewmodel.UiState
import java.util.Locale

@Composable
fun NewsScreen(
    news: List<NewsArticle>,
    instruments: List<MarketInstrument>,
    pinnedSymbols: List<String>,
    onOpenChart: (String) -> Unit,
    onOpenCustomizeWidgets: () -> Unit,
    onRefreshNews: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<AssetClass?>(null) }
    var showAll by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val tradingColors = QuantTheme.tradingColors

    val filtered = remember(news, selectedCategory) {
        if (selectedCategory == null) news else news.filter { it.assetClass == selectedCategory }
    }
    val displayed = if (showAll) filtered else filtered.take(8)

    val pinnedInstruments = remember(instruments, pinnedSymbols) {
        val pinned = instruments.filter { it.symbol in pinnedSymbols }
        pinned.ifEmpty { instruments.take(4) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header: Realtime News + See All > (Matches Screen 6)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = tradingColors.activeBlue)
                Text("Realtime News", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefreshNews, modifier = Modifier.testTag("news_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh news feed", modifier = Modifier.size(18.dp))
                }
                TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) "Show Less" else "See All >", color = tradingColors.activeBlue)
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "news_all") {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") }
                )
            }
            items(AssetClass.entries, key = { it.name }) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.label) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(displayed, key = { it.id }) { article ->
                Surface(
                    color = tradingColors.glassSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            if (article.url.startsWith("http")) {
                                runCatching { uriHandler.openUri(article.url) }
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left square thumbnail (matches Screen 6 layout)
                        if (!article.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = article.imageUrl,
                                contentDescription = article.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Image(
                                painter = painterResource(R.drawable.img_terminal_hero_1797120949091),
                                contentDescription = article.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = article.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatRelativeTime(article.publishedAtMs)} • ${article.source}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                article.assetClass?.let { AssetClassBadge(it) }
                                val sentColor = when (article.sentiment) {
                                    NewsSentiment.BULLISH -> tradingColors.bullish
                                    NewsSentiment.BEARISH -> tradingColors.bearish
                                    NewsSentiment.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(color = sentColor.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = article.sentiment.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sentColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (article.impact == NewsImpact.HIGH) {
                                    Surface(color = tradingColors.brandGold.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "HIGH",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tradingColors.brandGold,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Custom Widgets Section (Matches Screen 6 bottom)
            item(key = "custom_widgets_tray") {
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = tradingColors.chartGrid)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = tradingColors.activeBlue, modifier = Modifier.size(18.dp))
                            Text("Custom Widgets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = onOpenCustomizeWidgets) {
                            Text("Edit >", color = tradingColors.activeBlue)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(pinnedInstruments, key = { it.symbol }) { inst ->
                            val up = inst.changePct24h >= 0.0
                            Surface(
                                color = tradingColors.glassSurface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .width(142.dp)
                                    .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(14.dp))
                                    .clickable { onOpenChart(inst.symbol) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AssetSymbolAvatar(inst.symbol, inst.assetClass, size = 28.dp)
                                    Column {
                                        Text(inst.symbol.replace("/", ""), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = SmcTechnicalEngine.formatPrice(inst.livePrice, inst.decimals),
                                            style = MaterialTheme.typography.titleSmall.merge(MonoNumberStyle),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%+.2f%%", inst.changePct24h),
                                            style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                                            color = if (up) tradingColors.bullish else tradingColors.bearish
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "add_custom_widget") {
                            Surface(
                                color = tradingColors.glassSurface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(78.dp)
                                    .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(14.dp))
                                    .clickable(onClick = onOpenCustomizeWidgets)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add custom widget", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Add", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsManagementSheet(
    alertsState: UiState<List<AlertRule>>,
    onToggleAlert: (AlertRule) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onOpenNewAlertDialog: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val tradingColors = QuantTheme.tradingColors
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = tradingColors.brandGold)
                    Text("Price & SMC Alerts", style = MaterialTheme.typography.headlineSmall)
                }
                Button(
                    onClick = {
                        onRequestNotificationPermission()
                        onOpenNewAlertDialog()
                    },
                    modifier = Modifier.testTag("new_alert_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Alert")
                }
            }

            when (alertsState) {
                UiState.Loading -> Text("Loading alerts...", style = MaterialTheme.typography.bodySmall)
                is UiState.Error -> Text(alertsState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                is UiState.Success -> {
                    val rules = alertsState.data
                    if (rules.isEmpty()) {
                        Text(
                            text = "No alerts armed yet. Tap New Alert for real-time Price Target, BOS/CHoCH, Liquidity Sweep, FVG, or Premium/Discount Zone notifications.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.height(320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(rules, key = { it.id }) { rule ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                AssetClassBadge(rule.parsedAssetClass)
                                                Text("${rule.symbol} • ${rule.timeframe}", style = MaterialTheme.typography.titleSmall)
                                            }
                                            val desc = if (rule.parsedAlertType.needsTargetPrice) {
                                                "${rule.parsedAlertType.label}: ${rule.targetPrice}"
                                            } else {
                                                rule.parsedAlertType.label
                                            }
                                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            rule.lastMessage?.let {
                                                Text(it, style = MaterialTheme.typography.labelSmall, color = tradingColors.brandGold)
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Switch(checked = rule.enabled, onCheckedChange = { onToggleAlert(rule) })
                                            IconButton(onClick = { onDeleteAlert(rule.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete alert", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPositionDialog(
    instruments: List<MarketInstrument>,
    initialInstrument: MarketInstrument?,
    initialSide: TradeSide,
    initialEntry: Double?,
    initialSl: Double?,
    initialTp: Double?,
    onDismiss: () -> Unit,
    onConfirm: (symbol: String, assetClass: AssetClass, side: TradeSide, qty: Double, entry: Double, sl: Double?, tp: Double?, notes: String?) -> Unit
) {
    var selectedInst by remember { mutableStateOf(initialInstrument ?: instruments.first()) }
    var symbolExpanded by remember { mutableStateOf(false) }
    var side by remember { mutableStateOf(initialSide) }
    var qtyText by remember { mutableStateOf("1.0") }
    var entryText by remember {
        mutableStateOf(SmcTechnicalEngine.formatPrice(initialEntry ?: selectedInst.livePrice, selectedInst.decimals))
    }
    var slText by remember {
        mutableStateOf(initialSl?.let { SmcTechnicalEngine.formatPrice(it, selectedInst.decimals) } ?: "")
    }
    var tpText by remember {
        mutableStateOf(initialTp?.let { SmcTechnicalEngine.formatPrice(it, selectedInst.decimals) } ?: "")
    }
    var notesText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Track Portfolio Position") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = symbolExpanded,
                    onExpandedChange = { symbolExpanded = !symbolExpanded }
                ) {
                    OutlinedTextField(
                        value = "${selectedInst.symbol} (${selectedInst.assetClass.label})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Market") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = symbolExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = symbolExpanded,
                        onDismissRequest = { symbolExpanded = false }
                    ) {
                        instruments.forEach { inst ->
                            DropdownMenuItem(
                                text = { Text("${inst.symbol} — ${inst.displayName}") },
                                onClick = {
                                    selectedInst = inst
                                    entryText = SmcTechnicalEngine.formatPrice(inst.livePrice, inst.decimals)
                                    symbolExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = side == TradeSide.LONG,
                        onClick = { side = TradeSide.LONG },
                        label = { Text("LONG / BUY") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = side == TradeSide.SHORT,
                        onClick = { side = TradeSide.SHORT },
                        label = { Text("SHORT / SELL") },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Quantity / Units") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = entryText,
                    onValueChange = { entryText = it },
                    label = { Text("Entry Price") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = slText,
                        onValueChange = { slText = it },
                        label = { Text("Stop Loss") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tpText,
                        onValueChange = { tpText = it },
                        label = { Text("Take Profit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it.take(300) },
                    label = { Text("SMC Setup Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toDoubleOrNull()?.takeIf { it > 0 } ?: return@Button
                    val entry = entryText.toDoubleOrNull()?.takeIf { it > 0 } ?: return@Button
                    onConfirm(
                        selectedInst.symbol,
                        selectedInst.assetClass,
                        side,
                        qty,
                        entry,
                        slText.toDoubleOrNull(),
                        tpText.toDoubleOrNull(),
                        notesText.takeIf { it.isNotBlank() }
                    )
                },
                modifier = Modifier.testTag("confirm_add_position_button")
            ) {
                Text("Save Position")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAlertDialog(
    instruments: List<MarketInstrument>,
    initialInstrument: MarketInstrument?,
    initialPrice: Double?,
    onDismiss: () -> Unit,
    onConfirm: (symbol: String, assetClass: AssetClass, alertType: AlertType, timeframe: Timeframe, targetPrice: Double) -> Unit
) {
    var selectedInst by remember { mutableStateOf(initialInstrument ?: instruments.first()) }
    var symbolExpanded by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf(AlertType.PRICE_ABOVE) }
    var typeExpanded by remember { mutableStateOf(false) }
    var selectedTf by remember { mutableStateOf(Timeframe.H1) }
    var priceText by remember {
        mutableStateOf(SmcTechnicalEngine.formatPrice(initialPrice ?: selectedInst.livePrice, selectedInst.decimals))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Arm Real-Time Alert") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = symbolExpanded,
                    onExpandedChange = { symbolExpanded = !symbolExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedInst.symbol,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Instrument") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = symbolExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = symbolExpanded, onDismissRequest = { symbolExpanded = false }) {
                        instruments.forEach { inst ->
                            DropdownMenuItem(
                                text = { Text("${inst.symbol} (${SmcTechnicalEngine.formatPrice(inst.livePrice, inst.decimals)})") },
                                onClick = {
                                    selectedInst = inst
                                    priceText = SmcTechnicalEngine.formatPrice(inst.livePrice, inst.decimals)
                                    symbolExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = !typeExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Alert Condition") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        AlertType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.label) },
                                onClick = {
                                    selectedType = t
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }

                Text("Timeframe", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Timeframe.entries, key = { it.name }) { tf ->
                        FilterChip(
                            selected = tf == selectedTf,
                            onClick = { selectedTf = tf },
                            label = { Text(tf.label) }
                        )
                    }
                }

                if (selectedType.needsTargetPrice) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Target Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = if (selectedType.needsTargetPrice) {
                        priceText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@Button
                    } else 0.0
                    onConfirm(selectedInst.symbol, selectedInst.assetClass, selectedType, selectedTf, target)
                },
                modifier = Modifier.testTag("confirm_add_alert_button")
            ) {
                Text("Arm Alert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
