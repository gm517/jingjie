package com.yinzijun.focusguard.core.repo

import com.yinzijun.focusguard.core.data.PlanDao
import com.yinzijun.focusguard.core.data.entity.SchedulePlan
import kotlinx.coroutines.flow.Flow

class PlanRepository(private val dao: PlanDao) {

    fun observeAll(): Flow<List<SchedulePlan>> = dao.observeAll()

    suspend fun enabledPlans(): List<SchedulePlan> = dao.enabledPlans()

    suspend fun create(
        name: String,
        startMinute: Int,
        endMinute: Int,
        daysMask: Int,
        mode: String = SchedulePlan.MODE_BLOCK
    ): Long = dao.insert(
        SchedulePlan(
            name = name.trim().ifBlank { "未命名计划" },
            startMinute = startMinute,
            endMinute = endMinute,
            daysMask = daysMask,
            mode = mode,
            enabled = true,
            createdAt = System.currentTimeMillis()
        )
    )

    suspend fun save(plan: SchedulePlan) {
        dao.update(
            id = plan.id,
            name = plan.name.trim().ifBlank { "未命名计划" },
            startMinute = plan.startMinute,
            endMinute = plan.endMinute,
            daysMask = plan.daysMask,
            mode = plan.mode,
            enabled = plan.enabled
        )
    }

    suspend fun setEnabled(plan: SchedulePlan, enabled: Boolean) {
        dao.update(
            id = plan.id,
            name = plan.name,
            startMinute = plan.startMinute,
            endMinute = plan.endMinute,
            daysMask = plan.daysMask,
            mode = plan.mode,
            enabled = enabled
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)
}