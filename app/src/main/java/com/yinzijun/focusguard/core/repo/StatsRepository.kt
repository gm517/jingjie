package com.yinzijun.focusguard.core.repo

import android.content.Context
import com.yinzijun.focusguard.core.data.AppDao
import com.yinzijun.focusguard.core.data.EventDao
import com.yinzijun.focusguard.core.data.GroupDao
import com.yinzijun.focusguard.core.data.SessionDao
import com.yinzijun.focusguard.core.data.entity.BlockEvent
import com.yinzijun.focusguard.core.data.entity.FocusSession
import com.yinzijun.focusguard.core.data.entity.HeatCell
import com.yinzijun.focusguard.core.usage.UsageReader
import com.yinzijun.focusguard.core.util.TimeUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 看板用的一次性快照。数据量很小（一天的会话 + 28 天聚合 + 今天用量），
 * 每次进页面读一次就够，不做缓存层。
 */
class StatsRepository(
    private val appDao: AppDao,
    private val groupDao: GroupDao,
    private val sessionDao: SessionDao,
    private val eventDao: EventDao
) {

    data class UsageRow(
        val packageName: String,
        val label: String,
        val millis: Long,
        val groupName: String?,
        val groupColor: String?,
        val managed: Boolean
    )

    /**
     * 本周报告（周一 00:00 起）：
     * 放行次数 / 其中深夜（23 点后到 6 点前）次数、专注总分钟（对比上周）、拦截次数、
     * 最常被拦的 App、复犯率（放行后 30 分钟内同一 App 再次撞到拦截的比例）。
     */
    data class WeeklyReport(
        val passed: Int,
        val lateNightPassed: Int,
        val focusMillis: Long,
        val lastWeekFocusMillis: Long,
        val blocked: Int,
        val topBlockedLabel: String?,
        val relapseCount: Int,
        val relapseRatePercent: Int
    )

    data class Snapshot(
        val focusMillisToday: Long,
        val blockedToday: Int,
        val passedToday: Int,
        val sessions: List<FocusSession>,
        val heat: List<HeatCell>,
        val heatMax: Int,
        val usage: List<UsageRow>,
        val topBlockedLabel: String?,
        val week: WeeklyReport,
        val passesToday: List<BlockEvent>
    )

    suspend fun load(context: Context): Snapshot = withContext(Dispatchers.IO) {
        val dayStart = TimeUtil.dayStart()
        val dayEnd = TimeUtil.dayEnd()
        val apps = appDao.all().associateBy { it.packageName }
        val groups = groupDao.all().associateBy { it.id }
        val pm = context.packageManager

        val usage = UsageReader.todayUsage(context)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .map { row ->
            val entry = apps[row.packageName]
            val group = entry?.groupId?.let { groups[it] }
            val label = entry?.label ?: runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(row.packageName, 0)).toString()
            }.getOrDefault(row.packageName)
            UsageRow(
                packageName = row.packageName,
                label = label,
                millis = row.millis,
                groupName = group?.name,
                groupColor = group?.colorHex,
                managed = group != null
            )
        }

        val heat = eventDao.heatmap(System.currentTimeMillis() - 28L * 24 * 60 * 60 * 1000)
        val blockedByPackage = eventDao.blockedByPackage(dayStart, dayEnd)

        // 本周报告
        val weekStart = TimeUtil.weekStart()
        val weekEnd = weekStart + 7L * 24 * 60 * 60 * 1000
        val lastWeekStart = weekStart - 7L * 24 * 60 * 60 * 1000
        val weekEvents = eventDao.eventsBetween(weekStart, weekEnd)
        val passedEvents = weekEvents.filter { it.action == BlockEvent.ACTION_PASSED }
        val blockedEvents = weekEvents.filter { it.action == BlockEvent.ACTION_BLOCKED }
        val lateNight = passedEvents.count {
            val hour = TimeUtil.hourOf(it.at)
            hour >= 23 || hour < 6
        }
        // 复犯：一次放行之后 30 分钟内，同一个 App 又被拦下（不管是额度、计划还是睡眠）
        val relapse = passedEvents.count { pass ->
            blockedEvents.any { b ->
                b.packageName == pass.packageName &&
                    b.at > pass.at &&
                    b.at <= pass.at + 30L * 60 * 1000
            }
        }
        val weekTopBlocked = blockedEvents
            .groupingBy { it.packageName }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?.let { pkg -> apps[pkg]?.label ?: pkg }
        val week = WeeklyReport(
            passed = passedEvents.size,
            lateNightPassed = lateNight,
            focusMillis = sessionDao.focusMillisBetween(weekStart, weekEnd),
            lastWeekFocusMillis = sessionDao.focusMillisBetween(lastWeekStart, weekStart),
            blocked = blockedEvents.size,
            topBlockedLabel = weekTopBlocked,
            relapseCount = relapse,
            relapseRatePercent = if (passedEvents.isEmpty()) 0
            else Math.round(relapse * 100f / passedEvents.size)
        )

        Snapshot(
            focusMillisToday = sessionDao.focusMillisBetween(dayStart, dayEnd),
            blockedToday = blockedByPackage.sumOf { it.count },
            passedToday = eventDao.countPassed(dayStart, dayEnd),
            sessions = sessionDao.sessionsBetween(dayStart, dayEnd),
            heat = heat,
            heatMax = heat.maxOfOrNull { it.count } ?: 0,
            usage = usage,
            topBlockedLabel = blockedByPackage.firstOrNull()
                ?.let { it.packageName }
                ?.let { pkg -> apps[pkg]?.label ?: pkg },
            week = week,
            passesToday = eventDao.passedBetween(dayStart, dayEnd)
        )
    }
}