package com.yinzijun.focusguard.core.permission

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.yinzijun.focusguard.service.FocusAccessibilityService

object PermissionChecker {

    fun snapshot(context: Context): Map<PermissionKind, Boolean> =
        PermissionKind.entries.associateWith { granted(context, it) }

    fun requiredMissing(context: Context): List<PermissionKind> =
        PermissionKind.entries.filter { it.required && !granted(context, it) }

    fun granted(context: Context, kind: PermissionKind): Boolean = when (kind) {
        PermissionKind.ACCESSIBILITY -> isAccessibilityEnabled(context)
        PermissionKind.OVERLAY -> Settings.canDrawOverlays(context)
        PermissionKind.NOTIFICATION -> NotificationManagerCompat.from(context).areNotificationsEnabled()
        PermissionKind.USAGE_ACCESS -> hasUsageAccess(context)
        PermissionKind.BATTERY -> isIgnoringBatteryOptimizations(context)
    }

    /**
     * 两个来源都看：系统的 AccessibilityManager（真正在跑的服务）和设置里的字符串。
     * 不能只比字符串——有的系统（OriginOS 就是）把值写成短名 `包名/.类名`，
     * 直接和 `包名/全类名` 比较会误判成「没开」，于是首页说不可拦截、开始按钮也点不动。
     */
    private fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = ComponentName(context, FocusAccessibilityService::class.java)
        val manager = context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        val running = manager?.getEnabledAccessibilityServiceList(
            android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        ).orEmpty().any { info ->
            val si = info.resolveInfo?.serviceInfo ?: return@any false
            si.packageName == expected.packageName &&
                (si.name == expected.className || si.name == expected.className.substringAfterLast('.'))
        }
        if (running) return true

        val raw = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return raw.split(':').any { entry ->
            val cn = ComponentName.unflattenFromString(entry) ?: return@any false
            cn.packageName == expected.packageName && cn.className == expected.className
        }
    }

    private fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}