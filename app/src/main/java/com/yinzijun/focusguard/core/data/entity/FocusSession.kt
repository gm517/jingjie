package com.yinzijun.focusguard.core.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 一次专注会话。endedAt 为空表示正在进行中（进程被杀也不会丢）。
 *
 * 0.6.3 起一段会话可能是「专注」也可能是「放松」：两者都记在 this 表里，
 * 用 [phase] 区分，统计时各算各的。
 */
@Entity(tableName = "focus_session")
data class FocusSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val plannedMinutes: Int,
    val endedAt: Long? = null,
    val endedEarly: Boolean = false,
    val hardMode: Boolean = false,
    /** 0 表示还没上传到多设备同步；1 表示云端已有这条。 */
    val synced: Int = 0,
    /**
     * 这一轮锁定的分组；null 表示「全部受管 App」。
     * 放松阶段沿用同一分组，只用来在统计里说明「这一轮是为哪一组休息的」。
     */
    val groupId: Long? = null,
    /** [PHASE_FOCUS] 或 [PHASE_BREAK]。 */
    val phase: String = PHASE_FOCUS
) {
    val isBreak: Boolean get() = phase == PHASE_BREAK

    companion object {
        const val PHASE_FOCUS = "focus"
        const val PHASE_BREAK = "break"
    }
}