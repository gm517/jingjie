package com.yinzijun.focusguard.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.yinzijun.focusguard.core.data.entity.BlockEvent
import com.yinzijun.focusguard.core.guard.ForegroundTracker
import com.yinzijun.focusguard.core.guard.GuardMode
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.guard.QuotaState
import com.yinzijun.focusguard.core.notify.Notifier
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.util.TimeUtil
import com.yinzijun.focusguard.ui.block.BlockActivity

/**
 * 计划边界到了：重排下一次闹钟、判一次当前前台、必要时立刻把拦截页压上去。
 * 这样即使用户一直停在某个 App 里没动，计划开始的那一刻也会被拦，而不是等下一次 tick。
 */
class PlanAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        PlanAlarms.reschedule(app)

        val now = System.currentTimeMillis()
        GuardState.tickSleepWindow(now)

        if (!Prefs.guardEnabled) return

        val plan = GuardState.activePlan(now)

        // 只说一句话，不带操作按钮：计划是自己设的，不需要再通知一次「要不要执行」
        if (plan != null) {
            Notifier.planBoundary(
                app,
                if (plan.isGrace) "宽限时段开始" else "屏蔽时段开始",
                GuardState.planDetail(plan) + " · " +
                    if (plan.isGrace) "这段时间一切放行" else "受管应用已被拦下"
            )
        } else {
            Notifier.planBoundary(
                app,
                "计划时段结束",
                "现在开始按专注、额度与睡眠的规则走。"
            )
        }

        val pkg = ForegroundTracker.packageName ?: return
        if (!ForegroundTracker.isFresh(now) || !GuardState.isManaged(pkg)) return

        val verdict = GuardState.evaluate(pkg, now)
        if (!verdict.blocked) return

        QuotaState.pauseTracking(now)
        val mode = when (verdict.mode) {
            GuardMode.SLEEP -> BlockEvent.MODE_SLEEP
            GuardMode.PLAN -> BlockEvent.MODE_PLAN
            GuardMode.QUOTA -> BlockEvent.MODE_QUOTA
            else -> BlockEvent.MODE_FOCUS
        }
        val blockIntent = BlockActivity.intent(
            context = app,
            packageName = pkg,
            label = GuardState.labelOf(pkg),
            mode = mode,
            sessionId = verdict.sessionId,
            detail = verdict.detail
        )
        runCatching { app.startActivity(blockIntent) }
            .onFailure { Log.w(TAG, "闹钟到点拉起拦截页失败（检查悬浮窗权限）", it) }
    }

    private companion object {
        const val TAG = "FocusGuard/AlarmRx"
    }
}