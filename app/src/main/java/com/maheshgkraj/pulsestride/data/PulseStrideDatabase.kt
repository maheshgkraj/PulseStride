package com.maheshgkraj.pulsestride.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DailyHealthEntity::class], version = 1, exportSchema = false)
abstract class PulseStrideDatabase : RoomDatabase() {
    abstract fun healthDao(): HealthDao

    companion object {
        @Volatile
        private var INSTANCE: PulseStrideDatabase? = null

        fun getInstance(context: Context): PulseStrideDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PulseStrideDatabase::class.java,
                    "pulsestride_health.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
