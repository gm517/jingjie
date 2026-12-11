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

    private fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = ComponentName(context, FocusAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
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