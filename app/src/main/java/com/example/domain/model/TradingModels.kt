package com.example.domain.model

enum class TradeSide {
    LONG,
    SHORT;

    companion object {
        fun fromRaw(raw: String?): TradeSide = entries.firstOrNull { it.name == raw } ?: LONG
    }
}

enum class PositionStatus {
    OPEN,
    CLOSED;

    companion object {
        fun fromRaw(raw: String?): PositionStatus = entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

data class PortfolioPosition(
    val id: String = "",
    val symbol: String = "",
    val assetClass: String = AssetClass.FOREX.name,
    val side: String = TradeSide.LONG.name,
    val status: String = PositionStatus.OPEN.name,
    val quantity: Double = 0.0,
    val entryPrice: Double = 0.0,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val exitPrice: Double? = null,
    val realizedPnl: Double? = null,
    val notes: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val parsedAssetClass: AssetClass get() = AssetClass.fromRaw(assetClass)
    val parsedSide: TradeSide get() = TradeSide.fromRaw(side)
    val parsedStatus: PositionStatus get() = PositionStatus.fromRaw(status)

    fun unrealizedPnl(currentPrice: Double): Double {
        if (parsedStatus == PositionStatus.CLOSED) return realizedPnl ?: 0.0
        val diff = if (parsedSide == TradeSide.LONG) currentPrice - entryPrice else entryPrice - currentPrice
        return diff * quantity
    }

    fun unrealizedPnlPct(currentPrice: Double): Double {
        if (entryPrice <= 0.0) return 0.0
        val diff = if (parsedSide == TradeSide.LONG) currentPrice - entryPrice else entryPrice - currentPrice
        return (diff / entryPrice) * 100.0
    }
}

enum class AlertType(val label: String, val needsTargetPrice: Boolean) {
    PRICE_ABOVE("Price Above", true),
    PRICE_BELOW("Price Below", true),
    SMC_BOS("BOS Confirmed", false),
    SMC_CHOCH("CHoCH Reversal", false),
    SMC_SWEEP("Liquidity Sweep", false),
    SMC_FVG("FVG Imbalance Tap", false),
    ZONE_DISCOUNT("Entered Discount Zone", false),
    ZONE_PREMIUM("Entered Premium Zone", false);

    companion object {
        fun fromRaw(raw: String?): AlertType = entries.firstOrNull { it.name == raw } ?: PRICE_ABOVE
    }
}

data class AlertRule(
    val id: String = "",
    val symbol: String = "",
    val assetClass: String = AssetClass.FOREX.name,
    val alertType: String = AlertType.PRICE_ABOVE.name,
    val timeframe: String = Timeframe.H1.label,
    val targetPrice: Double = 0.0,
    val enabled: Boolean = true,
    val triggered: Boolean = false,
    val triggerCount: Long = 0L,
    val lastMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val parsedAssetClass: AssetClass get() = AssetClass.fromRaw(assetClass)
    val parsedAlertType: AlertType get() = AlertType.fromRaw(alertType)
    val parsedTimeframe: Timeframe get() = Timeframe.fromLabel(timeframe)
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromRaw(raw: String?): ThemeMode = entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class DashboardWidgetId(val title: String, val subtitle: String) {
    PORTFOLIO("Portfolio Equity", "Live P&L, margin & asset exposure"),
    PREMIUM_DISCOUNT("Premium & Discount Radar", "Buy/Sell zone scanner across markets"),
    SIGNALS("Technical SMC Signals", "Confluence setups from FVG, Sweep & BOS"),
    MARKETS("Pinned Markets", "Live moving prices across 4 asset classes"),
    ALERTS("Active Alert Feed", "Triggered price & Smart Money alerts"),
    NEWS("Market News Pulse", "Real-time Forex, Metal, Energy & Crypto wire");

    companion object {
        val defaultOrder: List<String> = entries.map { it.name }
        fun fromRaw(raw: String): DashboardWidgetId? = entries.firstOrNull { it.name == raw }
    }
}

data class DashboardPreferences(
    val themeMode: String = ThemeMode.DARK.name,
    val widgetOrder: List<String> = DashboardWidgetId.defaultOrder,
    val hiddenWidgets: List<String> = emptyList(),
    val pinnedSymbols: List<String> = listOf("EUR/USD", "XAU/USD", "BTC/USDT", "WTI", "GBP/USD", "ETH/USDT"),
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val parsedThemeMode: ThemeMode get() = ThemeMode.fromRaw(themeMode)

    fun orderedVisibleWidgets(): List<DashboardWidgetId> {
        val hiddenSet = hiddenWidgets.toSet()
        val parsed = widgetOrder.mapNotNull { DashboardWidgetId.fromRaw(it) }
        val missing = DashboardWidgetId.entries.filter { it !in parsed }
        return (parsed + missing).filter { it.name !in hiddenSet }
    }

    fun orderedAllWidgets(): List<DashboardWidgetId> {
        val parsed = widgetOrder.mapNotNull { DashboardWidgetId.fromRaw(it) }
        val missing = DashboardWidgetId.entries.filter { it !in parsed }
        return parsed + missing
    }
}
