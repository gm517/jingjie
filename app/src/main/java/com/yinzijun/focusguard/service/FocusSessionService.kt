package com.yinzijun.focusguard.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.yinzijun.focusguard.MainActivity
import com.yinzijun.focusguard.R
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.data.entity.FocusSession
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.guard.toActive
import com.yinzijun.focusguard.core.prefs.Prefs
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 一键专注的前台服务。0.6.3 起它管的不止一轮：
 *
 * 专注（锁一个分组）→ 到点 → 放松（全放开，计划 / 额度 / 睡眠仍生效）→ 到点 → 自动下一轮，
 * 最多 [Prefs.loopRounds] 轮；轮数用完、撞上睡眠时段、或用户点「结束循环」就收尾。
 *
 * 循环状态全部落盘在 Prefs，进程被系统回收后打开 App 能接着原来那一轮继续。
 * 只由用户在前台点「开始专注」拉起，不做后台自启，以避开 Android 15+ 的限制。
 */
class FocusSessionService : Service() {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate +
            CoroutineExceptionHandler { _, e -> Log.e(TAG, "协程异常", e) }
    )
    private var ticker: Job? = null

    /** 阶段推进只许一个线程进来，避免两个入口同时推进导致「轮次加了但没有会话」。 */
    private val gate = Mutex()

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "onStartCommand action=${intent?.action} startId=$startId")
        when (intent?.action) {
            ACTION_START -> {
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 25)
                val hard = intent.getBooleanExtra(EXTRA_HARD, false)
                val groupId = intent.getLongExtra(EXTRA_GROUP, Prefs.ALL_GROUPS)
                val breakMinutes = intent.getIntExtra(EXTRA_BREAK, 5)
                val rounds = intent.getIntExtra(EXTRA_ROUNDS, DEFAULT_ROUNDS)
                startForeground(NOTIFICATION_ID, buildNotification(endsAt = null, isBreak = false))
                scope.launch {
                    gate.withLock { beginLoop(minutes, hard, groupId, breakMinutes, rounds) }
                }
            }

            ACTION_RESUME -> {
                // 先占住前台通知，避免 startForegroundService 超时被系统判为 ANR
                startForeground(NOTIFICATION_ID, buildNotification(endsAt = null, isBreak = false))
                scope.launch { gate.withLock { resume() } }
            }

            ACTION_SKIP_BREAK -> scope.launch { gate.withLock { skipBreak() } }

            ACTION_END_LOOP -> scope.launch { gate.withLock { endLoop(notify = true) } }

            ACTION_STOP -> scope.launch { gate.withLock { endLoop(notify = false) } }

            else -> Unit
        }
        return START_NOT_STICKY
    }

    // ---------- 启动 / 恢复 ----------

    private suspend fun beginLoop(
        minutes: Int,
        hard: Boolean,
        groupId: Long,
        breakMinutes: Int,
        rounds: Int
    ) {
        // 上一段没收尾（进程被杀、换手机时间）就按提前结束记掉，别留一条「永远在专注」
        val leftover = Graph.guardRepository.activeSession()
        if (leftover != null) Graph.guardRepository.finishSession(leftover.id, early = true)

        Prefs.loopActive = true
        Prefs.loopRound = 1
        Prefs.loopRounds = rounds.coerceAtLeast(1)
        Prefs.loopMinutes = minutes
        Prefs.loopBreakMinutes = breakMinutes
        Prefs.loopHardMode = hard
        Prefs.loopGroupId = groupId
        Prefs.focusMinutes = minutes
        Prefs.focusGroupId = groupId
        Prefs.focusBreakMinutes = breakMinutes
        GuardState.setLoop(true, 1, Prefs.loopRounds)
        startFocusRound()
    }

    /**
     * App 回到前台时调用：把倒计时和前台服务接回来。
     * 如果到点的这段在应用被杀期间已经过完，就按流程接着往下走（放松 / 下一轮 / 收尾）。
     */
    private suspend fun resume() {
        val row = Graph.guardRepository.activeSession()
        Log.i(TAG, "resume row=${row?.id}/${row?.phase} loopActive=${Prefs.loopActive} round=${Prefs.loopRound}")
        if (row == null) {
            GuardState.setSession(null)
            if (!Prefs.loopActive) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            } else {
                // 循环还在但会话丢了：从下一轮开始
                nextRound()
            }
            return
        }
        val active = row.toActive()
        GuardState.setSession(active)
        GuardState.setLoop(
            Prefs.loopActive,
            Prefs.loopRound,
            Prefs.loopRounds
        )
        startForeground(NOTIFICATION_ID, buildNotification(endsAt = active.endsAt, isBreak = active.isBreak))
        // 心跳会自己发现「已经过点」，该放松就放松、该进下一轮就进下一轮
        startTicker()
    }

    // ---------- 阶段推进 ----------

    private suspend fun startFocusRound() {
        val gid = Prefs.loopGroupId.takeIf { it != Prefs.ALL_GROUPS }
        val row = Graph.guardRepository.startSession(
            minutes = Prefs.loopMinutes,
            hardMode = Prefs.loopHardMode,
            groupId = gid,
            phase = FocusSession.PHASE_FOCUS
        )
        val active = row.toActive()
        GuardState.setSession(active)
        GuardState.setLoop(true, Prefs.loopRound, Prefs.loopRounds)
        Log.i(TAG, "startFocusRound row=${row.id} round=${Prefs.loopRound} endsIn=${(active.endsAt - System.currentTimeMillis()) / 1000}s")
        startForeground(NOTIFICATION_ID, buildNotification(endsAt = active.endsAt, isBreak = false))
        startTicker()
    }

    private suspend fun startBreak() {
        val gid = Prefs.loopGroupId.takeIf { it != Prefs.ALL_GROUPS }
        val row = Graph.guardRepository.startSession(
            minutes = Prefs.loopBreakMinutes,
            hardMode = false,
            groupId = gid,
            phase = FocusSession.PHASE_BREAK
        )
        val active = row.toActive()
        GuardState.setSession(active)
        Log.i(TAG, "startBreak row=${row.id} endsIn=${(active.endsAt - System.currentTimeMillis()) / 1000}s")
        startForeground(NOTIFICATION_ID, buildNotification(endsAt = active.endsAt, isBreak = true))
        startTicker()
    }

    private suspend fun nextRound() {
        val next = Prefs.loopRound + 1
        Log.i(TAG, "nextRound next=$next rounds=${Prefs.loopRounds}")
        if (!Prefs.loopActive || next > Prefs.loopRounds) {
            finishLoop(reason = "今天的循环到这儿了")
            return
        }
        Prefs.loopRound = next
        GuardState.setLoop(true, next, Prefs.loopRounds)
        startFocusRound()
    }

    /** 计时到点后的分岔：专注走完给放松（或不给），放松走完进下一轮。 */
    private suspend fun onPhaseEnd() {
        val active = GuardState.session.value
            ?: Graph.guardRepository.activeSession()?.toActive()
        Log.i(TAG, "onPhaseEnd row=${active?.id}/${active?.phase} loopActive=${Prefs.loopActive} round=${Prefs.loopRound}")
        if (active != null) {
            Graph.guardRepository.finishSession(active.id, early = false)
        }
        GuardState.setSession(null)

        val wasBreak = active?.isBreak == true
        if (!wasBreak && active != null) {
            notifyDone("专注完成 · ${active.plannedMinutes} 分钟")
        }

        if (!Prefs.loopActive) {
            finishLoop(reason = null)
            return
        }
        if (GuardState.inSleepWindow()) {
            finishLoop(reason = "到睡眠时段了，循环结束")
            return
        }
        if (wasBreak) {
            nextRound()
            return
        }
        // 一轮专注正常结束：还有轮次就给放松，否则收尾
        if (Prefs.loopRound >= Prefs.loopRounds) {
            finishLoop(reason = "已完成 ${Prefs.loopRounds} 轮，循环结束")
            return
        }
        if (Prefs.loopBreakMinutes > 0) {
            startBreak()
        } else {
            nextRound()
        }
    }

    /** 放松中用户主动「跳过」：直接进下一轮，不记提前结束。 */
    private suspend fun skipBreak() {
        Log.i(TAG, "skipBreak")
        val active = GuardState.session.value
        if (active == null || !active.isBreak) return
        Graph.guardRepository.finishSession(active.id, early = false)
        GuardState.setSession(null)
        nextRound()
    }

    /** 用户点「结束循环」或系统叫停：当前这段按实际情况收尾。 */
    private suspend fun endLoop(notify: Boolean) {
        Log.i(TAG, "endLoop notify=$notify")
        val active = GuardState.session.value
            ?: Graph.guardRepository.activeSession()?.toActive()
        if (active != null) {
            Graph.guardRepository.finishSession(active.id, early = !active.isBreak)
            if (notify && !active.isBreak) {
                notifyDone("专注提前结束 · 这次 ${active.elapsedMinutes()} 分钟")
            }
        }
        GuardState.setSession(null)
        GuardState.setLoop(false, 1, Prefs.loopRounds)
        Prefs.loopActive = false
        stopTicker()
        
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun finishLoop(reason: String?) {
        Log.i(TAG, "finishLoop reason=$reason")
        GuardState.setSession(null)
        GuardState.setLoop(false, 1, Prefs.loopRounds)
        Prefs.loopActive = false
        stopTicker()
        
        if (reason != null) notifyDone(reason)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * 心跳。每秒看一眼数据库里的当前会话，**以数据库为准**推进阶段：
     * 会话被收尾了、或者到点了，就往下走。这样即使某次协程被取消、进程被杀后重建，
     * 循环也能自己接回来，不会卡在「轮次加了却没会话」。
     */
    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (true) {
                delay(1_000)
                val row = runCatching { Graph.guardRepository.activeSession() }.getOrNull()
                if (row == null) {
                    if (!Prefs.loopActive) return@launch
                    // 循环还在但没有会话（上一次推进被打断）：补一轮
                    gate.withLock {
                        if (Graph.guardRepository.activeSession() == null) {
                            Log.i(TAG, "ticker: 没有会话但循环还在，补一轮")
                            nextRound()
                        }
                    }
                    continue
                }
                val active = row.toActive()
                if (GuardState.session.value?.id != active.id) GuardState.setSession(active)
                if (System.currentTimeMillis() >= active.endsAt) {
                    gate.withLock { onPhaseEnd() }
                }
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    // ---------- 通知 ----------

    private fun buildNotification(endsAt: Long?, isBreak: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val round = "第 ${Prefs.loopRound}/${Prefs.loopRounds} 轮"
        val groupName = Prefs.loopGroupId
            .takeIf { it != Prefs.ALL_GROUPS }
            ?.let { GuardState.groupLabel(it) }
        val title = if (isBreak) {
            "放松中 · $round"
        } else {
            "专注中 · $round" + (groupName?.let { " · $it" } ?: "") +
                if (Prefs.loopHardMode) " · 硬模式" else ""
        }
        val text = if (isBreak) {
            "这段时间什么都能用。放松结束会自动接下一轮。"
        } else {
            "受管应用正被拦住。点开静界可长按 3 秒结束。"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(endsAt != null)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (endsAt != null) {
            builder.setWhen(endsAt)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        }

        if (isBreak) {
            val skip = PendingIntent.getService(
                this,
                2,
                Intent(this, FocusSessionService::class.java).setAction(ACTION_SKIP_BREAK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, "跳过放松", skip)
        }
        val end = PendingIntent.getService(
            this,
            1,
            Intent(this, FocusSessionService::class.java).setAction(ACTION_END_LOOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        builder.addAction(0, "结束循环", end)
        return builder.build()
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
        stopTicker()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "focus_session"
        private const val TAG = "FocusGuard/Session"
        private const val NOTIFICATION_ID = 1001
        private const val DONE_NOTIFICATION_ID = 1002
        private const val DEFAULT_ROUNDS = 4

        const val ACTION_START = "com.yinzijun.focusguard.action.START"
        const val ACTION_STOP = "com.yinzijun.focusguard.action.STOP"
        const val ACTION_RESUME = "com.yinzijun.focusguard.action.RESUME"
        const val ACTION_SKIP_BREAK = "com.yinzijun.focusguard.action.SKIP_BREAK"
        const val ACTION_END_LOOP = "com.yinzijun.focusguard.action.END_LOOP"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_HARD = "hard"
        const val EXTRA_GROUP = "group_id"
        const val EXTRA_BREAK = "break_minutes"
        const val EXTRA_ROUNDS = "rounds"

        /** 开始一段新循环：专注 minutes 分钟锁 groupId，之后 relax 分钟放松，最多 rounds 轮。 */
        fun start(
            context: Context,
            minutes: Int,
            hardMode: Boolean,
            groupId: Long = Prefs.ALL_GROUPS,
            breakMinutes: Int = 5,
            rounds: Int = DEFAULT_ROUNDS
        ) {
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MINUTES, minutes)
                putExtra(EXTRA_HARD, hardMode)
                putExtra(EXTRA_GROUP, groupId)
                putExtra(EXTRA_BREAK, breakMinutes)
                putExtra(EXTRA_ROUNDS, rounds)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        /** 进程被回收后把倒计时接回来（只在 App 前台时调用）。 */
        fun resume(context: Context) {
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_RESUME
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, FocusSessionService::class.java).apply { action = ACTION_END_LOOP }
            )
        }

        /** 结束整个循环，当前这段按提前结束收尾。 */
        fun endLoop(context: Context) = stop(context)

        /** 放松阶段提前跳到下一轮。 */
        fun skipBreak(context: Context) {
            context.startService(
                Intent(context, FocusSessionService::class.java).apply {
                    action = ACTION_SKIP_BREAK
                }
            )
        }
    }
}