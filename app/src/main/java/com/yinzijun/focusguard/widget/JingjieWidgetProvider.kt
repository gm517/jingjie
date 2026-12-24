package com.yinzijun.focusguard.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.yinzijun.focusguard.MainActivity
import com.yinzijun.focusguard.R
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.guard.toActive
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.util.TimeUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 主屏小组件：今日专注分钟 + 拦截 / 放行次数 + 此刻状态（专注中 / 放松中 / 空闲）。
 * 点一下打开静界首页的一键专注卡片；不在小组件里直接开始，防误触。
 *
 * 刷新时机：状态或数据一变（GuardRepository 写入、前台服务切阶段、自律模式开关）主动推一次；
 * 另外系统按 updatePeriodMillis 每 30 分钟兜底拉一次。
 */
class JingjieWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        JingjieWidget.refresh(context)
    }
}

object JingjieWidget {
    private const val TAG = "FocusGuard/Widget"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 状态或今日数据变了就调一次：重读数据库并刷新所有已添加的小组件。 */
    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch {
            runCatching { updateAll(app) }.onFailure { Log.w(TAG, "刷新小组件失败", it) }
        }
    }

    private suspend fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, JingjieWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val views = build(context)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    private suspend fun build(context: Context): RemoteViews {
        val now = System.currentTimeMillis()
        val focusMinutes = Graph.guardRepository.focusMillisToday() / 60_000L
        val blocked = Graph.guardRepository.blockedTodayCount()
        val passed = Graph.guardRepository.passedTodayCount()

        val row = Graph.guardRepository.activeSession()
        val status = when {
            !Prefs.guardEnabled -> "自律模式已关闭"
            row != null && now < row.startedAt + row.plannedMinutes * 60_000L -> {
                val active = row.toActive()
                val remain = TimeUtil.formatRemaining(active.endsAt - now)
                if (active.isBreak) {
                    "放松中 · 剩 $remain"
                } else {
                    val group = active.groupId?.let { Graph.groupRepository.nameOf(it) } ?: "全部受管"
                    "专注中 · $group · 剩 $remain"
                }
            }
            Prefs.loopActive -> "循环进行中 · 第 ${Prefs.loopRound}/${Prefs.loopRounds} 轮"
            else -> "点一下开始专注"
        }

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return RemoteViews(context.packageName, R.layout.widget_jingjie).apply {
            setTextViewText(R.id.widget_focus, "今日专注 $focusMinutes 分钟")
            setTextViewText(R.id.widget_stats, "拦截 $blocked 次 · 放行 $passed 次")
            setTextViewText(R.id.widget_status, status)
            setOnClickPendingIntent(R.id.widget_root, open)
        }
    }
}