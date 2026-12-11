package com.yinzijun.focusguard.core.security

import android.util.Log
import com.yinzijun.focusguard.core.prefs.Prefs
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 应用锁状态。
 *
 * - 没设密码时永远「已解锁」，等于没这功能；
 * - 每次进程启动都要求输入；
 * - 退到后台超过 [Prefs.lockAfterSeconds] 秒再回来也要求输入。
 */
object AppLock {

    private const val TAG = "FocusGuard/Lock"

    val unlocked = MutableStateFlow(!Prefs.hasPasscode)

    private var backgroundedAt = 0L

    fun refresh() {
        unlocked.value = !Prefs.hasPasscode
    }

    fun lock() {
        if (Prefs.hasPasscode) unlocked.value = false
    }

    /** 校验密码；通过则解锁。 */
    fun tryUnlock(plain: String): Boolean {
        if (!Prefs.hasPasscode) {
            unlocked.value = true
            return true
        }
        val ok = Passcode.verify(plain, Prefs.passcode)
        if (ok) unlocked.value = true
        return ok
    }

    /** 设置或修改密码后立刻保持解锁，避免刚设完就被自己挡在门外。 */
    fun setPasscode(plain: String) {
        Prefs.passcode = if (plain.isEmpty()) "" else Passcode.hash(plain)
        unlocked.value = true
    }

    fun clearPasscode() {
        Prefs.passcode = ""
        unlocked.value = true
    }

    fun onBackground() {
        if (Prefs.hasPasscode) backgroundedAt = System.currentTimeMillis()
        Log.i(TAG, "onBackground hasPasscode=" + Prefs.hasPasscode + " at=" + backgroundedAt)
    }

    fun onForeground() {
        if (!Prefs.hasPasscode) {
            unlocked.value = true
            return
        }
        if (backgroundedAt == 0L) {
            Log.i(TAG, "onForeground 没有记录到离开时刻，跳过")
            return
        }
        val away = System.currentTimeMillis() - backgroundedAt
        Log.i(TAG, "onForeground 离开 " + (away / 1000) + " 秒，阈值 " + Prefs.lockAfterSeconds + " 秒")
        if (away >= Prefs.lockAfterSeconds * 1000L) unlocked.value = false
        backgroundedAt = 0L
    }
}