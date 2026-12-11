package com.yinzijun.focusguard.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.yinzijun.focusguard.core.data.entity.DeviceStat
import com.yinzijun.focusguard.core.data.entity.RemoteEvent
import kotlinx.coroutines.flow.Flow

@Dao
interface RemoteEventDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<RemoteEvent>)

    @Query("SELECT * FROM remote_event WHERE at >= :from ORDER BY at DESC LIMIT :limit")
    suspend fun since(from: Long, limit: Int): List<RemoteEvent>

    @Query("SELECT COUNT(*) FROM remote_event WHERE at >= :from")
    fun observeCountSince(from: Long): Flow<Int>

    /** 按设备聚合今天的数据，用于设置页「今天各设备」。 */
    @Query(
        "SELECT deviceId AS deviceId, deviceName AS deviceName, " +
            "COALESCE(SUM(CASE WHEN kind = 'FOCUS' THEN minutes ELSE 0 END), 0) AS focusMinutes, " +
            "COALESCE(SUM(CASE WHEN kind = 'BLOCKED' THEN 1 ELSE 0 END), 0) AS blocked, " +
            "COALESCE(SUM(CASE WHEN kind = 'PASSED' THEN 1 ELSE 0 END), 0) AS passed " +
            "FROM remote_event WHERE at >= :from AND at < :to GROUP BY deviceId ORDER BY deviceId"
    )
    suspend fun deviceStats(from: Long, to: Long): List<DeviceStat>

    @Query("SELECT DISTINCT deviceName FROM remote_event ORDER BY deviceName")
    suspend fun deviceNames(): List<String>

    @Query("DELETE FROM remote_event WHERE at < :before")
    suspend fun prune(before: Long)

    @Query("DELETE FROM remote_event")
    suspend fun clear()
}