package edu.bistu.cs4029.ibistu.schedule.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 通知缓存实体（单行表，id=0）。
 */
@Entity(tableName = "notice_cache")
data class NoticeCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 0,

    @ColumnInfo(name = "json_hash")
    val jsonHash: String,

    @ColumnInfo(name = "notices_json")
    val noticesJson: String,

    @ColumnInfo(name = "cached_at")
    val cachedAt: Long = System.currentTimeMillis()
)