package edu.bistu.cs4029.ibistu.schedule.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 培养方案缓存实体（单行表，id=0）。
 */
@Entity(tableName = "major_plan_cache")
data class MajorPlanCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 0,

    @ColumnInfo(name = "major_name")
    val majorName: String,

    @ColumnInfo(name = "json_hash")
    val jsonHash: String,

    @ColumnInfo(name = "major_plan_json")
    val majorPlanJson: String,

    @ColumnInfo(name = "cached_at")
    val cachedAt: Long = System.currentTimeMillis()
)