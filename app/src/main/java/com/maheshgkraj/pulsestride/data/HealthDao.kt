package com.maheshgkraj.pulsestride.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthDao {
    @Query("SELECT * FROM daily_health WHERE date = :date LIMIT 1")
    fun observeDay(date: String): Flow<DailyHealthEntity?>

    @Query("SELECT * FROM daily_health WHERE date = :date LIMIT 1")
    suspend fun getDay(date: String): DailyHealthEntity?

    @Query("SELECT * FROM daily_health ORDER BY date DESC LIMIT :limit")
    fun observeRecentDays(limit: Int = 7): Flow<List<DailyHealthEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(entity: DailyHealthEntity)

    @Query("UPDATE daily_health SET postMealWalks = postMealWalks + 1 WHERE date = :date")
    suspend fun incrementPostMealWalk(date: String)
}
