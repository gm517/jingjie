package com.yinzijun.focusguard.core.repo

import android.content.Context
import com.yinzijun.focusguard.core.data.AppDao
import com.yinzijun.focusguard.core.data.EventDao
import com.yinzijun.focusguard.core.data.GroupDao
import com.yinzijun.focusguard.core.data.SessionDao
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

    data class Snapshot(
        val focusMillisToday: Long,
        val blockedToday: Int,
        val passedToday: Int,
        val sessions: List<FocusSession>,
        val heat: List<HeatCell>,
        val heatMax: Int,
        val usage: List<UsageRow>,
        val topBlockedLabel: String?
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
                ?.let { pkg -> apps[pkg]?.label ?: pkg }
        )
    }
}