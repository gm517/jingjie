package com.yinzijun.focusguard

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.yinzijun.focusguard.core.design.FocusGuardTheme
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.permission.PermissionChecker
import com.yinzijun.focusguard.core.permission.PermissionKind
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.security.AppLock
import com.yinzijun.focusguard.service.FocusSessionService
import com.yinzijun.focusguard.ui.FocusGuardRoot
import com.yinzijun.focusguard.widget.Shortcuts

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (handleShortcut(intent)) return
        setContent {
            // 静界是夜间使用的工具，界面固定深色，避免白天/黑夜两套观感不一致
            FocusGuardTheme(darkTheme = true) {
                val unlocked by AppLock.unlocked.collectAsState()
                val activity = LocalContext.current as? ComponentActivity
                // 锁着的时候连截图也不给：防止用「截图 → 相册」的路子绕过应用锁
                LaunchedEffect(unlocked) {
                    if (Prefs.hasPasscode && !unlocked) {
                        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
                FocusGuardRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcut(intent)
    }

    /**
     * 图标长按快捷方式（动态快捷方式 → 显式 Intent 打到 MainActivity）。
     * 处理掉返回 true：不铺界面，直接 finish，不在后台留下一个空白任务。
     */
    private fun handleShortcut(intent: Intent?): Boolean {
        val action = intent?.action ?: return false
        if (action != Shortcuts.ACTION_SHORTCUT_FOCUS && action != Shortcuts.ACTION_SHORTCUT_END) return false
        // 改成普通 MAIN，避免 Activity 重建时把同一个快捷动作再执行一遍
        intent.action = Intent.ACTION_MAIN

        if (action == Shortcuts.ACTION_SHORTCUT_END) {
            FocusSessionService.endLoop(this)
            Toast.makeText(this, "已结束本轮循环", Toast.LENGTH_SHORT).show()
            finish()
            return true
        }

        // 开始专注：用首页上次选的分组 / 时长 / 放松时长 / 硬模式
        val snapshot = PermissionChecker.snapshot(this)
        val missing = PermissionKind.entries.filter { it.required && snapshot[it] != true }
        val blockedReason = when {
            !Prefs.guardEnabled -> "自律模式关着，先打开再开始"
            GuardState.session.value != null || Prefs.loopActive -> "已经在专注循环里了"
            missing.isNotEmpty() -> "先补齐必需权限：" + missing.joinToString("、") { it.title }
            else -> null
        }
        if (blockedReason != null) {
            // 开不了就把正常界面打开，让用户自己看首页哪一项没就绪
            Toast.makeText(this, blockedReason, Toast.LENGTH_LONG).show()
            return false
        }
        FocusSessionService.start(
            context = this,
            minutes = Prefs.focusMinutes,
            hardMode = Prefs.hardMode,
            groupId = Prefs.focusGroupId,
            breakMinutes = Prefs.focusBreakMinutes,
            rounds = 4
        )
        Toast.makeText(this, "开始 ${Prefs.focusMinutes} 分钟专注", Toast.LENGTH_SHORT).show()
        finish()
        return true
    }
}