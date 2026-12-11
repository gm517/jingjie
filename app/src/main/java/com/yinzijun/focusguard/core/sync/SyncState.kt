package com.yinzijun.focusguard.core.sync

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import java.util.UUID

/**
 * 登录态与设备身份。单独一个 shared_prefs 文件，和业务偏好分开：
 * 退出登录时要能一次性清干净，又不能碰坏自律模式的配置。
 */
object SyncState {

    private const val FILE = "focusguard_sync"
    private const val KEY_ACCESS = "access_token"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_EXPIRES_AT = "expires_at"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_EMAIL = "email"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_DEVICE_NAME = "device_name"
    private const val KEY_LAST_SYNC = "last_sync_at"

    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    var accessToken: String
        get() = sp.getString(KEY_ACCESS, "").orEmpty()
        set(value) = sp.edit().putString(KEY_ACCESS, value).apply()

    var refreshToken: String
        get() = sp.getString(KEY_REFRESH, "").orEmpty()
        set(value) = sp.edit().putString(KEY_REFRESH, value).apply()

    /** access token 到期时刻（毫秒）。Supabase 默认 1 小时。 */
    var expiresAt: Long
        get() = sp.getLong(KEY_EXPIRES_AT, 0L)
        set(value) = sp.edit().putLong(KEY_EXPIRES_AT, value).apply()

    var userId: String
        get() = sp.getString(KEY_USER_ID, "").orEmpty()
        set(value) = sp.edit().putString(KEY_USER_ID, value).apply()

    var email: String
        get() = sp.getString(KEY_EMAIL, "").orEmpty()
        set(value) = sp.edit().putString(KEY_EMAIL, value).apply()

    var lastSyncAt: Long
        get() = sp.getLong(KEY_LAST_SYNC, 0L)
        set(value) = sp.edit().putLong(KEY_LAST_SYNC, value).apply()

    /** 设备 id 只生成一次，之后跟着这次安装走。换机就是新设备，历史记录各归各的。 */
    val deviceId: String
        get() {
            val existing = sp.getString(KEY_DEVICE_ID, "").orEmpty()
            if (existing.isNotEmpty()) return existing
            val fresh = UUID.randomUUID().toString().take(8)
            sp.edit().putString(KEY_DEVICE_ID, fresh).apply()
            return fresh
        }

    /** 设备名默认取机型，用户可改（「我的平板」比 Pixel 7a 更好认）。 */
    var deviceName: String
        get() = sp.getString(KEY_DEVICE_NAME, "").orEmpty().ifBlank { Build.MODEL ?: "我的设备" }
        set(value) = sp.edit().putString(KEY_DEVICE_NAME, value.trim()).apply()

    val signedIn: Boolean get() = accessToken.isNotEmpty() && userId.isNotEmpty()

    fun saveSession(session: AuthSession) {
        accessToken = session.accessToken
        refreshToken = session.refreshToken
        expiresAt = System.currentTimeMillis() + session.expiresInSec * 1000L - 60_000L
        userId = session.userId
        if (session.email.isNotBlank()) email = session.email
    }

    fun clear() {
        sp.edit()
            .remove(KEY_ACCESS)
            .remove(KEY_REFRESH)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_USER_ID)
            .remove(KEY_EMAIL)
            .remove(KEY_LAST_SYNC)
            .apply()
    }
}

/** 一次登录/刷新拿到的凭据。 */
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val expiresInSec: Long,
    val email: String = ""
)