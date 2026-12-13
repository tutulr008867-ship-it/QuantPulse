package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PositionEntity::class, AlertEntity::class, PreferencesEntity::class],
    version = 1,
    exportSchema = false
)
abstract class QuantPulseDatabase : RoomDatabase() {
    abstract fun tradingDao(): TradingDao

    companion object {
        @Volatile
        private var INSTANCE: QuantPulseDatabase? = null

        fun getInstance(context: Context): QuantPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuantPulseDatabase::class.java,
                    "quantpulse_terminal.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
