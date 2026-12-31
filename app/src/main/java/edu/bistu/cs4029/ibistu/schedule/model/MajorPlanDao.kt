package edu.bistu.cs4029.ibistu.schedule.model

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** 培养方案缓存 DAO。 */
@Dao
interface MajorPlanDao {

    @Query("SELECT * FROM major_plan_cache WHERE id = 0")
    suspend fun load(): MajorPlanCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(cache: MajorPlanCacheEntity)

    @Query("DELETE FROM major_plan_cache")
    suspend fun clear()
}