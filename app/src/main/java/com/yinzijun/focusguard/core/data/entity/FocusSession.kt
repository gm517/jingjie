package com.yinzijun.focusguard.core.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 一次专注会话。endedAt 为空表示正在进行中（进程被杀也不会丢）。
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
    val synced: Int = 0
)