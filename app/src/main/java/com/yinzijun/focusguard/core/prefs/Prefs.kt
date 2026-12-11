package com.yinzijun.focusguard.core.prefs

import android.content.Context
import android.content.SharedPreferences

/**
 * 极轻量的本地开关存储。
 */
object Prefs {

    private const val FILE = "focusguard_prefs"
    private const val KEY_ONBOARDED = "onboarded"
    private const val KEY_SLEEP_ENABLED = "sleep_enabled"
    private const val KEY_HARD_MODE = "hard_mode"
    private const val KEY_PASS_WINDOW = "pass_window"
    private const val KEY_PASSES_USED = "passes_used"
    private const val KEY_PASS_GRANTS = "pass_grants"
    private const val KEY_GUARD_ENABLED = "guard_enabled"
    private const val KEY_BLOCK_TITLE = "block_title"
    private const val KEY_QUOTA_TEXT = "quota_text"
    private const val KEY_SLEEP_TITLE = "sleep_title"
    private const val KEY_QUOTA_DAY = "quota_day"
    private const val KEY_QUOTA_USAGE = "quota_usage"
    private const val KEY_PASSCODE = "passcode"
    private const val KEY_PASS_GATE = "pass_gate"
    private const val KEY_PASS_SENTENCE = "pass_sentence"
    private const val KEY_LOCK_AFTER = "lock_after"

    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    var onboarded: Boolean
        get() = sp.getBoolean(KEY_ONBOARDED, false)
        set(value) = sp.edit().putBoolean(KEY_ONBOARDED, value).apply()

    /** 固定睡眠时段（23:30–07:00）默认开启：这是用户明确要求的场景。 */
    var sleepEnabled: Boolean
        get() = sp.getBoolean(KEY_SLEEP_ENABLED, true)
        set(value) = sp.edit().putBoolean(KEY_SLEEP_ENABLED, value).apply()

    /** 硬模式：拦截页不放行，只能关掉。默认关闭。 */
    var hardMode: Boolean
        get() = sp.getBoolean(KEY_HARD_MODE, false)
        set(value) = sp.edit().putBoolean(KEY_HARD_MODE, value).apply()

    /**
     * 当前这一轮屏蔽的标识（focus-<会话id> 或 sleep-<某天>）+ 已用放行次数。
     * 必须落盘：否则进程被系统回收后重开 App，额度会白送一遍。
     */
    var passWindow: String
        get() = sp.getString(KEY_PASS_WINDOW, "") ?: ""
        set(value) = sp.edit().putString(KEY_PASS_WINDOW, value).apply()

    var passesUsed: Int
        get() = sp.getInt(KEY_PASSES_USED, 0)
        set(value) = sp.edit().putInt(KEY_PASSES_USED, value).apply()

    /** 已放行的 App 及其到期时间，格式 `包名|到期毫秒`，换行分隔。 */
    var passGrants: String
        get() = sp.getString(KEY_PASS_GRANTS, "") ?: ""
        set(value) = sp.edit().putString(KEY_PASS_GRANTS, value).apply()

    /**
     * 自律模式总开关。关掉时整条链路都不动作：不判定、不拦截、睡眠时段也不生效。
     * 这样「只在我想管自己的时候管」是用户说了算。
     */
    var guardEnabled: Boolean
        get() = sp.getBoolean(KEY_GUARD_ENABLED, true)
        set(value) = sp.edit().putBoolean(KEY_GUARD_ENABLED, value).apply()

    /** 拦截页主文案（专注时段）。空串表示用默认的「先停一下」。 */
    var blockTitle: String
        get() = sp.getString(KEY_BLOCK_TITLE, "") ?: ""
        set(value) = sp.edit().putString(KEY_BLOCK_TITLE, value).apply()

    /** 额度用完后的提示词。空串表示用默认那句。 */
    var quotaText: String
        get() = sp.getString(KEY_QUOTA_TEXT, "") ?: ""
        set(value) = sp.edit().putString(KEY_QUOTA_TEXT, value).apply()

    /** 睡眠时段拦截页主文案。空串表示用默认的「夜深了，先放下」。 */
    var sleepTitle: String
        get() = sp.getString(KEY_SLEEP_TITLE, "") ?: ""
        set(value) = sp.edit().putString(KEY_SLEEP_TITLE, value).apply()

    /** 额度用量所属日期（yyyy-MM-dd），跨天自动清零。 */
    var quotaDay: String
        get() = sp.getString(KEY_QUOTA_DAY, "") ?: ""
        set(value) = sp.edit().putString(KEY_QUOTA_DAY, value).apply()

    /** 当天各 App 已用时长，格式 `包名|毫秒`，换行分隔。 */
    var quotaUsage: String
        get() = sp.getString(KEY_QUOTA_USAGE, "") ?: ""
        set(value) = sp.edit().putString(KEY_QUOTA_USAGE, value).apply()

    const val DEFAULT_BLOCK_TITLE = "先停一下"
    const val DEFAULT_QUOTA_TEXT = "这一轮 2 次放行已经用完"
    const val DEFAULT_SLEEP_TITLE = "夜深了，先放下"

    /**
     * 应用锁密码的哈希，格式 `迭代次数$盐$哈希`（均为 Base64）。空串表示没设密码。
     * 明文密码不落盘，也不进日志。
     */
    var passcode: String
        get() = sp.getString(KEY_PASSCODE, "") ?: ""
        set(value) = sp.edit().putString(KEY_PASSCODE, value).apply()

    val hasPasscode: Boolean get() = passcode.isNotEmpty()

    /** 放行前的摩擦（等 10 秒 + 抄一句长句）。默认开启。 */
    var passGate: Boolean
        get() = sp.getBoolean(KEY_PASS_GATE, true)
        set(value) = sp.edit().putBoolean(KEY_PASS_GATE, value).apply()

    /** 退到后台多少秒之后重新上锁。 */
    var lockAfterSeconds: Int
        get() = sp.getInt(KEY_LOCK_AFTER, 60)
        set(value) = sp.edit().putInt(KEY_LOCK_AFTER, value).apply()

    /** 放行前要求抄写的那句话（可在设置里改，空则用默认）。 */
    const val PASS_SENTENCE = "我选择把时间留给更重要的事"

    var passSentence: String
        get() = sp.getString(KEY_PASS_SENTENCE, "") ?: ""
        set(value) = sp.edit().putString(KEY_PASS_SENTENCE, value).apply()

    /** 实际生效的抄写句。 */
    val effectivePassSentence: String
        get() = passSentence.ifBlank { PASS_SENTENCE }
}