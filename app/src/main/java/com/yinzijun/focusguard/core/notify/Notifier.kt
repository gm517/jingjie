package com.yinzijun.focusguard.core.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.yinzijun.focusguard.MainActivity
import com.yinzijun.focusguard.R

/**
 * 计划边界、解锁提醒这类「一句话通知」。专注倒计时的常驻通知不在这里，
 * 它归 FocusSessionService 管（那是前台服务）。
 */
object Notifier {

    private const val CHANNEL_PLAN = "plan_boundary"
    private const val CHANNEL_ALERT = "alerts"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_PLAN) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_PLAN,
                    context.getString(R.string.channel_plan),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.channel_plan_desc)
                    setShowBadge(false)
                }
            )
        }
        if (manager.getNotificationChannel(CHANNEL_ALERT) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ALERT,
                    context.getString(R.string.channel_alert),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    fun planBoundary(context: Context, title: String, text: String) {
        ensureChannels(context)
        post(context, CHANNEL_PLAN, NOTIFICATION_PLAN, title, text)
    }

    fun alert(context: Context, title: String, text: String) {
        ensureChannels(context)
        post(context, CHANNEL_ALERT, NOTIFICATION_ALERT, title, text)
    }

    private fun post(context: Context, channel: String, id: Int, title: String, text: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        manager.notify(id, n)
    }

    private const val NOTIFICATION_PLAN = 2001
    private const val NOTIFICATION_ALERT = 2002
}