package com.yinzijun.focusguard.core.guard

import android.content.Context
import com.yinzijun.focusguard.core.alarm.PlanAlarms
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.data.entity.FocusSession
import com.yinzijun.focusguard.core.data.entity.SchedulePlan
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.util.TimeUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

enum class GuardMode { FOCUS, SLEEP, PLAN, QUOTA }

data class ActiveSession(
    val id: Long,
    val startedAt: Long,
    val endsAt: Long,
    val plannedMinutes: Int,
    val hardMode: Boolean,
    /** 本轮锁定的分组；null 表示全部受管 App。 */
    val groupId: Long? = null,
    /** "focus" 专注 / "break" 放松。 */
    val phase: String = FocusSession.PHASE_FOCUS
) {
    val isBreak: Boolean get() = phase == FocusSession.PHASE_BREAK

    fun remaining(now: Long = System.currentTimeMillis()): Long = (endsAt - now).coerceAtLeast(0)

    fun elapsedMinutes(now: Long = System.currentTimeMillis()): Int =
        ((now - startedAt) / 60_000L).toInt().coerceAtLeast(0)
}

/** 循环进度，首页用来显示「第 2 / 4 轮」。 */
data class LoopStatus(
    val active: Boolean = false,
    val round: Int = 1,
    val rounds: Int = 4
)

data class Verdict(
    val blocked: Boolean,
    val mode: GuardMode? = null,
    val sessionId: Long? = null,
    val hardMode: Boolean = false,
    val passesLeft: Int = 0,
    /** 拦截页副标题，比如「「早自习」07:00 – 08:00」。 */
    val detail: String? = null
)

/**
 * 拦截决策的唯一权威。无障碍服务、拦截页、首页都只读这里，避免各处规则不一致。
 *
 * 判定顺序（先命中先算）：
 * 1. 自律模式总开关关掉 → 全放行；
 * 2. 未纳入分组的 App → 放行；
 * 3. 一键专注进行中 → 拦（每轮 2 次放行额度）；
 * 4. 弹性额度超额 → 锁死（0 次放行，只能关掉）；
 * 5. 命中定时屏蔽计划 → 拦（同一计划窗口 2 次额度）；
 * 6. 落在 23:30–07:00 睡眠时段 → 拦（一晚 2 次额度）。
 */
object GuardState {

    const val SLEEP_START_MINUTE = 23 * 60 + 30
    const val SLEEP_END_MINUTE = 7 * 60
    const val PASSES_PER_BLOCK = 2

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 正在进行的专注会话。 */
    val session = MutableStateFlow<ActiveSession?>(null)

    /** 受管应用 → 显示名。 */
    val managedLabels = MutableStateFlow<Map<String, String>>(emptyMap())

    /** 受管应用 → 所属分组（额度按分组生效时要用）。 */
    val managedGroupIds = MutableStateFlow<Map<String, Long>>(emptyMap())

    /** 分组 id → 名称，拦截页与首页展示用。 */
    val groupNames = MutableStateFlow<Map<Long, String>>(emptyMap())

    /** 循环进度（放松 → 自动下一轮）。 */
    val loop = MutableStateFlow(LoopStatus())

    /** 全部定时屏蔽计划。 */
    val plans = MutableStateFlow<List<SchedulePlan>>(emptyList())

    val sleepEnabled = MutableStateFlow(true)

    /** 自律模式总开关。关掉时一切判定都返回「放行」，等于整套拦截停止工作。 */
    val enabled = MutableStateFlow(true)

    /** 当前是否处于睡眠屏蔽时段（仅用于界面展示，每秒刷新）。 */
    val sleepActive = MutableStateFlow(false)

    private val passesUsed = MutableStateFlow(0)
    private val grants = MutableStateFlow<Map<String, Long>>(emptyMap())
    private var windowKey: String = ""

