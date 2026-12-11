package com.yinzijun.focusguard.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.data.entity.DeviceStat
import com.yinzijun.focusguard.core.sync.SyncConfig
import com.yinzijun.focusguard.core.sync.SyncState
import com.yinzijun.focusguard.core.util.TimeUtil
import kotlinx.coroutines.launch

/**
 * 多设备同步。设计上有两条硬规矩：
 * 1. 不登录就等同于纯本地版，一个字节都不往外发；
 * 2. 只共享「记录」，不同步规则、也不合并额度——两台设备各自的额度仍然独立计算。
 */
@Composable
fun SyncCard() {
    val manager = Graph.syncManager
    val signedIn by manager.signedIn.collectAsState()
    val running by manager.running.collectAsState()
    val last by manager.last.collectAsState()
    val scope = rememberCoroutineScope()

    var showLogin by remember { mutableStateOf(false) }
    var deviceName by remember { mutableStateOf(SyncState.deviceName) }
    var stats by remember { mutableStateOf<List<DeviceStat>>(emptyList()) }

    // 每次同步结果变化就重算今天的设备对比
    LaunchedEffect(signedIn, last.at) {
        if (!signedIn) {
            stats = emptyList()
            return@LaunchedEffect
        }
        val from = TimeUtil.dayStart()
        val to = TimeUtil.dayEnd()
        stats = runCatching { Graph.remoteEventDao.deviceStats(from, to) }.getOrDefault(emptyList())
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "多设备同步", style = MaterialTheme.typography.titleMedium)

            if (!SyncConfig.available) {
                Text(
                    text = "这一版没有配置云端地址，同步功能是关的。在 local.properties 里填上 " +
                        "SUPABASE_URL 与 SUPABASE_ANON_KEY 再编译一次就出现。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
                return@Column
            }

            Text(
                text = if (signedIn) "已登录 · 两台设备共用同一条记录线"
                else "手机上专注、平板上刷视频，各自记各的，谁也看不见另一边。登录后这些记录合并到一处。",
                style = MaterialTheme.typography.bodySmall,
                color = if (signedIn) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            if (!signedIn) {
                Text(
                    text = "只上传：包名、时间、动作、时长。不上传屏幕内容、不上传你写的提示词、不上传密码。" +
                        "规则与额度各设备独立，互不影响。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Button(
                    onClick = { showLogin = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Text("登录 / 注册")
                }
                return@Column
            }

            Text(
                text = "账号：${SyncState.email}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp)
            )

            if (stats.isNotEmpty()) {
                Text(
                    text = "今天各设备",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
                stats.forEach { d ->
                    Text(
                        text = "${d.deviceName}：专注 ${d.focusMinutes} 分钟 · 拦截 ${d.blocked} 次 · 放行 ${d.passed} 次",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Text(
                text = if (last.error != null) "上次同步失败：${last.error}"
                else if (SyncState.lastSyncAt == 0L) "还没同步过"
                else "上次同步：${TimeUtil.formatClock(SyncState.lastSyncAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (last.error != null) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp)
            )

            OutlinedTextField(
                value = deviceName,
                onValueChange = {
                    deviceName = it
                    SyncState.deviceName = it
                },
                label = { Text("这台设备叫什么") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Button(
                    onClick = { scope.launch { manager.syncNow() } },
                    enabled = !running
                ) {
                    Text(if (running) "同步中…" else "立即同步")
                }
                TextButton(
                    onClick = {
                        manager.signOut()
                        stats = emptyList()
                    }
                ) {
                    Text("退出登录")
                }
            }

            Text(
                text = "退出登录后本机记录一条不删，只是不再上传；另一台设备的记录也会从这台清掉。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    if (showLogin) {
        SyncLoginDialog(
            onDismiss = { showLogin = false },
            onDone = { showLogin = false }
        )
    }
}

@Composable
private fun SyncLoginDialog(onDismiss: () -> Unit, onDone: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val manager = Graph.syncManager

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("登录静界账号") },
        text = {
            Column {
                Text(
                    text = "两台设备用同一个邮箱登录，记录就合到一起了。第一次用得先注册。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("邮箱") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码（至少 6 位）") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                if (info != null) {
                    Text(
                        text = info!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        info = null
                        val e = email.trim()
                        val r = runCatching { manager.signIn(e, password) }
                        busy = false
                        if (r.isSuccess) {
                            Graph.syncManager.syncSoon()
                            onDone()
                        } else {
                            val ex = r.exceptionOrNull()
                            android.util.Log.w("FocusGuard/Sync", "登录失败", ex)
                            error = ex?.message?.takeIf { it.isNotBlank() }
                                ?: "登录失败：${ex?.javaClass?.simpleName ?: "未知错误"}"
                        }
                    }
                }
            ) { Text(if (busy) "…" else "登录") }
        },
        dismissButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        info = null
                        val e = email.trim()
                        val r = runCatching { manager.signUp(e, password) }
                        busy = false
                        when {
                            r.isFailure -> {
                                val ex = r.exceptionOrNull()
                                android.util.Log.w("FocusGuard/Sync", "注册失败", ex)
                                error = ex?.message?.takeIf { it.isNotBlank() }
                                    ?: "注册失败：${ex?.javaClass?.simpleName ?: "未知错误"}"
                            }
                            r.getOrNull() == true -> {
                                Graph.syncManager.syncSoon()
                                onDone()
                            }
                            else -> info = "注册好了，去邮箱点一下验证链接，回来再登录。"
                        }
                    }
                }
            ) { Text("注册") }
        }
    )
}