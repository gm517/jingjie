package com.yinzijun.focusguard.core.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 从云端拉下来的「另一台设备」的记录。本机自己产生的记录不写这张表，
 * 这样统计时一眼就能分清「我」和「另一台」。
 *
 * clientId 由「设备 id + 本机自增 id」拼成，天然幂等：同一台设备重复拉取不会出现重复行。
 */
@Entity(
    tableName = "remote_event",
    indices = [Index("at"), Index("deviceId")]
)
data class RemoteEvent(
    @PrimaryKey val clientId: String,
    val deviceId: String,
    val deviceName: String,
    /** BLOCKED / PASSED / CLOSED / FOCUS */
    val kind: String,
    val packageName: String,
    val label: String,
    val at: Long,
    /** 仅 FOCUS 有意义：这次专注的实际分钟数。 */
    val minutes: Int = 0
)

/** 按设备聚合的一行，用于设置页「今天各设备」。 */
data class DeviceStat(
    val deviceId: String,
    val deviceName: String,
    val focusMinutes: Int,
    val blocked: Int,
    val passed: Int
)