    fun bootstrap(context: Context) {
        enabled.value = Prefs.guardEnabled
        sleepEnabled.value = Prefs.sleepEnabled
        QuotaState.bootstrap(context)
        scope.launch {
            Graph.appRepository.observeAll().collect { apps ->
                managedLabels.value = apps
                    .filter { it.groupId != null }
                    .associate { it.packageName to it.label }
                managedGroupIds.value = apps
                    .mapNotNull { app -> app.groupId?.let { app.packageName to it } }
                    .toMap()
            }
        }
        scope.launch {
            Graph.planRepository.observeAll().collect {
                plans.value = it
                // 计划一变就重排精确闹钟，避免「改了时间但边界还按旧的响」
                PlanAlarms.reschedule(Graph.context)
            }
        }
        scope.launch {
            Graph.groupRepository.observeSummaries().collect { groups ->
                groupNames.value = groups.associate { it.group.id to it.group.name }
            }
        }
        scope.launch {
            val active = Graph.guardRepository.activeSession()
            if (active != null) {
                val endsAt = active.startedAt + active.plannedMinutes * 60_000L
                if (System.currentTimeMillis() >= endsAt) {
                    // 到点了：循环还在就交给前台服务推进（放松 / 下一轮），别在这儿直接收尾
                    if (!Prefs.loopActive) Graph.guardRepository.finishSession(active.id, early = false)
                } else {
                    session.value = active.toActive()
                }
            }
        }
        tickSleepWindow()
    }

    fun setSleepEnabled(context: Context, enabled: Boolean) {
        Prefs.sleepEnabled = enabled
        sleepEnabled.value = enabled
        tickSleepWindow()
    }

    fun setEnabled(context: Context, on: Boolean) {
        Prefs.guardEnabled = on
        enabled.value = on
        if (!on) {
            sleepActive.value = false
            QuotaState.pauseTracking()
        } else {
            tickSleepWindow()
        }
        com.yinzijun.focusguard.widget.JingjieWidget.refresh(context)
    }

    fun tickSleepWindow(now: Long = System.currentTimeMillis()) {
        sleepActive.value = enabled.value && sleepEnabled.value &&
            TimeUtil.inWindow(now, SLEEP_START_MINUTE, SLEEP_END_MINUTE)
    }

    fun isManaged(packageName: String): Boolean = managedLabels.value.containsKey(packageName)

    fun labelOf(packageName: String): String = managedLabels.value[packageName] ?: packageName

    fun groupIdOf(packageName: String): Long? = managedGroupIds.value[packageName]

    fun groupLabel(id: Long): String = groupNames.value[id] ?: "分组 $id"

    /** null 表示「全部受管 App」。 */
    fun inFocusGroup(groupId: Long?, packageName: String): Boolean =
        groupId == null || managedGroupIds.value[packageName] == groupId

    /** 此刻是否处在放松阶段（专注拦截全放开，计划 / 额度 / 睡眠照旧）。 */
    fun inBreak(now: Long = System.currentTimeMillis()): Boolean {
        val active = session.value ?: return false
        return active.isBreak && now < active.endsAt
    }

    fun setLoop(active: Boolean, round: Int, rounds: Int) {
        Prefs.loopActive = active
        Prefs.loopRound = round
        Prefs.loopRounds = rounds
        loop.value = LoopStatus(active, round, rounds)
    }

    /** 进入睡眠时段时循环必须断开，否则一夜之间都在「专注」。 */
    fun inSleepWindow(now: Long = System.currentTimeMillis()): Boolean =
        sleepEnabled.value && TimeUtil.inWindow(now, SLEEP_START_MINUTE, SLEEP_END_MINUTE)

    fun passesLeft(): Int = (PASSES_PER_BLOCK - passesUsed.value).coerceAtLeast(0)

