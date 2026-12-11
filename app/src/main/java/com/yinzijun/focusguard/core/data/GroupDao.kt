package com.yinzijun.focusguard.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.yinzijun.focusguard.core.data.entity.GroupDef
import com.yinzijun.focusguard.core.data.entity.GroupSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupDao {

    @Query(
        """
        SELECT g.*, (SELECT COUNT(*) FROM app_entry a WHERE a.groupId = g.id) AS appCount
        FROM group_def g
        ORDER BY g.sortOrder, g.id
        """
    )
    fun observeSummaries(): Flow<List<GroupSummary>>

    @Query("SELECT * FROM group_def WHERE id = :id")
    fun observeById(id: Long): Flow<GroupDef?>

    @Insert
    suspend fun insert(group: GroupDef): Long

    @Query("UPDATE group_def SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM group_def WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) + 1 FROM group_def")
    suspend fun nextSortOrder(): Int

    @Query("SELECT * FROM group_def")
    suspend fun all(): List<GroupDef>
}