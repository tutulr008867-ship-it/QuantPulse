package com.example.data.repository

import android.content.Context
import com.example.data.local.AlertEntity
import com.example.data.local.PositionEntity
import com.example.data.local.PreferencesEntity
import com.example.data.local.QuantPulseDatabase
import com.example.data.local.TradingDao
import com.example.domain.model.AlertRule
import com.example.domain.model.AlertType
import com.example.domain.model.AssetClass
import com.example.domain.model.DashboardPreferences
import com.example.domain.model.DashboardWidgetId
import com.example.domain.model.PortfolioPosition
import com.example.domain.model.PositionStatus
import com.example.domain.model.ThemeMode
import com.example.domain.model.Timeframe
import com.example.domain.model.TradeSide
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class TradingRepository(
    private val dao: TradingDao
) {
    constructor(context: Context) : this(
        QuantPulseDatabase.getInstance(context).tradingDao()
    )

    // ---- Portfolio Positions ----

    fun observePositions(): Flow<List<PortfolioPosition>> =
        dao.observePositions().map { rows -> rows.map { it.toDomain() } }

    suspend fun addPosition(
        symbol: String,
        assetClass: AssetClass,
        side: TradeSide,
        quantity: Double,
        entryPrice: Double,
        stopLoss: Double?,
        takeProfit: Double?,
        notes: String?
    ): Result<Unit> {
        return try {
            require(symbol.trim().length in 2..20) { "Symbol length must be 2..20" }
            require(quantity > 0.0 && quantity <= 100_000_000.0) { "Quantity must be positive" }
            require(entryPrice > 0.0 && entryPrice <= 100_000_000.0) { "Entry price must be positive" }
            val cleanSl = stopLoss?.takeIf { it > 0.0 && it <= 100_000_000.0 }
            val cleanTp = takeProfit?.takeIf { it > 0.0 && it <= 100_000_000.0 }
            val cleanNotes = notes?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val now = System.currentTimeMillis()

            dao.upsertPosition(
                PositionEntity(
                    id = UUID.randomUUID().toString(),
                    symbol = symbol.trim(),
                    assetClass = assetClass.name,
                    side = side.name,
                    status = PositionStatus.OPEN.name,
                    quantity = quantity,
                    entryPrice = entryPrice,
                    stopLoss = cleanSl,
                    takeProfit = cleanTp,
                    exitPrice = null,
                    realizedPnl = null,
                    notes = cleanNotes,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun closePosition(
        position: PortfolioPosition,
        exitPrice: Double
    ): Result<Unit> {
        return try {
            require(position.id.isNotBlank()) { "Position ID missing" }
            require(position.parsedStatus == PositionStatus.OPEN) { "Position is already closed" }
            require(exitPrice > 0.0 && exitPrice <= 100_000_000.0) { "Exit price must be positive" }

            val pnl = position.unrealizedPnl(exitPrice)
            dao.closePosition(
                id = position.id,
                status = PositionStatus.CLOSED.name,
                exitPrice = exitPrice,
                realizedPnl = pnl,
                updatedAtMs = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePosition(positionId: String): Result<Unit> {
        return try {
            require(positionId.isNotBlank())
            dao.deletePosition(positionId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- Price & SMC Alert Rules ----

    fun observeAlerts(): Flow<List<AlertRule>> =
        dao.observeAlerts().map { rows -> rows.map { it.toDomain() } }

    suspend fun addAlert(
        symbol: String,
        assetClass: AssetClass,
        alertType: AlertType,
        timeframe: Timeframe,
        targetPrice: Double
    ): Result<Unit> {
        return try {
            require(symbol.trim().length in 2..20)
            val safeTarget = if (alertType.needsTargetPrice) targetPrice.coerceIn(0.00001, 100_000_000.0) else 0.0
            val now = System.currentTimeMillis()
            dao.upsertAlert(
                AlertEntity(
                    id = UUID.randomUUID().toString(),
                    symbol = symbol.trim(),
                    assetClass = assetClass.name,
                    alertType = alertType.name,
                    timeframe = timeframe.label,
                    targetPrice = safeTarget,
                    enabled = true,
                    triggered = false,
                    triggerCount = 0L,
                    lastMessage = null,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleAlertEnabled(alertId: String, enabled: Boolean): Result<Unit> {
        return try {
            require(alertId.isNotBlank())
            dao.updateAlertEnabled(
                id = alertId,
                enabled = enabled,
                triggered = !enabled,
                updatedAtMs = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAlertTriggered(alert: AlertRule, message: String): Result<Unit> {
        return try {
            require(alert.id.isNotBlank())
            dao.markAlertTriggered(
                id = alert.id,
                triggerCount = alert.triggerCount + 1L,
                lastMessage = message.take(240),
                updatedAtMs = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(alertId: String): Result<Unit> {
        return try {
            require(alertId.isNotBlank())
            dao.deleteAlert(alertId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- Customizable Dashboard & Theme Preferences ----

    fun observeDashboardPreferences(): Flow<DashboardPreferences> =
        dao.observePreferences().map { entity -> entity?.toDomain() ?: DashboardPreferences() }

    suspend fun saveDashboardPreferences(
        themeMode: ThemeMode,
        widgetOrder: List<String>,
        hiddenWidgets: List<String>,
        pinnedSymbols: List<String>
    ): Result<Unit> {
        return try {
            val safeOrder = widgetOrder.take(10).ifEmpty { DashboardWidgetId.defaultOrder }
            val safeHidden = hiddenWidgets.take(10)
            val safePinned = pinnedSymbols.take(25)
            dao.savePreferences(
                PreferencesEntity(
                    id = 1,
                    themeMode = themeMode.name,
                    widgetOrderCsv = safeOrder.joinToString(","),
                    hiddenWidgetsCsv = safeHidden.joinToString(","),
                    pinnedSymbolsCsv = safePinned.joinToString(","),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