    /**
     * 此刻命中的定时计划。跨零点的计划（如 23:00–01:00）按「属于开始那一天」判断重复规则，
     * 所以凌晨那半段仍然算前一天设的那一次。
     */
    fun activePlan(now: Long = System.currentTimeMillis()): SchedulePlan? {
        if (!enabled.value) return null
        val zone = ZoneId.systemDefault()
        val time = Instant.ofEpochMilli(now).atZone(zone)
        val minute = time.hour * 60 + time.minute
        val anchor = time
        return plans.value.firstOrNull { plan ->
            if (!plan.enabled || plan.startMinute == plan.endMinute) return@firstOrNull false
            if (!TimeUtil.inWindow(now, plan.startMinute, plan.endMinute)) return@firstOrNull false
            val afterMidnight = plan.startMinute > plan.endMinute && minute < plan.endMinute
            val dayIndex = SchedulePlan.dayIndex(
                if (afterMidnight) anchor.minusDays(1).dayOfWeek else anchor.dayOfWeek
            )
            plan.runsOn(dayIndex)
        }
    }

    fun planDetail(plan: SchedulePlan): String =
        "「${plan.name}」" +
            TimeUtil.formatMinuteOfDay(plan.startMinute) + " – " +
            TimeUtil.formatMinuteOfDay(plan.endMinute)

    /** 此刻是否落在这条计划自己的时段里（不看 type，用于规则页的只读锁）。 */
    fun isPlanExecutingNow(plan: SchedulePlan, now: Long = System.currentTimeMillis()): Boolean =
        plan.enabled && activePlan(now)?.id == plan.id

    /** 此刻是否处在「宽限」计划里：这段时间一切放行，连专注都让路。 */
    fun activeGrace(now: Long = System.currentTimeMillis()): SchedulePlan? =
        activePlan(now)?.takeIf { it.isGrace }

    /**
     * 判定某个包名此刻该不该被拦。
     */
    fun evaluate(packageName: String, now: Long = System.currentTimeMillis()): Verdict {
        if (!enabled.value) return Verdict(false)
        if (!isManaged(packageName)) return Verdict(false)

        val plan = activePlan(now)

        // 0. 宽限计划：优先级最高，这段时间什么都不拦（自己开的窗口，认账）
        if (plan != null && plan.isGrace) return Verdict(false)

        // 1. 一键专注：只拦本轮选中的分组，其他分组照常；放松阶段整段跳过
        val active = session.value
        if (active != null && now < active.endsAt && !active.isBreak &&
            inFocusGroup(active.groupId, packageName)
        ) {
            syncWindow("focus-${active.id}")
            val detail = active.groupId?.let { groupLabel(it) }
            val grant = liveGrant(packageName, now)
            if (grant) {
                return Verdict(false, GuardMode.FOCUS, active.id, active.hardMode, passesLeft(), detail)
            }
            return Verdict(
                blocked = true,
                mode = GuardMode.FOCUS,
                sessionId = active.id,
                hardMode = active.hardMode,
                passesLeft = passesLeft(),
                detail = detail
            )
        }

        // 2. 弹性额度：超额即锁死，没有放行额度
        if (QuotaState.isOver(packageName, now)) {
            val limit = QuotaState.limitFor(packageName)
            val kind = QuotaState.overKind(packageName, now)
            val detail = if (kind == "daily") {
                "今天已用 ${TimeUtil.formatDuration(QuotaState.usedToday(packageName, now))}" +
                    " · 上限 ${limit?.dailyMinutes ?: 0} 分钟"
            } else {
                "这一节已用 ${TimeUtil.formatDuration(QuotaState.sessionUsed(packageName, now))}" +
                    " · 单次上限 ${limit?.sessionMinutes ?: 0} 分钟"
            }
            return Verdict(
                blocked = true,
                mode = GuardMode.QUOTA,
                hardMode = true,
                passesLeft = 0,
                detail = detail
            )
        }

        // 3. 定时屏蔽计划
        if (plan != null) {
            syncWindow("plan-${plan.id}-${TimeUtil.dayStart(now) / 86_400_000L}")
            if (liveGrant(packageName, now)) {
                return Verdict(false, GuardMode.PLAN, null, false, passesLeft())
            }
            return Verdict(
                blocked = true,
                mode = GuardMode.PLAN,
                hardMode = false,
                passesLeft = passesLeft(),
                detail = planDetail(plan)
            )
        }

        // 4. 固定睡眠时段
        val sleepNow = sleepEnabled.value &&
            TimeUtil.inWindow(now, SLEEP_START_MINUTE, SLEEP_END_MINUTE)
        if (!sleepNow) return Verdict(false)

        syncWindow(
            "sleep-" + (TimeUtil.dayStart(now) / 86_400_000L)
        )
        if (liveGrant(packageName, now)) {
            return Verdict(false, GuardMode.SLEEP, null, false, passesLeft())
        }
        return Verdict(
            blocked = true,
            mode = GuardMode.SLEEP,
            hardMode = false,
            passesLeft = passesLeft()
        )
    }

