package com.yinzijun.focusguard.core.guard

import android.content.Context
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.data.entity.QuotaRule
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.util.TimeUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 弹性额度：记录每个 App 今天用了多久、这一节连续用了多久，超额就交给 GuardState 拦。
 *
 * 计时原则（故意放宽，不制造焦虑）：
 * - 只有前台应用在计时；切走就停表（不会把后台播放算进去）；
 * - 「单次会话」= 从这个 App 被切到前台开始连续计时，切走就清零；
 * - 「每日累计」按自然日重置，落在 SharedPreferences 里，进程被杀也不丢；
 * - 拦下来之后停止计时，避免拦截页常驻时把额度继续吃光。
 */
object QuotaState {

    data class Limit(val sessionMinutes: Int, val dailyMinutes: Int) {
        val hasLimit: Boolean get() = sessionMinutes > 0 || dailyMinutes > 0
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 全部额度规则（App 级与分组级）。 */
    val rules = MutableStateFlow<List<QuotaRule>>(emptyList())

    private var currentPackage: String? = null

    /** 这一节连续计时的起点（切走才重置）。 */
    private var sessionBeginAt = 0L

    /** 上一次结算日累计的时刻，只用来算增量，不影响 sessionBeginAt。 */
    private var lastFlushAt = 0L
    private var dailyUsed = mutableMapOf<String, Long>()

    fun bootstrap(context: Context) {
        restore()
        scope.launch {
            Graph.quotaRepository.observeAll().collect { rules.value = it }
        }
    }

    fun currentPackage(): String? = currentPackage

    /** 包名此刻生效的额度：App 级优先，其次它所属分组的额度。 */
    fun limitFor(packageName: String): Limit? {
        val all = rules.value
        all.firstOrNull {
            it.targetType == QuotaRule.TYPE_APP && it.targetKey == packageName
        }?.let { return Limit(it.sessionMinutes, it.dailyMinutes) }
        val groupId = GuardState.groupIdOf(packageName) ?: return null
        all.firstOrNull {
            it.targetType == QuotaRule.TYPE_GROUP && it.targetKey == groupId.toString()
        }?.let { return Limit(it.sessionMinutes, it.dailyMinutes) }
        return null
    }

    fun ruleFor(packageName: String): QuotaRule? {
        val all = rules.value
        all.firstOrNull {
            it.targetType == QuotaRule.TYPE_APP && it.targetKey == packageName
        }?.let { return it }
        val groupId = GuardState.groupIdOf(packageName) ?: return null
        return all.firstOrNull {
            it.targetType == QuotaRule.TYPE_GROUP && it.targetKey == groupId.toString()
        }
    }

    fun usedToday(packageName: String, now: Long = System.currentTimeMillis()): Long {
        ensureDay(now)
        val base = dailyUsed[packageName] ?: 0L
        return if (currentPackage == packageName) {
            base + (now - lastFlushAt).coerceAtLeast(0)
        } else {
            base
        }
    }

    fun sessionUsed(packageName: String, now: Long = System.currentTimeMillis()): Long =
        if (currentPackage == packageName) (now - sessionBeginAt).coerceAtLeast(0) else 0L

    /** 某条规则覆盖的范围今天一共用了多久（分组型把组内各 App 相加）。 */
    fun usedTodayForTarget(
        targetType: String,
        targetKey: String,
        now: Long = System.currentTimeMillis()
    ): Long = when (targetType) {
        QuotaRule.TYPE_APP -> usedToday(targetKey, now)
        QuotaRule.TYPE_GROUP -> GuardState.managedGroupIds.value
            .filterValues { it.toString() == targetKey }
            .keys
            .sumOf { usedToday(it, now) }
        else -> 0L
    }

    /** 超额返回 true；哪一种超额看 [overKind]。 */
    fun isOver(packageName: String, now: Long = System.currentTimeMillis()): Boolean {
        val limit = limitFor(packageName) ?: return false
        if (!limit.hasLimit) return false
        if (limit.dailyMinutes > 0 && usedToday(packageName, now) >= limit.dailyMinutes * 60_000L) return true
        if (limit.sessionMinutes > 0 && sessionUsed(packageName, now) >= limit.sessionMinutes * 60_000L) return true
        return false
    }

    /** 超额时长属于哪一档："daily" / "session" / null。 */
    fun overKind(packageName: String, now: Long = System.currentTimeMillis()): String? {
        val limit = limitFor(packageName) ?: return null
        if (limit.dailyMinutes > 0 && usedToday(packageName, now) >= limit.dailyMinutes * 60_000L) return "daily"
        if (limit.sessionMinutes > 0 && sessionUsed(packageName, now) >= limit.sessionMinutes * 60_000L) return "session"
        return null
    }

    /** 前台切到某个包：结算上一个包，重新开始这一节。 */
    fun onForeground(packageName: String, now: Long = System.currentTimeMillis()) {
        ensureDay(now)
        if (packageName == currentPackage) return
        flush(now)
        currentPackage = packageName
        sessionBeginAt = now
        lastFlushAt = now
    }

    /** 周期性结算（无障碍服务里每 10 秒调一次），让额度在停留不动时也能扣到。 */
    fun onTick(now: Long = System.currentTimeMillis()) {
        ensureDay(now)
        if (currentPackage == null) return
        flush(now)
    }

    /** 被拦截（或者回到自家界面）时暂停计时。 */
    fun pauseTracking(now: Long = System.currentTimeMillis()) {
        flush(now)
        currentPackage = null
        sessionBeginAt = 0L
        lastFlushAt = 0L
    }

    fun clearToday() {
        dailyUsed = mutableMapOf()
        Prefs.quotaUsage = ""
    }

    private fun flush(now: Long) {
        val pkg = currentPackage ?: return
        if (lastFlushAt == 0L) {
            lastFlushAt = now
            return
        }
        val delta = (now - lastFlushAt).coerceAtLeast(0)
        if (delta > 0) {
            dailyUsed[pkg] = (dailyUsed[pkg] ?: 0L) + delta
            persist()
        }
        lastFlushAt = now
    }

    private fun ensureDay(now: Long) {
        val today = LocalDate.now().toString()
        val stored = Prefs.quotaDay
        if (stored != today) {
            // 跨天了：清空累计，并把「当前这一节」的起点挪到现在
            dailyUsed = mutableMapOf()
            Prefs.quotaDay = today
            Prefs.quotaUsage = ""
            if (currentPackage != null) {
                sessionBeginAt = now
                lastFlushAt = now
            }
        }
    }

    private fun persist() {
        Prefs.quotaUsage = dailyUsed.entries.joinToString("\n") { "${it.key}|${it.value}" }
    }

    private fun restore() {
        val today = LocalDate.now().toString()
        if (Prefs.quotaDay != today) {
            Prefs.quotaDay = today
            Prefs.quotaUsage = ""
            dailyUsed = mutableMapOf()
            return
        }
        dailyUsed = Prefs.quotaUsage.lineSequence()
            .mapNotNull { line ->
                val sep = line.lastIndexOf('|')
                if (sep <= 0) null
                else line.take(sep).takeIf { it.isNotEmpty() }?.let { pkg ->
                    line.substring(sep + 1).toLongOrNull()?.let { pkg to it }
                }
            }
            .toMap()
            .toMutableMap()
    }

    fun formatUsed(millis: Long): String = TimeUtil.formatDuration(millis)
}