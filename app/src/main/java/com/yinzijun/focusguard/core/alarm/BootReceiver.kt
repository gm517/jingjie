package com.yinzijun.focusguard.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.notify.Notifier
import com.yinzijun.focusguard.core.prefs.Prefs

/**
 * 开机、应用更新、时间被改：把闹钟重新钉一遍。
 * 进程起来时 FocusGuardApp.onCreate 已经初始化了本地库，这里只负责续上调度。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                Notifier.ensureChannels(context)
                PlanAlarms.reschedule(context)
                GuardState.tickSleepWindow()
                Log.i(TAG, "已恢复计划调度：${intent.action}")
                if (intent.action == Intent.ACTION_BOOT_COMPLETED && !Prefs.guardEnabled) {
                    Log.i(TAG, "自律模式关着，开机不做拦截")
                }
                // 开机前还在专注循环里：把倒计时接回来（系统可能拒绝后台拉起前台服务，失败只记日志）
                if (Prefs.loopActive && Prefs.guardEnabled) {
                    runCatching {
                        com.yinzijun.focusguard.service.FocusSessionService.resume(context)
                    }.onFailure { Log.w(TAG, "专注循环未能恢复", it) }
                }
            }
        }
    }

    private companion object {
        const val TAG = "FocusGuard/Boot"
    }
}