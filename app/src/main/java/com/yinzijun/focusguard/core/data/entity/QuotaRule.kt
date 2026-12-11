package com.yinzijun.focusguard.core.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 弹性额度：可以挂在单个 App 上，也可以挂在整个分组上。
 * sessionMinutes = 单次连续使用上限；dailyMinutes = 每日累计上限。0 表示这一项不限。
 */
@Entity(
    tableName = "quota_rule",
    indices = [Index(value = ["targetType", "targetKey"], unique = true)]
)
data class QuotaRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetType: String,
    val targetKey: String,
    val sessionMinutes: Int = 0,
    val dailyMinutes: Int = 0
) {
    val hasLimit: Boolean get() = sessionMinutes > 0 || dailyMinutes > 0

    fun summary(): String {
        val parts = buildList {
            if (sessionMinutes > 0) add("单次 $sessionMinutes 分")
            if (dailyMinutes > 0) add("每日 $dailyMinutes 分")
        }
        return if (parts.isEmpty()) "不限" else parts.joinToString(" · ")
    }

    companion object {
        const val TYPE_APP = "APP"
        const val TYPE_GROUP = "GROUP"
    }
}