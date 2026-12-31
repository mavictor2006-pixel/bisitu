package edu.bistu.cs4029.ibistu.schedule.model

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** 通知缓存 DAO。 */
@Dao
interface NoticeDao {

    @Query("SELECT * FROM notice_cache WHERE id = 0")
    suspend fun load(): NoticeCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(cache: NoticeCacheEntity)

    @Query("DELETE FROM notice_cache")
    suspend fun clear()
}