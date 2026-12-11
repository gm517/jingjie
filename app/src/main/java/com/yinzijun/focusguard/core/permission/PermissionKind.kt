package com.yinzijun.focusguard.core.permission

/**
 * 决定这个 App 能否工作的五项系统授权。
 * required = true 的两项直接决定拦截能不能发生，其余只影响可用性与统计精度。
 */
enum class PermissionKind(
    val title: String,
    val why: String,
    val required: Boolean
) {
    ACCESSIBILITY(
        title = "无障碍服务",
        why = "识别你正在打开哪个 App。这是拦截能力的唯一来源，缺它整个 App 等于装饰。",
        required = true
    ),
    OVERLAY(
        title = "显示在其他应用上层",
        why = "让拦截页能压在目标 App 上面，同时也是官方允许后台拉起拦截页的豁免条件。",
        required = true
    ),
    NOTIFICATION(
        title = "通知权限",
        why = "专注倒计时需要在通知栏常驻，否则系统随时可能收走前台服务。",
        required = false
    ),
    USAGE_ACCESS(
        title = "使用情况访问",
        why = "统计每个 App 的用时与复犯率。缺它只会让看板变简单，不影响拦截。",
        required = false
    ),
    BATTERY(
        title = "电池优化白名单",
        why = "OriginOS 清理后台时会杀掉本应用，导致拦截静默失效。",
        required = false
    )
}