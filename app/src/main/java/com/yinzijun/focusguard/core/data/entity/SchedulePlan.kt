package com.yinzijun.focusguard.core.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek

/**
 * 一条定时计划。daysMask 的 bit0 = 周一 … bit6 = 周日。
 * startMinute / endMinute 是当天的分钟数，跨零点允许（start > end）。
 *
 * mode 决定这条计划在时段里做什么：
 * - [MODE_BLOCK] 屏蔽：受管应用被拦（默认）；
 * - [MODE_GRACE] 宽限：这段时间里一切放行，优先级高于专注，用来做「饭后半小时随便刷」这种口子。
 */
@Entity(tableName = "schedule_plan")
data class SchedulePlan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startMinute: Int,
    val endMinute: Int,
    val daysMask: Int,
    val mode: String = MODE_BLOCK,
    val enabled: Boolean = true,
    val createdAt: Long = 0
) {

    val isGrace: Boolean get() = mode == MODE_GRACE

    fun modeLabel(): String = if (isGrace) "宽限" else "屏蔽"

    fun runsOn(dayIndex: Int): Boolean = daysMask and (1 shl dayIndex) != 0

    fun dayLabels(): String = when (daysMask and 0b1111111) {
        EVERYDAY -> "每天"
        WORKDAYS -> "工作日"
        WEEKEND -> "周末"
        else -> (0 until 7)
            .filter { runsOn(it) }
            .joinToString("") { DAY_CHARS[it].toString() }
    }

    companion object {
        /** bit0 周一 … bit4 周五。 */
        const val WORKDAYS = 0b0011111
        const val WEEKEND = 0b1100000
        const val EVERYDAY = 0b1111111

        const val MODE_BLOCK = "BLOCK"
        const val MODE_GRACE = "ALLOW"

        private const val DAY_CHARS = "一二三四五六日"

        fun dayIndex(dayOfWeek: DayOfWeek): Int = dayOfWeek.value - 1
    }
}