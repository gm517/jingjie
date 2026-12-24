package com.yinzijun.focusguard.core.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

object TimeUtil {

    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun dayStart(now: Long = System.currentTimeMillis()): Long =
        LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli().let { it }

    fun dayEnd(now: Long = System.currentTimeMillis()): Long =
        LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    /** 本周一 00:00。 */
    fun weekStart(now: Long = System.currentTimeMillis()): Long =
        LocalDate.now(zone)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

    fun millisOfDay(now: Long): LocalTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone).toLocalTime()

    /**
     * 是否落在跨零点的时段里，比如 23:30 – 07:00。
     */
    fun inWindow(now: Long, startMinute: Int, endMinute: Int): Boolean {
        val minutes = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
            .let { it.hour * 60 + it.minute }
        return if (startMinute <= endMinute) {
            minutes in startMinute until endMinute
        } else {
            minutes >= startMinute || minutes < endMinute
        }
    }

    fun formatMinuteOfDay(minute: Int): String =
        String.format("%02d:%02d", minute / 60, minute % 60)

    fun formatRemaining(millis: Long): String {
        val total = (millis / 1000).coerceAtLeast(0)
        val m = total / 60
        val s = total % 60
        return if (m > 0) "${m} 分 ${String.format("%02d", s)} 秒" else "${s} 秒"
    }

    /** 时间戳 → 当天第几个小时（0–23）。 */
    fun hourOf(millis: Long): Int =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone).hour

    /** 时间戳 → 「14:05」。 */
    fun formatClock(millis: Long): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)
            .let { String.format("%02d:%02d", it.hour, it.minute) }

    /** 时长 → 「1 小时 12 分」/「8 分钟」。 */
    fun formatDuration(millis: Long): String {
        val minutes = (millis / 60_000L).coerceAtLeast(0)
        return if (minutes >= 60) "${minutes / 60} 小时 ${minutes % 60} 分" else "$minutes 分钟"
    }
}