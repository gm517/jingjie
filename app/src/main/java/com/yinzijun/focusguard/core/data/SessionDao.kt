package com.yinzijun.focusguard.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.yinzijun.focusguard.core.data.entity.FocusSession
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Insert
    suspend fun insert(session: FocusSession): Long

    @Query("SELECT * FROM focus_session WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun activeSession(): FocusSession?

    @Query("UPDATE focus_session SET endedAt = :endedAt, endedEarly = :early WHERE id = :id")
    suspend fun finish(id: Long, endedAt: Long, early: Boolean)

    @Query("SELECT * FROM focus_session WHERE endedAt IS NOT NULL ORDER BY startedAt DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<FocusSession>

    /** 一段时间内已结束「专注」会话的总时长（毫秒）。放松不计入，避免专注数字虚高。 */
    @Query(
        "SELECT COALESCE(SUM(endedAt - startedAt), 0) FROM focus_session " +
            "WHERE endedAt IS NOT NULL AND phase = 'focus' AND startedAt >= :from AND startedAt < :to"
    )
    suspend fun focusMillisBetween(from: Long, to: Long): Long

    /** 一段时间内已结束「放松」会话的总时长（毫秒）。 */
    @Query(
        "SELECT COALESCE(SUM(endedAt - startedAt), 0) FROM focus_session " +
            "WHERE endedAt IS NOT NULL AND phase = 'break' AND startedAt >= :from AND startedAt < :to"
    )
    suspend fun breakMillisBetween(from: Long, to: Long): Long

    /** 某天开始的专注会话列表，用于时间轴（放松不进时间轴）。 */
    @Query(
        "SELECT * FROM focus_session WHERE phase = 'focus' " +
            "AND startedAt >= :from AND startedAt < :to ORDER BY startedAt"
    )
    suspend fun sessionsBetween(from: Long, to: Long): List<FocusSession>

    @Query(
        "SELECT COUNT(*) FROM focus_session WHERE phase = 'focus' " +
            "AND startedAt >= :from AND startedAt < :to"
    )
    fun observeSessionsSince(from: Long, to: Long): Flow<Int>

    /** 多设备同步：已结束但还没上传的会话。 */
    @Query(
        "SELECT * FROM focus_session WHERE synced = 0 AND endedAt IS NOT NULL " +
            "ORDER BY id LIMIT :limit"
    )
    suspend fun pendingSync(limit: Int = 200): List<FocusSession>

    @Query("UPDATE focus_session SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)
}