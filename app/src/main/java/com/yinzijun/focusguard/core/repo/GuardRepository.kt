package com.yinzijun.focusguard.core.repo

import com.yinzijun.focusguard.core.data.EventDao
import com.yinzijun.focusguard.core.data.SessionDao
import com.yinzijun.focusguard.core.data.entity.BlockEvent
import com.yinzijun.focusguard.core.data.entity.FocusSession
import com.yinzijun.focusguard.core.data.entity.HeatCell
import com.yinzijun.focusguard.core.data.entity.PackageCount
import com.yinzijun.focusguard.core.util.TimeUtil
import kotlinx.coroutines.flow.Flow

class GuardRepository(
    private val sessionDao: SessionDao,
    private val eventDao: EventDao
) {

    suspend fun activeSession(): FocusSession? = sessionDao.activeSession()

    suspend fun startSession(
        minutes: Int,
        hardMode: Boolean,
        groupId: Long? = null,
        phase: String = FocusSession.PHASE_FOCUS
    ): FocusSession {
        val session = FocusSession(
            startedAt = System.currentTimeMillis(),
            plannedMinutes = minutes,
            hardMode = hardMode,
            groupId = groupId,
            phase = phase
        )
        val id = sessionDao.insert(session)
        return session.copy(id = id)
    }

    suspend fun finishSession(id: Long, early: Boolean) {
        sessionDao.finish(id, System.currentTimeMillis(), early)
    }

    suspend fun recentSessions(limit: Int = 10): List<FocusSession> = sessionDao.recent(limit)

    suspend fun focusMillisToday(): Long = sessionDao.focusMillisBetween(
        TimeUtil.dayStart(), TimeUtil.dayEnd()
    )

    suspend fun breakMillisToday(): Long = sessionDao.breakMillisBetween(
        TimeUtil.dayStart(), TimeUtil.dayEnd()
    )

    suspend fun log(
        packageName: String,
        label: String,
        action: String,
        mode: String,
        sessionId: Long? = null,
        passMinutes: Int = 0
    ) {
        eventDao.insert(
            BlockEvent(
                packageName = packageName,
                label = label,
                at = System.currentTimeMillis(),
                action = action,
                mode = mode,
                sessionId = sessionId,
                passMinutes = passMinutes
            )
        )
    }

    suspend fun blockedTodayFor(packageName: String): Int =
        eventDao.blockedCountFor(packageName, TimeUtil.dayStart(), TimeUtil.dayEnd())

    fun observeBlockedToday(): Flow<Int> =
        eventDao.observeBlockedCount(TimeUtil.dayStart(), TimeUtil.dayEnd())

    fun observePassedToday(): Flow<Int> =
        eventDao.observePassedCount(TimeUtil.dayStart(), TimeUtil.dayEnd())

    fun observeTopBlockedToday(): Flow<String?> =
        eventDao.observeTopBlockedPackage(TimeUtil.dayStart(), TimeUtil.dayEnd())

    fun observeWeeklyPassed(): Flow<Int> = eventDao.observePassedSince(TimeUtil.weekStart())

    fun observeWeeklyLateNightPassed(): Flow<Int> =
        eventDao.observeLateNightPassedSince(TimeUtil.weekStart())

    /** 最近 N 天按「周几 × 小时」聚合的拦截次数。 */
    suspend fun heatmap(days: Int = 28): List<HeatCell> =
        eventDao.heatmap(System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L)

    suspend fun sessionsToday(): List<FocusSession> =
        sessionDao.sessionsBetween(TimeUtil.dayStart(), TimeUtil.dayEnd())

    fun observeSessionsToday(): Flow<Int> =
        sessionDao.observeSessionsSince(TimeUtil.dayStart(), TimeUtil.dayEnd())

    suspend fun blockedByPackageToday(): List<PackageCount> =
        eventDao.blockedByPackage(TimeUtil.dayStart(), TimeUtil.dayEnd())
}