package com.yinzijun.focusguard.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.yinzijun.focusguard.MainActivity
import com.yinzijun.focusguard.R
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.guard.toActive
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 专注倒计时前台服务。只由用户在前台点「开始专注」拉起，不做后台自启，
 * 以避开 Android 15+ 对后台启动前台服务的限制。
 */
class FocusSessionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var countdownJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 25)
                val hard = intent.getBooleanExtra(EXTRA_HARD, false)
                val placeholderEnd = System.currentTimeMillis() + minutes * 60_000L
                startForeground(NOTIFICATION_ID, buildNotification(placeholderEnd, hard))
                scope.launch {
                    val now = System.currentTimeMillis()
                    val existing = Graph.guardRepository.activeSession()
                    val stillRunning = existing != null &&
                        existing.startedAt + existing.plannedMinutes * 60_000L > now
                    if (existing != null && stillRunning) {
                        // 进程被杀或应用被系统回收后回来：接着原来的会话继续倒数，不另起一段
                        val active = existing.toActive()
                        GuardState.setSession(active)
                        scheduleCountdown(active.endsAt, active.hardMode)
                    } else {
                        if (existing != null) {
                            Graph.guardRepository.finishSession(existing.id, early = true)
                        }
                        val session = Graph.guardRepository.startSession(minutes, hard)
                        val active = session.toActive()
                        GuardState.setSession(active)
                        scheduleCountdown(active.endsAt, hard)
                    }
                }
            }

            ACTION_STOP -> scope.launch { finishCurrent(early = true, notify = false) }

            else -> Unit
        }
        return START_NOT_STICKY
    }

    private fun scheduleCountdown(endsAt: Long, hard: Boolean) {
        countdownJob?.cancel()
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(endsAt, hard))
        countdownJob = scope.launch {
            val remaining = endsAt - System.currentTimeMillis()
            if (remaining > 0) delay(remaining)
            finishCurrent(early = false, notify = true)
        }
    }

    private suspend fun finishCurrent(early: Boolean, notify: Boolean) {
        val active = GuardState.session.value
            ?: Graph.guardRepository.activeSession()?.toActive()
        if (active != null) {
            Graph.guardRepository.finishSession(active.id, early)
        }
        GuardState.setSession(null)
        countdownJob?.cancel()
        countdownJob = null
        if (notify && active != null) {
            val spent = active.elapsedMinutes()
            notifyDone(
                if (early) "专注提前结束 · 这次 $spent 分钟" else "专注完成 · $spent 分钟"
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(endsAt: Long, hard: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, FocusSessionService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("专注中" + if (hard) " · 硬模式" else "")
            .setContentText("受管应用正被拦住。点开静界可长按 3 秒结束。")
            .setWhen(endsAt)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "结束专注", stop)
            .build()
    }

    private fun notifyDone(text: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("静界")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(DONE_NOTIFICATION_ID, n)
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_focus),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_focus_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        countdownJob?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "focus_session"
        private const val NOTIFICATION_ID = 1001
        private const val DONE_NOTIFICATION_ID = 1002

        const val ACTION_START = "com.yinzijun.focusguard.action.START"
        const val ACTION_STOP = "com.yinzijun.focusguard.action.STOP"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_HARD = "hard"

        fun start(context: Context, minutes: Int, hardMode: Boolean) {
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MINUTES, minutes)
                putExtra(EXTRA_HARD, hardMode)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, FocusSessionService::class.java).apply { action = ACTION_STOP }
            )
        }
    }
}