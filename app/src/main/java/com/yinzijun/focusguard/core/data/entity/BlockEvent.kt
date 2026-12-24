package com.yinzijun.focusguard.core.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 一条拦截流水。action 取值：BLOCKED / CLOSED / PASSED。
 * mode 取值：FOCUS（一键专注）/ SLEEP（固定睡眠时段）。
 */
@Entity(
    tableName = "block_event",
    indices = [Index("at"), Index("packageName")]
)
data class BlockEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val label: String,
    val at: Long,
    val action: String,
    val mode: String,
    val sessionId: Long? = null,
    val passMinutes: Int = 0,
    /** 放行时选「写理由」摩擦填的那句话；其它摩擦方式与未放行的记录为空串。0.7.0 新增。 */
    val passReason: String = "",
    /** 0 表示还没上传到多设备同步；1 表示云端已有这条。留本地时永远是 0。 */
    val synced: Int = 0
) {
    companion object {
        const val ACTION_BLOCKED = "BLOCKED"
        const val ACTION_CLOSED = "CLOSED"
        const val ACTION_PASSED = "PASSED"

        const val MODE_FOCUS = "FOCUS"
        const val MODE_SLEEP = "SLEEP"
        const val MODE_PLAN = "PLAN"
        const val MODE_QUOTA = "QUOTA"
    }
}