package com.yinzijun.focusguard.core.sync

import com.yinzijun.focusguard.core.data.EventDao
import com.yinzijun.focusguard.core.data.RemoteEventDao
import com.yinzijun.focusguard.core.data.SessionDao
import com.yinzijun.focusguard.core.data.entity.RemoteEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 一次同步的结果，设置页直接显示。 */
data class SyncReport(
    val uploaded: Int = 0,
    val downloaded: Int = 0,
    val at: Long = System.currentTimeMillis(),
    val error: String? = null
)

/**
 * 多设备同步（第一阶段：只共享记录）。
 *
 * 原则：本地永远是权威。网断了、token 过期了、服务器挂了，拦截照旧按本地数据判，
 * 只是这几条记录晚点再传。所有网络错误都收敛成一句话，不抛给调用方。
 */
class SyncManager(
    private val eventDao: EventDao,
    private val sessionDao: SessionDao,
    private val remoteDao: RemoteEventDao
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Mutex()

    private val _state = MutableStateFlow(false)
    /** 是否已登录（设置页用）。 */
    val signedIn: StateFlow<Boolean> = _state.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _last = MutableStateFlow(SyncReport())
    val last: StateFlow<SyncReport> = _last.asStateFlow()

    private var loopStarted = false

    private val client: SupabaseClient?
        get() = if (SyncConfig.available) SupabaseClient(SyncConfig.url, SyncConfig.anonKey) else null

    fun refreshSignedIn() {
        _state.value = SyncState.signedIn
    }

    // ---------- 账号 ----------

    /** 注册。true = 直接登录成功；false = 需要先去邮箱点确认。 */
    suspend fun signUp(email: String, password: String): Boolean = withContext(Dispatchers.IO) {
        val c = client ?: throw SyncException("还没配置云端地址（local.properties 里的 SUPABASE_URL）")
        val session = c.signUp(email, password)
            ?: return@withContext false
        SyncState.saveSession(session)
        _state.value = true
        true
    }

    suspend fun signIn(email: String, password: String) = withContext(Dispatchers.IO) {
        val c = client ?: throw SyncException("还没配置云端地址（local.properties 里的 SUPABASE_URL）")
        SyncState.saveSession(c.signIn(email, password))
        _state.value = true
    }

    fun signOut() {
        SyncState.clear()
        _state.value = false
        _last.value = SyncReport()
        scope.launch { runCatching { remoteDao.clear() } }
    }

    /** 有效 token：快过期就先刷一次。失败就是失败，调用方决定怎么提示。 */
    private fun validToken(c: SupabaseClient): String {
        val now = System.currentTimeMillis()
        if (SyncState.accessToken.isNotEmpty() && now < SyncState.expiresAt) return SyncState.accessToken
        val refresh = SyncState.refreshToken
        if (refresh.isEmpty()) throw SyncException("登录已过期，请重新登录")
        val session = c.refresh(refresh)
        SyncState.saveSession(session)
        return session.accessToken
    }

    // ---------- 同步 ----------

    suspend fun syncNow(): SyncReport = withContext(Dispatchers.IO) {
        gate.withLock {
            val c = client
            if (c == null) {
                SyncReport(error = "云端未配置")
            } else if (!SyncState.signedIn) {
                SyncReport(error = "还没登录")
            } else {
                _running.value = true
                try {
                    val token = validToken(c)
                    val uploaded = pushPending(c, token)
                    val downloaded = pullRemote(c, token)
                    val report = SyncReport(uploaded = uploaded, downloaded = downloaded)
                    SyncState.lastSyncAt = report.at
                    _last.value = report
                    report
                } catch (e: Exception) {
                    val report = SyncReport(error = e.message ?: "同步失败")
                    _last.value = report
                    report
                } finally {
                    _running.value = false
                }
            }
        }
    }

    private suspend fun pushPending(c: SupabaseClient, token: String): Int {
        val deviceId = SyncState.deviceId
        val deviceName = SyncState.deviceName
        val userId = SyncState.userId

        val events = eventDao.pendingSync()
        if (events.isNotEmpty()) {
            c.push(
                token,
                events.map {
                    SyncRow(
                        clientId = "$deviceId:e${it.id}",
                        userId = userId,
                        deviceId = deviceId,
                        deviceName = deviceName,
                        kind = it.action,
                        packageName = it.packageName,
                        label = it.label,
                        atMs = it.at,
                        minutes = it.passMinutes
                    )
                }
            )
            eventDao.markSynced(events.map { it.id })
        }

        val sessions = sessionDao.pendingSync()
        if (sessions.isNotEmpty()) {
            c.push(
                token,
                sessions.mapNotNull { s ->
                    val end = s.endedAt ?: return@mapNotNull null
                    val isBreak = s.phase == com.yinzijun.focusguard.core.data.entity.FocusSession.PHASE_BREAK
                    SyncRow(
                        clientId = "$deviceId:f${s.id}",
                        userId = userId,
                        deviceId = deviceId,
                        deviceName = deviceName,
                        kind = if (isBreak) "RELAX" else "FOCUS",
                        packageName = "",
                        label = if (isBreak) "放松" else "专注",
                        atMs = s.startedAt,
                        minutes = (((end - s.startedAt) / 60_000L).toInt()).coerceAtLeast(0)
                    )
                }
            )
            sessionDao.markSynced(sessions.map { it.id })
        }
        return events.size + sessions.size
    }

    private suspend fun pullRemote(c: SupabaseClient, token: String): Int {
        val since = System.currentTimeMillis() - RETENTION_MS
        val rows = c.pull(token, since)
        val mine = SyncState.deviceId
        val fresh = rows.filter { it.deviceId != mine && it.clientId.isNotEmpty() }
        if (fresh.isNotEmpty()) {
            remoteDao.insertAll(
                fresh.map {
                    RemoteEvent(
                        clientId = it.clientId,
                        deviceId = it.deviceId,
                        deviceName = it.deviceName.ifBlank { "另一台设备" },
                        kind = it.kind,
                        packageName = it.packageName,
                        label = it.label,
                        at = it.atMs,
                        minutes = it.minutes
                    )
                }
            )
        }
        remoteDao.prune(since)
        return fresh.size
    }

    /** 进程在时就每 15 分钟同步一次；打开看板或设置页时还会再手动打一次。 */
    fun startPeriodic() {
        if (loopStarted) return
        loopStarted = true
        scope.launch {
            delay(5_000)
            while (true) {
                runCatching { syncNow() }
                delay(PERIOD_MS)
            }
        }
    }

    /** 登录后立刻把本地存量推一次，不用等下一个 15 分钟。 */
    fun syncSoon() {
        scope.launch { runCatching { syncNow() } }
    }

    private companion object {
        const val PERIOD_MS = 15 * 60 * 1000L
        const val RETENTION_MS = 90L * 24 * 60 * 60 * 1000
    }
}