    /** 放行还在有效期内返回 true；过期就顺手清掉。 */
    private fun liveGrant(packageName: String, now: Long): Boolean {
        val expiry = grants.value[packageName] ?: return false
        if (now < expiry) return true
        grants.value = grants.value - packageName
        return false
    }

    /** 拦截页点「放行」后调用：写入额度并开始倒计时。 */
    fun grantPass(packageName: String, minutes: Int) {
        passesUsed.value = (passesUsed.value + 1).coerceAtMost(PASSES_PER_BLOCK)
        grants.value = grants.value + (packageName to System.currentTimeMillis() + minutes * 60_000L)
        persistPasses()
    }

    fun activeGrantExpiry(packageName: String): Long? =
        grants.value[packageName]?.takeIf { it > System.currentTimeMillis() }

    fun setSession(active: ActiveSession?) {
        session.value = active
        enterWindow(active?.let { "focus-${it.id}" } ?: "")
    }

    private fun syncWindow(key: String) {
        if (key != windowKey) enterWindow(key)
    }

    /**
     * 切换「这一轮屏蔽」：新窗口清零额度，同一窗口（比如进程重启后）从磁盘接着用。
     */
    private fun enterWindow(key: String) {
        windowKey = key
        if (key.isEmpty()) {
            passesUsed.value = 0
            grants.value = emptyMap()
            return
        }
        if (Prefs.passWindow == key) {
            passesUsed.value = Prefs.passesUsed.coerceIn(0, PASSES_PER_BLOCK)
            grants.value = decodeGrants(Prefs.passGrants)
                .filterValues { it > System.currentTimeMillis() }
        } else {
            passesUsed.value = 0
            grants.value = emptyMap()
            Prefs.passWindow = key
            Prefs.passesUsed = 0
            Prefs.passGrants = ""
        }
    }

    private fun persistPasses() {
        Prefs.passWindow = windowKey
        Prefs.passesUsed = passesUsed.value
        Prefs.passGrants = grants.value.entries.joinToString("\n") { "${it.key}|${it.value}" }
    }

    private fun decodeGrants(raw: String): Map<String, Long> =
        raw.lineSequence()
            .mapNotNull { line ->
                val sep = line.lastIndexOf('|')
                if (sep <= 0) null
                else line.take(sep).takeIf { it.isNotEmpty() }?.let { pkg ->
                    line.substring(sep + 1).toLongOrNull()?.let { pkg to it }
                }
            }
            .toMap()

    suspend fun loadActiveSession() {
        val active = Graph.guardRepository.activeSession()
        session.value = active?.toActive()
    }

    suspend fun currentSessionOrNull(): ActiveSession? {
        session.value?.let { return it }
        return Graph.guardRepository.activeSession()?.toActive()
    }

    suspend fun managedCountFirst(): Int = managedLabels.value.size
}

fun FocusSession.toActive(): ActiveSession = ActiveSession(
    id = id,
    startedAt = startedAt,
    endsAt = startedAt + plannedMinutes * 60_000L,
    plannedMinutes = plannedMinutes,
    hardMode = hardMode,
    groupId = groupId,
    phase = phase
)