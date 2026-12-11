package com.yinzijun.focusguard.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.yinzijun.focusguard.core.data.entity.SchedulePlan
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {

    @Query("SELECT * FROM schedule_plan ORDER BY startMinute, id")
    fun observeAll(): Flow<List<SchedulePlan>>

    @Query("SELECT * FROM schedule_plan WHERE enabled = 1 ORDER BY startMinute, id")
    suspend fun enabledPlans(): List<SchedulePlan>

    @Insert
    suspend fun insert(plan: SchedulePlan): Long

    @Query(
        "UPDATE schedule_plan SET name = :name, startMinute = :startMinute, " +
            "endMinute = :endMinute, daysMask = :daysMask, mode = :mode, enabled = :enabled " +
            "WHERE id = :id"
    )
    suspend fun update(
        id: Long,
        name: String,
        startMinute: Int,
        endMinute: Int,
        daysMask: Int,
        mode: String,
        enabled: Boolean
    )

    @Query("DELETE FROM schedule_plan WHERE id = :id")
    suspend fun delete(id: Long)
}