package com.yinzijun.focusguard.widget

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.yinzijun.focusguard.MainActivity
import com.yinzijun.focusguard.R
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.prefs.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * App 图标长按弹出的动态快捷方式（只两条）：
 * 1. 开始专注 —— 用首页上次选的分组 / 时长 / 放松时长 / 硬模式；
 * 2. 结束循环 —— 等同于前台服务里的「结束循环」。
 * 只走自己的 MainActivity（本来就要 export），不额外对外暴露广播接口。
 */
object Shortcuts {

    const val ACTION_SHORTCUT_FOCUS = "com.yinzijun.focusguard.action.SHORTCUT_FOCUS"
    const val ACTION_SHORTCUT_END = "com.yinzijun.focusguard.action.SHORTCUT_END"

    private const val ID_FOCUS = "shortcut_start_focus"
    private const val ID_END = "shortcut_end_loop"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 异步刷新：分组名要查库，别在主线程等。 */
    fun refresh(context: Context) {
        val ctx = context.applicationContext
        scope.launch {
            val groupName = if (Prefs.focusGroupId == Prefs.ALL_GROUPS) {
                "全部受管"
            } else {
                runCatching { Graph.groupRepository.nameOf(Prefs.focusGroupId) }.getOrNull() ?: "分组"
            }
            val minutes = Prefs.focusMinutes
            val hard = if (Prefs.hardMode) " · 硬模式" else ""
            val focus = ShortcutInfoCompat.Builder(ctx, ID_FOCUS)
                .setShortLabel("开始专注")
                .setLongLabel("专注 · $groupName · $minutes 分钟$hard")
                .setIcon(IconCompat.createWithResource(ctx, R.drawable.ic_launcher_foreground))
                .setIntent(Intent(ctx, MainActivity::class.java).setAction(ACTION_SHORTCUT_FOCUS))
                .build()
            val end = ShortcutInfoCompat.Builder(ctx, ID_END)
                .setShortLabel("结束循环")
                .setLongLabel("结束当前专注循环")
                .setIcon(IconCompat.createWithResource(ctx, R.drawable.ic_launcher_foreground))
                .setIntent(Intent(ctx, MainActivity::class.java).setAction(ACTION_SHORTCUT_END))
                .build()
            runCatching { ShortcutManagerCompat.setDynamicShortcuts(ctx, listOf(focus, end)) }
        }
    }
}