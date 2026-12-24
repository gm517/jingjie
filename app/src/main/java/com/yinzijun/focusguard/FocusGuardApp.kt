package com.yinzijun.focusguard

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.yinzijun.focusguard.core.alarm.PlanAlarms
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.notify.Notifier
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.security.AppLock
import com.yinzijun.focusguard.core.sync.SyncConfig
import com.yinzijun.focusguard.core.sync.SyncState
import com.yinzijun.focusguard.widget.Shortcuts

class FocusGuardApp : Application() {

    private var visible = 0

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        SyncState.init(this)
        Graph.init(this)
        GuardState.bootstrap(this)
        Notifier.ensureChannels(this)
        // 每次进程起来都把计划边界重新钉一遍：系统可能已经清掉过闹钟（重启、省电策略）
        PlanAlarms.reschedule(this)
        AppLock.refresh()
        // 动态快捷方式（长按图标）：标签跟着上次选的分组与时长走
        Shortcuts.refresh(this)

        // 没配云端地址、或没登录，就一个字节都不往外发
        if (SyncConfig.available) {
            Graph.syncManager.refreshSignedIn()
            if (SyncState.signedIn) Graph.syncManager.startPeriodic()
        }

        // 用「还有几个 Activity 可见」判断整个应用是否退到后台，这样从拦截页返回不会被误判成离开。
        // 不用 ProcessLifecycleOwner：在部分国产 ROM 上它的 ON_STOP/ON_START 收不到，锁就不生效。
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                visible += 1
                if (visible == 1) AppLock.onForeground()
            }

            override fun onActivityStopped(activity: Activity) {
                visible = (visible - 1).coerceAtLeast(0)
                if (visible == 0) AppLock.onBackground()
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}