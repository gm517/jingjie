package com.yinzijun.focusguard.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.yinzijun.focusguard.core.data.entity.BlockEvent
import com.yinzijun.focusguard.core.guard.ForegroundTracker
import com.yinzijun.focusguard.core.guard.GuardMode
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.guard.QuotaState
import com.yinzijun.focusguard.ui.block.BlockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 只负责两件事：
 * 1. 前台切到某个 App 时，问一次决策引擎，该拦就拉起拦截页；
 * 2. 每 10 秒结算一次前台用时，让「单次会话额度」在用户一直停留时也能被算到。
 * 不读屏幕内容（配置里 content 也是 false），不联网。
 */
class FocusAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val handler = Handler(Looper.getMainLooper())
    private var lastBlockedPackage: String? = null
    private var lastBlockAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            val pkg = QuotaState.currentPackage()
            if (pkg != null && pkg != packageName) {
                QuotaState.onTick()
            }
            GuardState.tickSleepWindow()
            // 停在同一个 App 里不动时，额度超了也要立刻拦
            if (pkg != null) evaluateAndBlock(pkg, debounce = false)
            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "无障碍服务已连接")
        scope.launch { GuardState.loadActiveSession() }
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, TICK_MS)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) {
            // 回到自家界面（含拦截页）：停止给被拦的 App 继续计时
            QuotaState.pauseTracking()
            return
        }
        Log.d(TAG, "前台应用: $pkg")
        ForegroundTracker.update(pkg, GuardState.labelOf(pkg))

        // 先记账：额度要在「已经用了一会儿」时才拦得住
        if (GuardState.enabled.value) {
            QuotaState.onForeground(pkg, System.currentTimeMillis())
        }

        if (!GuardState.isManaged(pkg)) {
            lastBlockedPackage = null
            return
        }
        evaluateAndBlock(pkg, debounce = true)
    }

    private fun evaluateAndBlock(pkg: String, debounce: Boolean) {
        val now = System.currentTimeMillis()
        GuardState.tickSleepWindow(now)
        val verdict = GuardState.evaluate(pkg, now)
        if (!verdict.blocked) return

        // 同一 App 400ms 内不重复拉起，挡住窗口状态抖动；时间放宽会把「被顶掉后立刻重弹」漏掉
        if (debounce && pkg == lastBlockedPackage && now - lastBlockAt < 400L) return
        if (!debounce && pkg == lastBlockedPackage && now - lastBlockAt < 3_000L) return
        lastBlockedPackage = pkg
        lastBlockAt = now

        QuotaState.pauseTracking(now)

        val mode = when (verdict.mode) {
            GuardMode.SLEEP -> BlockEvent.MODE_SLEEP
            GuardMode.PLAN -> BlockEvent.MODE_PLAN
            GuardMode.QUOTA -> BlockEvent.MODE_QUOTA
            else -> BlockEvent.MODE_FOCUS
        }
        val intent = BlockActivity.intent(
            context = this,
            packageName = pkg,
            label = GuardState.labelOf(pkg),
            mode = mode,
            sessionId = verdict.sessionId,
            detail = verdict.detail
        )
        runCatching { startActivity(intent) }
            .onFailure { Log.w(TAG, "拉起拦截页失败（检查悬浮窗 / 后台弹出界面权限）", it) }
    }

    override fun onInterrupt() {
        Log.w(TAG, "无障碍服务被中断")
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        QuotaState.pauseTracking()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "FocusGuard/A11y"
        const val TICK_MS = 10_000L
    }
}