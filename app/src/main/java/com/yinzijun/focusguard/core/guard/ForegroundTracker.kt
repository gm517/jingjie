package com.yinzijun.focusguard.core.guard

/**
 * 记一下「现在前台是谁」。
 *
 * 无障碍服务每次切换都会更新这里；精确闹钟响起时进程可能刚被拉起，
 * 这时只能靠这份记录判断要不要立刻把拦截页压上去。
 */
object ForegroundTracker {

    @Volatile
    var packageName: String? = null
        private set

    @Volatile
    var label: String = ""
        private set

    @Volatile
    var updatedAt: Long = 0L
        private set

    fun update(pkg: String, label: String) {
        packageName = pkg
        this.label = label
        updatedAt = System.currentTimeMillis()
    }

    fun clear() {
        packageName = null
        label = ""
        updatedAt = 0L
    }

    /** 记录是否还算新鲜（5 分钟内），太久的不敢拿来判。 */
    fun isFresh(now: Long = System.currentTimeMillis()): Boolean =
        packageName != null && now - updatedAt < 5 * 60_000L
}