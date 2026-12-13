package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TradingDao {

    // ---- Positions ----
    @Query("SELECT * FROM positions ORDER BY createdAtMs DESC")
    fun observePositions(): Flow<List<PositionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosition(entity: PositionEntity)

    @Query("UPDATE positions SET status = :status, exitPrice = :exitPrice, realizedPnl = :realizedPnl, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun closePosition(id: String, status: String, exitPrice: Double, realizedPnl: Double, updatedAtMs: Long)

    @Query("DELETE FROM positions WHERE id = :id")
    suspend fun deletePosition(id: String)

    // ---- Alerts ----
    @Query("SELECT * FROM alerts ORDER BY createdAtMs DESC")
    fun observeAlerts(): Flow<List<AlertEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(entity: AlertEntity)

    @Query("UPDATE alerts SET enabled = :enabled, triggered = :triggered, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateAlertEnabled(id: String, enabled: Boolean, triggered: Boolean, updatedAtMs: Long)

    @Query("UPDATE alerts SET triggered = 1, triggerCount = :triggerCount, lastMessage = :lastMessage, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun markAlertTriggered(id: String, triggerCount: Long, lastMessage: String, updatedAtMs: Long)

    @Query("DELETE FROM alerts WHERE id = :id")
    suspend fun deleteAlert(id: String)

    // ---- Preferences ----
    @Query("SELECT * FROM dashboard_preferences WHERE id = 1 LIMIT 1")
    fun observePreferences(): Flow<PreferencesEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePreferences(entity: PreferencesEntity)
}
