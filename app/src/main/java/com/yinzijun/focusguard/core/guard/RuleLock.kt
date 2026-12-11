package com.yinzijun.focusguard.core.guard

import com.yinzijun.focusguard.core.data.entity.QuotaRule
import com.yinzijun.focusguard.core.data.entity.SchedulePlan

/**
 * 规则只读锁。
 *
 * 逻辑很简单，但它是整套东西能不能立住的关键：一条「正在生效」的规则不许改、不许删、不许关，
 * 否则手一抖点两下就能把自己放出来，前面所有拦截都成了摆设。
 *
 * - 计划：时段正在执行（含跨零点）→ 只读；
 * - 额度：今天的每日额度已经用完 → 只读（零点后自然解锁）。
 */
object RuleLock {

    fun planLocked(plan: SchedulePlan, now: Long = System.currentTimeMillis()): Boolean =
        GuardState.isPlanExecutingNow(plan, now)

    fun planLockedHint(plan: SchedulePlan): String =
        "「${plan.name}」正在执行，" + com.yinzijun.focusguard.core.util.TimeUtil
            .formatMinuteOfDay(plan.endMinute) + " 之后才能改动。"

    fun quotaLocked(rule: QuotaRule, now: Long = System.currentTimeMillis()): Boolean {
        if (rule.dailyMinutes <= 0) return false
        val used = QuotaState.usedTodayForTarget(rule.targetType, rule.targetKey, now)
        return used >= rule.dailyMinutes * 60_000L
    }

    const val QUOTA_HINT = "今天的额度已经用完，零点之后才能改动。"
}