package com.yinzijun.focusguard.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.yinzijun.focusguard.core.data.entity.BlockEvent
import com.yinzijun.focusguard.core.data.entity.HeatCell
import com.yinzijun.focusguard.core.data.entity.PackageCount
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {

    @Insert
    suspend fun insert(event: BlockEvent): Long

    @Query("SELECT COUNT(*) FROM block_event WHERE action = 'BLOCKED' AND at >= :from AND at < :to")
    fun observeBlockedCount(from: Long, to: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM block_event WHERE action = 'PASSED' AND at >= :from AND at < :to")
    fun observePassedCount(from: Long, to: Long): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM block_event WHERE action = 'BLOCKED' AND at >= :from AND at < :to " +
            "AND packageName = :packageName"
    )
    suspend fun blockedCountFor(packageName: String, from: Long, to: Long): Int

    /** 这一轮屏蔽里被点开次数最多的受管 App。 */
    @Query(
        "SELECT packageName FROM block_event WHERE action = 'BLOCKED' AND at >= :from AND at < :to " +
            "GROUP BY packageName ORDER BY COUNT(*) DESC LIMIT 1"
    )
    fun observeTopBlockedPackage(from: Long, to: Long): Flow<String?>

    /** 本周放行次数（用于「本周放行 N 次」）。 */
    @Query("SELECT COUNT(*) FROM block_event WHERE action = 'PASSED' AND at >= :from")
    fun observePassedSince(from: Long): Flow<Int>

    /** 其中发生在深夜（23 点后到 6 点前）的次数。 */
    @Query(
        "SELECT COUNT(*) FROM block_event WHERE action = 'PASSED' AND at >= :from AND " +
            "(CAST(strftime('%H', at / 1000, 'unixepoch', 'localtime') AS INTEGER) >= 23 OR " +
            "CAST(strftime('%H', at / 1000, 'unixepoch', 'localtime') AS INTEGER) < 6)"
    )
    fun observeLateNightPassedSince(from: Long): Flow<Int>

    /** 7×24 拦截热力图：按「周几 × 小时」聚合拦截次数。 */
    @Query(
        "SELECT CAST(strftime('%w', at / 1000, 'unixepoch', 'localtime') AS INTEGER) AS dow, " +
            "CAST(strftime('%H', at / 1000, 'unixepoch', 'localtime') AS INTEGER) AS hour, " +
            "COUNT(*) AS count FROM block_event WHERE action = 'BLOCKED' AND at >= :from " +
            "GROUP BY dow, hour"
    )
    suspend fun heatmap(from: Long): List<HeatCell>

    /** 按包名统计某段时间的拦截次数，用于「最常被点开」。 */
    @Query(
        "SELECT packageName AS packageName, COUNT(*) AS count FROM block_event " +
            "WHERE action = 'BLOCKED' AND at >= :from AND at < :to " +
            "GROUP BY packageName ORDER BY count DESC"
    )
    suspend fun blockedByPackage(from: Long, to: Long): List<PackageCount>

    /** 某段时间的放行次数（一次性读取，看板用）。 */
    @Query("SELECT COUNT(*) FROM block_event WHERE action = 'PASSED' AND at >= :from AND at < :to")
    suspend fun countPassed(from: Long, to: Long): Int

    /** 某段时间的拦截次数（一次性读取，小组件用）。 */
    @Query("SELECT COUNT(*) FROM block_event WHERE action = 'BLOCKED' AND at >= :from AND at < :to")
    suspend fun countBlocked(from: Long, to: Long): Int

    /** 某段时间的全部流水（周报算复犯率用：放行之后 30 分钟内有没有同 App 的拦截）。 */
    @Query("SELECT * FROM block_event WHERE at >= :from AND at < :to ORDER BY at ASC")
    suspend fun eventsBetween(from: Long, to: Long): List<BlockEvent>

    /** 某段时间的放行流水（看板时间轴显示放行记录与理由）。 */
    @Query(
        "SELECT * FROM block_event WHERE action = 'PASSED' AND at >= :from AND at < :to " +
            "ORDER BY at DESC"
    )
    suspend fun passedBetween(from: Long, to: Long): List<BlockEvent>

    /** 多设备同步：还没上传的记录。 */
    @Query("SELECT * FROM block_event WHERE synced = 0 ORDER BY id LIMIT :limit")
    suspend fun pendingSync(limit: Int = 500): List<BlockEvent>

    @Query("UPDATE block_event SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM block_event WHERE synced = 0")
    suspend fun pendingSyncCount(): Int
}