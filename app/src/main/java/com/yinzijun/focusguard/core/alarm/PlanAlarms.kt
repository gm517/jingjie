package com.yinzijun.focusguard.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.data.entity.SchedulePlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * 计划边界的精确闹钟。
 *
 * 为什么需要它：无障碍服务的 10 秒 tick 只在有前台事件时可靠，熄屏/待机时会被系统压住，
 * 计划是 19:00 开始、结果 19:00:40 才拦，体感就是「不准」。这里用
 * setExactAndAllowWhileIdle 把「下一次边界」钉死在系统里，醒来先判一次再排下一次。
 */
object PlanAlarms {

    const val ACTION_PLAN_ALARM = "com.yinzijun.focusguard.action.PLAN_ALARM"

    private const val REQUEST_CODE = 7301
    private const val TAG = "FocusGuard/Alarm"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 重新排下一次边界（每次改计划、开机、闹钟触发后都调一遍）。 */
    fun reschedule(context: Context) {
        val app = context.applicationContext
        scope.launch {
            val plans = runCatching { Graph.planRepository.enabledPlans() }.getOrDefault(emptyList())
            val now = System.currentTimeMillis()
            val next = plans.mapNotNull { nextBoundary(it, now) }.minOrNull()
            arm(app, next)
        }
    }

    private fun arm(context: Context, at: Long?) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context)
        manager.cancel(pending)
        if (at == null) {
            Log.i(TAG, "没有启用的计划，闹钟已清空")
            return
        }
        val type = AlarmManager.RTC_WAKEUP
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(type, at, pending)
            } else {
                manager.setAndAllowWhileIdle(type, at, pending)
            }
            Log.i(TAG, "下一次计划边界：" + Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
        } catch (t: Throwable) {
            Log.w(TAG, "排闹钟失败", t)
        }
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, PlanAlarmReceiver::class.java).setAction(ACTION_PLAN_ALARM),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /**
     * 这条计划的下一个边界（开始或结束）时刻。跨零点的计划结束点落在第二天，
     * 所以从「昨天」开始扫，避免凌晨错过上一段计划的结束。
     */
    fun nextBoundary(plan: SchedulePlan, now: Long): Long? {
        if (plan.startMinute == plan.endMinute) return null
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        var best = Long.MAX_VALUE
        for (offset in -1L..7L) {
            val day = today.plusDays(offset)
            if (!plan.runsOn(SchedulePlan.dayIndex(day.dayOfWeek))) continue
            val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val startAt = dayStart + plan.startMinute * 60_000L
            val endAt = if (plan.startMinute > plan.endMinute) {
                day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() +
                    plan.endMinute * 60_000L
            } else {
                dayStart + plan.endMinute * 60_000L
            }
            listOf(startAt, endAt).forEach { candidate ->
                if (candidate > now + 1_500L && candidate < best) best = candidate
            }
        }
        return best.takeIf { it != Long.MAX_VALUE }
    }

    /** 设备时间/时区被改动后，系统会发这个广播，边界得重排。 */
    fun onTimeChanged(context: Context) = reschedule(context)
}