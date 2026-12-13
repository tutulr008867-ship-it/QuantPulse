package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.MarketDataRepository
import com.example.data.repository.ThemeDataStore
import com.example.data.repository.TradingRepository
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.AlertRule
import com.example.domain.model.AlertType
import com.example.domain.model.AssetClass
import com.example.domain.model.Candle
import com.example.domain.model.DashboardPreferences
import com.example.domain.model.DashboardWidgetId
import com.example.domain.model.Direction
import com.example.domain.model.MarketInstrument
import com.example.domain.model.MultiTimeframeRow
import com.example.domain.model.PortfolioPosition
import com.example.domain.model.SmcAnalysis
import com.example.domain.model.SmcOverlayConfig
import com.example.domain.model.StructureKind
import com.example.domain.model.ThemeMode
import com.example.domain.model.Timeframe
import com.example.domain.model.TradeSide
import com.example.domain.model.TradeSignal
import com.example.domain.model.ZoneType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class TriggeredAlertEvent(
    val id: Int,
    val title: String,
    val message: String,
    val symbol: String
)

class TradingViewModel(
    private val tradingRepo: TradingRepository,
    private val marketRepo: MarketDataRepository,
    private val themeDataStore: ThemeDataStore
) : ViewModel() {

    val instruments: StateFlow<List<MarketInstrument>> = marketRepo.instruments
    val news = marketRepo.news

    val positionsState: StateFlow<UiState<List<PortfolioPosition>>> =
        tradingRepo.observePositions()
            .map<List<PortfolioPosition>, UiState<List<PortfolioPosition>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing positions", error)
                emit(UiState.Error(error.message ?: "Failed to load portfolio positions"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val alertsState: StateFlow<UiState<List<AlertRule>>> =
        tradingRepo.observeAlerts()
            .map<List<AlertRule>, UiState<List<AlertRule>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing alerts", error)
                emit(UiState.Error(error.message ?: "Failed to load alerts"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val preferencesState: StateFlow<DashboardPreferences> =
        tradingRepo.observeDashboardPreferences()
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Preferences stream fallback", error)
                emit(DashboardPreferences())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DashboardPreferences()
            )

    private val _selectedSymbol = MutableStateFlow("EUR/USD")
    val selectedSymbol: StateFlow<String> = _selectedSymbol.asStateFlow()

    private val _selectedTimeframe = MutableStateFlow(Timeframe.H1)
    val selectedTimeframe: StateFlow<Timeframe> = _selectedTimeframe.asStateFlow()

    private val _scannerTimeframe = MutableStateFlow(Timeframe.H1)
    val scannerTimeframe: StateFlow<Timeframe> = _scannerTimeframe.asStateFlow()

    private val _overlayConfig = MutableStateFlow(SmcOverlayConfig())
    val overlayConfig: StateFlow<SmcOverlayConfig> = _overlayConfig.asStateFlow()

    private val _activeAnalysis = MutableStateFlow<SmcAnalysis?>(null)
    val activeAnalysis: StateFlow<SmcAnalysis?> = _activeAnalysis.asStateFlow()

    private val _activeSignal = MutableStateFlow<TradeSignal?>(null)
    val activeSignal: StateFlow<TradeSignal?> = _activeSignal.asStateFlow()

    private val _mtfMatrix = MutableStateFlow<List<MultiTimeframeRow>>(emptyList())
    val mtfMatrix: StateFlow<List<MultiTimeframeRow>> = _mtfMatrix.asStateFlow()

    private val _marketSignals = MutableStateFlow<List<TradeSignal>>(emptyList())
    val marketSignals: StateFlow<List<TradeSignal>> = _marketSignals.asStateFlow()

    private val _analysesBySymbol = MutableStateFlow<Map<String, SmcAnalysis>>(emptyMap())
    val analysesBySymbol: StateFlow<Map<String, SmcAnalysis>> = _analysesBySymbol.asStateFlow()

    private val _sparklines = MutableStateFlow<Map<String, List<Candle>>>(emptyMap())
    val sparklines: StateFlow<Map<String, List<Candle>>> = _sparklines.asStateFlow()

    private val _uiMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessage: SharedFlow<String> = _uiMessage.asSharedFlow()

    private val _triggeredAlerts = MutableSharedFlow<TriggeredAlertEvent>(extraBufferCapacity = 8)
    val triggeredAlerts: SharedFlow<TriggeredAlertEvent> = _triggeredAlerts.asSharedFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val alertCooldowns = ConcurrentHashMap<String, Long>()

    init {
        marketRepo.startRealtimeStreams()
        observeChartAnalysis()
        observeScannerSignals()
        observeAlertMonitoring()
    }

    private fun observeChartAnalysis() {
        viewModelScope.launch {
            combine(
                _selectedSymbol,
                _selectedTimeframe,
                marketRepo.chartTickFlow
            ) { sym, tf, _ -> sym to tf }
                .collect { (sym, tf) ->
                    val inst = instruments.value.firstOrNull { it.symbol == sym } ?: return@collect
                    val analysis = marketRepo.analyzeInstrument(inst, tf)
                    val signal = SmcTechnicalEngine.generateSignal(inst, analysis)
                    _activeAnalysis.value = analysis
                    _activeSignal.value = signal
                }
        }

        // Multi-timeframe confluence matrix when symbol or timeframe changes
        viewModelScope.launch {
            combine(_selectedSymbol, marketRepo.chartTickFlow.map { it / 4 }) { sym, _ -> sym }
                .collect { sym ->
                    val inst = instruments.value.firstOrNull { it.symbol == sym } ?: return@collect
                    val rows = coroutineScope {
                        Timeframe.entries.map { tf ->
                            async(Dispatchers.IO) {
                                val a = marketRepo.analyzeInstrument(inst, tf)
                                val s = SmcTechnicalEngine.generateSignal(inst, a)
                                SmcTechnicalEngine.toMultiTimeframeRow(a, s)
                            }
                        }.awaitAll()
                    }
                    _mtfMatrix.value = rows
                }
        }
    }

    private fun observeScannerSignals() {
        viewModelScope.launch {
            combine(
                _scannerTimeframe,
                marketRepo.chartTickFlow.map { it / 3 }
            ) { tf, _ -> tf }
                .collect { tf ->
                    val list = instruments.value
                    val computed = coroutineScope {
                        list.map { inst ->
                            async(Dispatchers.IO) {
                                val a = marketRepo.analyzeInstrument(inst, tf)
                                val s = SmcTechnicalEngine.generateSignal(inst, a)
                                Triple(inst.symbol, a, s)
                            }
                        }.awaitAll()
                    }
                    _analysesBySymbol.value = computed.associate { it.first to it.second }
                    _sparklines.value = computed.associate { it.first to it.second.candles }
                    _marketSignals.value = computed.map { it.third }.sortedByDescending { it.confidence }
                }
        }
    }

    private fun observeAlertMonitoring() {
        viewModelScope.launch {
            combine(
                alertsState,
                instruments,
                marketRepo.chartTickFlow
            ) { state, instList, _ -> state to instList }
                .collect { (state, instList) ->
                    val rules = (state as? UiState.Success)?.data ?: return@collect
                    val now = System.currentTimeMillis()
                    for (rule in rules) {
                        if (!rule.enabled) continue
                        val lastFired = alertCooldowns[rule.id] ?: 0L
                        if (now - lastFired < 60_000L) continue

                        val inst = instList.firstOrNull { it.symbol == rule.symbol } ?: continue
                        val msg = evaluateAlertRule(rule, inst)
                        if (msg != null) {
                            alertCooldowns[rule.id] = now
                            _triggeredAlerts.tryEmit(
                                TriggeredAlertEvent(
                                    id = rule.id.hashCode(),
                                    title = "${rule.symbol} • ${rule.parsedAlertType.label}",
                                    message = msg,
                                    symbol = rule.symbol
                                )
                            )
                            launch {
                                tradingRepo.markAlertTriggered(rule, msg)
                            }
                        }
                    }
                }
        }
    }

    private suspend fun evaluateAlertRule(rule: AlertRule, inst: MarketInstrument): String? {
        val type = rule.parsedAlertType
        val price = inst.livePrice
        val fmtPrice = SmcTechnicalEngine.formatPrice(price, inst.decimals)
        return when (type) {
            AlertType.PRICE_ABOVE -> {
                if (rule.targetPrice > 0.0 && price >= rule.targetPrice && !rule.triggered) {
                    "${inst.symbol} crossed above ${SmcTechnicalEngine.formatPrice(rule.targetPrice, inst.decimals)} (now $fmtPrice)"
                } else null
            }
            AlertType.PRICE_BELOW -> {
                if (rule.targetPrice > 0.0 && price <= rule.targetPrice && !rule.triggered) {
                    "${inst.symbol} dropped below ${SmcTechnicalEngine.formatPrice(rule.targetPrice, inst.decimals)} (now $fmtPrice)"
                } else null
            }
            AlertType.SMC_BOS -> {
                val a = marketRepo.analyzeInstrument(inst, rule.parsedTimeframe)
                val b = a.structureBreaks.lastOrNull { it.kind == StructureKind.BOS && (a.candles.lastIndex - it.breakIdx) <= 3 }
                if (b != null && !rule.triggered) {
                    "${rule.timeframe} BOS ${if (b.direction == Direction.BULLISH) "Bullish" else "Bearish"} at ${SmcTechnicalEngine.formatPrice(b.levelPrice, inst.decimals)}"
                } else null
            }
            AlertType.SMC_CHOCH -> {
                val a = marketRepo.analyzeInstrument(inst, rule.parsedTimeframe)
                val b = a.structureBreaks.lastOrNull { it.kind == StructureKind.CHOCH && (a.candles.lastIndex - it.breakIdx) <= 3 }
                if (b != null && !rule.triggered) {
                    "${rule.timeframe} CHoCH reversal (${if (b.direction == Direction.BULLISH) "Bullish" else "Bearish"}) detected at $fmtPrice"
                } else null
            }
            AlertType.SMC_SWEEP -> {
                val a = marketRepo.analyzeInstrument(inst, rule.parsedTimeframe)
                val s = a.sweeps.lastOrNull { (a.candles.lastIndex - it.candleIdx) <= 3 }
                if (s != null && !rule.triggered) {
                    "${rule.timeframe} ${s.label} at ${SmcTechnicalEngine.formatPrice(s.poolPrice, inst.decimals)} — reversal active"
                } else null
            }
            AlertType.SMC_FVG -> {
                val a = marketRepo.analyzeInstrument(inst, rule.parsedTimeframe)
                val f = a.fvgs.lastOrNull { !it.mitigated && price in it.bottomPrice..it.topPrice }
                if (f != null && !rule.triggered) {
                    "${rule.timeframe} Price tapped ${if (f.direction == Direction.BULLISH) "Bullish" else "Bearish"} FVG imbalance ($fmtPrice)"
                } else null
            }
            AlertType.ZONE_DISCOUNT -> {
                val a = marketRepo.analyzeInstrument(inst, rule.parsedTimeframe)
                if (a.premiumDiscount.currentZone == ZoneType.DISCOUNT && !rule.triggered) {
                    "${rule.timeframe} Entered Discount Zone (${a.premiumDiscount.currentPricePct.toInt()}%) — Potential Buy Area"
                } else null
            }
            AlertType.ZONE_PREMIUM -> {
                val a = marketRepo.analyzeInstrument(inst, rule.parsedTimeframe)
                if (a.premiumDiscount.currentZone == ZoneType.PREMIUM && !rule.triggered) {
                    "${rule.timeframe} Entered Premium Zone (${a.premiumDiscount.currentPricePct.toInt()}%) — Potential Sell Area"
                } else null
            }
        }
    }

    fun selectInstrument(symbol: String) {
        _selectedSymbol.value = symbol
    }

    fun selectTimeframe(timeframe: Timeframe) {
        _selectedTimeframe.value = timeframe
    }

    fun selectScannerTimeframe(timeframe: Timeframe) {
        _scannerTimeframe.value = timeframe
    }

    fun updateOverlayConfig(transform: (SmcOverlayConfig) -> SmcOverlayConfig) {
        _overlayConfig.update(transform)
    }

    fun refreshAllData() {
        viewModelScope.launch {
            _isRefreshing.value = true
            runCatching {
                marketRepo.refreshAllLiveQuotes()
                marketRepo.refreshNews()
                val inst = instruments.value.firstOrNull { it.symbol == _selectedSymbol.value }
                if (inst != null) {
                    marketRepo.getCandles(inst, _selectedTimeframe.value, forceRefresh = true)
                }
            }
            _isRefreshing.value = false
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themeDataStore.setThemeMode(mode)
            val prefs = preferencesState.value
            tradingRepo.saveDashboardPreferences(
                themeMode = mode,
                widgetOrder = prefs.widgetOrder,
                hiddenWidgets = prefs.hiddenWidgets,
                pinnedSymbols = prefs.pinnedSymbols
            )
        }
    }

    fun saveWidgetLayout(order: List<DashboardWidgetId>, hidden: Set<DashboardWidgetId>) {
        viewModelScope.launch {
            val prefs = preferencesState.value
            val res = tradingRepo.saveDashboardPreferences(
                themeMode = prefs.parsedThemeMode,
                widgetOrder = order.map { it.name },
                hiddenWidgets = hidden.map { it.name },
                pinnedSymbols = prefs.pinnedSymbols
            )
            _uiMessage.tryEmit(if (res.isSuccess) "Dashboard layout saved" else "Failed to save layout")
        }
    }

    fun togglePinnedSymbol(symbol: String) {
        viewModelScope.launch {
            val prefs = preferencesState.value
            val next = if (symbol in prefs.pinnedSymbols) {
                prefs.pinnedSymbols - symbol
            } else {
                (prefs.pinnedSymbols + symbol).take(20)
            }
            tradingRepo.saveDashboardPreferences(
                themeMode = prefs.parsedThemeMode,
                widgetOrder = prefs.widgetOrder,
                hiddenWidgets = prefs.hiddenWidgets,
                pinnedSymbols = next
            )
        }
    }

    fun addPosition(
        symbol: String,
        assetClass: AssetClass,
        side: TradeSide,
        quantity: Double,
        entryPrice: Double,
        stopLoss: Double?,
        takeProfit: Double?,
        notes: String?
    ) {
        viewModelScope.launch {
            val res = tradingRepo.addPosition(symbol, assetClass, side, quantity, entryPrice, stopLoss, takeProfit, notes)
            _uiMessage.tryEmit(
                if (res.isSuccess) "Opened $side $symbol position"
                else res.exceptionOrNull()?.localizedMessage ?: "Could not save position"
            )
        }
    }

    fun closePosition(position: PortfolioPosition, exitPrice: Double) {
        viewModelScope.launch {
            val res = tradingRepo.closePosition(position, exitPrice)
            _uiMessage.tryEmit(
                if (res.isSuccess) "Closed ${position.symbol} position"
                else res.exceptionOrNull()?.localizedMessage ?: "Failed to close position"
            )
        }
    }

    fun deletePosition(positionId: String) {
        viewModelScope.launch {
            val res = tradingRepo.deletePosition(positionId)
            if (res.isFailure) _uiMessage.tryEmit("Failed to delete position")
        }
    }

    fun addAlert(
        symbol: String,
        assetClass: AssetClass,
        alertType: AlertType,
        timeframe: Timeframe,
        targetPrice: Double
    ) {
        viewModelScope.launch {
            val res = tradingRepo.addAlert(symbol, assetClass, alertType, timeframe, targetPrice)
            _uiMessage.tryEmit(
                if (res.isSuccess) "Alert armed for $symbol (${alertType.label})"
                else res.exceptionOrNull()?.localizedMessage ?: "Could not create alert"
            )
        }
    }

    fun toggleAlert(alert: AlertRule) {
        viewModelScope.launch {
            tradingRepo.toggleAlertEnabled(alert.id, !alert.enabled)
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            tradingRepo.deleteAlert(alertId)
        }
    }

    private companion object {
        const val TAG = "TradingVM"
    }
}
