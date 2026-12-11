package com.yinzijun.focusguard.ui.common

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.yinzijun.focusguard.core.permission.PermissionKind
import com.yinzijun.focusguard.core.permission.PermissionLauncher

/**
 * 点「去开启」时该做什么。
 *
 * 通知权限在 Android 13 起是运行时权限：没有它前台服务的倒计时通知会被系统直接吞掉
 * （通知栏里什么都看不到，Importance 会被判成 NONE），所以这里先走系统弹窗请求，
 * 已经拒绝过（不再弹窗）再退回应用通知设置页。其余权限都是特殊授权，只能跳设置。
 */
@Composable
fun rememberPermissionAction(): (PermissionKind) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* 结果由页面 ON_RESUME 重新检查，这里不需要处理 */ }

    return remember(context, launcher) {
        { kind ->
            val needsRuntimeAsk = kind == PermissionKind.NOTIFICATION &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED

            if (needsRuntimeAsk) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                PermissionLauncher.open(context, kind)
            }
        }
    }
}