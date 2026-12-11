package com.yinzijun.focusguard

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.yinzijun.focusguard.core.design.FocusGuardTheme
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.security.AppLock
import com.yinzijun.focusguard.ui.FocusGuardRoot

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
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
}