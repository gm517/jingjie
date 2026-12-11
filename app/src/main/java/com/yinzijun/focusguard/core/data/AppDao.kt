package com.yinzijun.focusguard.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.yinzijun.focusguard.core.data.entity.AppEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    @Query("SELECT * FROM app_entry ORDER BY label COLLATE NOCASE")
    fun observeAll(): Flow<List<AppEntry>>

    @Query("SELECT * FROM app_entry WHERE groupId = :groupId ORDER BY label COLLATE NOCASE")
    fun observeByGroup(groupId: Long): Flow<List<AppEntry>>

    @Query("SELECT COUNT(*) FROM app_entry WHERE groupId IS NOT NULL")
    fun observeManagedCount(): Flow<Int>

    /** 只插入新包名，已存在的行保留 groupId，不会被覆盖。 */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(items: List<AppEntry>)

    /** 只刷新图标名与更新时间，绝不碰 groupId。 */
    @Query(
        "UPDATE app_entry SET label = :label, isSystem = :isSystem, updatedAt = :updatedAt " +
            "WHERE packageName = :packageName"
    )
    suspend fun refreshMeta(packageName: String, label: String, isSystem: Boolean, updatedAt: Long)

    /** 卸载掉的包在同步时清出表。 */
    @Query("DELETE FROM app_entry WHERE updatedAt < :stamp")
    suspend fun deleteStale(stamp: Long)

    @Query("UPDATE app_entry SET groupId = :groupId WHERE packageName = :packageName")
    suspend fun setGroup(packageName: String, groupId: Long?)

    @Query("SELECT * FROM app_entry")
    suspend fun all(): List<AppEntry>
}