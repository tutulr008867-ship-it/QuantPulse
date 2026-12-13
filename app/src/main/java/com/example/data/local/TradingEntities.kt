package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.AlertRule
import com.example.domain.model.DashboardPreferences
import com.example.domain.model.DashboardWidgetId
import com.example.domain.model.PortfolioPosition
import com.example.domain.model.ThemeMode

@Entity(tableName = "positions")
data class PositionEntity(
    @PrimaryKey val id: String,
    val symbol: String,
    val assetClass: String,
    val side: String,
    val status: String,
    val quantity: Double,
    val entryPrice: Double,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val exitPrice: Double?,
    val realizedPnl: Double?,
    val notes: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): PortfolioPosition = PortfolioPosition(
        id = id,
        symbol = symbol,
        assetClass = assetClass,
        side = side,
        status = status,
        quantity = quantity,
        entryPrice = entryPrice,
        stopLoss = stopLoss,
        takeProfit = takeProfit,
        exitPrice = exitPrice,
        realizedPnl = realizedPnl,
        notes = notes,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )
}

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey val id: String,
    val symbol: String,
    val assetClass: String,
    val alertType: String,
    val timeframe: String,
    val targetPrice: Double,
    val enabled: Boolean,
    val triggered: Boolean,
    val triggerCount: Long,
    val lastMessage: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): AlertRule = AlertRule(
        id = id,
        symbol = symbol,
        assetClass = assetClass,
        alertType = alertType,
        timeframe = timeframe,
        targetPrice = targetPrice,
        enabled = enabled,
        triggered = triggered,
        triggerCount = triggerCount,
        lastMessage = lastMessage,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )
}

@Entity(tableName = "dashboard_preferences")
data class PreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val themeMode: String = ThemeMode.DARK.name,
    val widgetOrderCsv: String = DashboardWidgetId.defaultOrder.joinToString(","),
    val hiddenWidgetsCsv: String = "",
    val pinnedSymbolsCsv: String = "EUR/USD,XAU/USD,BTC/USDT,WTI,GBP/USD,ETH/USDT",
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun toDomain(): DashboardPreferences = DashboardPreferences(
        themeMode = themeMode,
        widgetOrder = widgetOrderCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { DashboardWidgetId.defaultOrder },
        hiddenWidgets = hiddenWidgetsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        pinnedSymbols = pinnedSymbolsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        updatedAtMs = updatedAtMs
    )
}
