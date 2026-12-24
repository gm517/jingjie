package com.yinzijun.focusguard.core.permission

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * 国产 ROM 自己的「后台弹出界面」开关。
 *
 * AOSP 只要求「显示在其他应用上层」，但 vivo / iQOO（OriginOS）、小米 / 红米（HyperOS）、
 * OPPO / 一加（ColorOS）等另外加了一道自己的开关：应用在后台时允许不允许它弹出界面。
 * 没开它时，无障碍服务里 startActivity(BlockActivity) 不会抛异常，只是什么都不会显示——
 * 2026-12-24 在 iQOO Neo8 真机上实测确认：开了它拦截页立刻正常弹出，关着就静默失效。
 *
 * 这个开关没有公开的读取 API，静界读不到它的状态，所以只能：机型匹配时给出提示 + 尽量
 * 直接打开对应的系统设置页，让用户自己确认。
 */
object OemPermissions {

    private val id: String = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()

    val isVivo: Boolean = id.contains("vivo") || id.contains("iqoo")
    val isXiaomi: Boolean = id.contains("xiaomi") || id.contains("redmi") || id.contains("poco")
    val isOppo: Boolean = id.contains("oppo") || id.contains("oneplus") || id.contains("realme")
    val isHuawei: Boolean = id.contains("huawei") || id.contains("honor")

    /** 哪些机型需要额外提醒用户去开「后台弹出界面」。 */
    val needsBackgroundPopup: Boolean get() = isVivo || isXiaomi || isOppo || isHuawei

    /** 卡片标题。 */
    val cardTitle: String
        get() = when {
            isVivo -> "OriginOS 还要手动三步"
            isXiaomi -> "澎湃 / MIUI 还要手动几步"
            isOppo -> "ColorOS 还要手动几步"
            isHuawei -> "鸿蒙 / EMUI 还要手动几步"
            else -> "还要手动几步"
        }

    /** 第一项：后台弹出界面怎么开（各家用词不同）。 */
    val backgroundPopupStep: String
        get() = when {
            isVivo -> "后台弹出界面：点下面按钮打开权限管理 → 切到上方「权限」→ 下滑找「后台弹出界面」→ 打开「静界」"
            isXiaomi -> "后台弹出界面：点下面按钮进应用权限 → 后台弹出界面 / 显示悬浮窗 → 允许"
            isOppo -> "后台弹出界面：点下面按钮进应用权限 → 后台弹出界面 / 悬浮窗 → 允许"
            isHuawei -> "后台弹出界面：点下面按钮进应用权限 → 悬浮窗 / 后台弹出界面 → 允许"
            else -> ""
        }

    /** 设置按钮文案。 */
    val openLabel: String
        get() = if (isVivo) "打开权限管理" else "打开应用权限"

    /** 尝试跳到系统的权限页；跳不了就退回应用详情页。返回是否已成功拉起。 */
    fun openBackgroundPopupSettings(context: Context): Boolean {
        if (isVivo) {
            val i = Intent().setComponent(
                ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.PurviewTabActivity"
                )
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(i) }.isSuccess) return true
        }
        if (isXiaomi) {
            val i = Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
            ).putExtra("extra_pkgname", context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(i) }.isSuccess) return true
        }
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(fallback) }.isSuccess
    }
}