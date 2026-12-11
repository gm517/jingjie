package com.yinzijun.focusguard.core.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.yinzijun.focusguard.core.util.TimeUtil

/**
 * 今天各个 App 的前台时长。只读系统 UsageStats，不联网，结果不落盘。
 *
 * 用事件流自己算，而不是 queryUsageStats 的 totalTimeInForeground——
 * 后者按「昨天以来的累计」给出，跨天不准。未收尾的会话（比如正开着的这个）
 * 不参与统计，避免把自己的界面算进去。
 */
object UsageReader {

    data class AppUsage(
        val packageName: String,
        val millis: Long
    )

    fun todayUsage(context: Context): List<AppUsage> {
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()
        val from = TimeUtil.dayStart()
        val to = System.currentTimeMillis()
        val events = try {
            manager.queryEvents(from, to)
        } catch (_: SecurityException) {
            return emptyList()
        } ?: return emptyList()

        val open = HashMap<String, Long>()
        val totals = HashMap<String, Long>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> open[event.packageName] = event.timeStamp
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = open.remove(event.packageName) ?: continue
                    val delta = event.timeStamp - start
                    if (delta > 0) {
                        totals[event.packageName] = (totals[event.packageName] ?: 0L) + delta
                    }
                }
            }
        }

        return totals
            .filter { (pkg, ms) ->
                // 低于 1 分钟的不显示，避免「0 分钟」这种噪音
                pkg != context.packageName && ms >= 60_000L
            }
            .map { (pkg, ms) -> AppUsage(pkg, ms) }
            .sortedByDescending { it.millis }
    }
}