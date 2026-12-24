package com.yinzijun.focusguard.ui.settings

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.security.AppLock
import com.yinzijun.focusguard.core.security.FocusAdminReceiver
import com.yinzijun.focusguard.core.security.Passcode
import com.yinzijun.focusguard.ui.common.PasscodeDialog

@Composable
fun SettingsScreen(onReplayOnboarding: () -> Unit) {
    val context = LocalContext.current
    val guardEnabled by GuardState.enabled.collectAsState()
    var askOff by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(text = "设置", style = MaterialTheme.typography.headlineMedium)

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "自律模式", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (guardEnabled) "监控中" else "已关闭，不拦任何应用",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    Switch(
                        checked = guardEnabled,
                        onCheckedChange = { on ->
                            if (!on && Prefs.hasPasscode) {
                                askOff = true
                            } else {
                                GuardState.setEnabled(context, on)
                                if (!on && GuardState.session.value != null) {
                                    com.yinzijun.focusguard.service.FocusSessionService.stop(context)
                                }
                            }
                        }
                    )
                }
                Text(
                    text = "系统设置会被 ROM 重置，换机或系统更新后请重新跑一遍权限向导。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
                OutlinedButton(
                    onClick = onReplayOnboarding,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Text("重新运行权限向导")
                }
            }
        }

        BlockTextCard()

        LockCard()

        FrictionCard()

        SyncCard()

        AntiUninstallCard()

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "隐私", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "默认一切都在本机：不登录的话，分组、专注记录、拦截记录全部存在本机数据库里，" +
                        "一个字节都不往外发。" +
                        "只有你自己在「多设备同步」里登录之后，才会把「包名、时间、动作、时长」这四样上传到你自己账号的云端，" +
                        "用来在两台设备之间合并统计；规则、额度、提示词、密码都不同步。" +
                        "无障碍服务只读取前台应用的包名，不读取屏幕内容，也不监听输入。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "关于", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "静界 ${com.yinzijun.focusguard.BuildConfig.VERSION_NAME}（分组专注 + 放松循环 + 小组件 + 快捷方式 + 摩擦三选一 + 周报 + 多设备同步）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(
                    text = "com.yinzijun.focusguard · minSdk 33 · targetSdk 36",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        if (askOff) {
            PasscodeDialog(
                title = "关掉自律模式？",
                message = "关掉之后整条拦截链路都停：分组、计划、额度、睡眠一起暂停。",
                confirmText = "关掉",
                onDismiss = { askOff = false },
                onConfirmed = {
                    askOff = false
                    GuardState.setEnabled(context, false)
                    if (GuardState.session.value != null) {
                        com.yinzijun.focusguard.service.FocusSessionService.stop(context)
                    }
                }
            )
        }
    }
}

/**
 * 应用锁：设了密码之后，启动应用、或退到后台超过一分钟再回来都要输密码。
 * 顺带把「关自律模式」也一起看住——不然这个总开关就是最大的后门。
 */
@Composable
private fun LockCard() {
    var hasPass by remember { mutableStateOf(Prefs.hasPasscode) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    var oldInput by remember { mutableStateOf("") }
    var newInput by remember { mutableStateOf("") }
    var confirmInput by remember { mutableStateOf("") }

    fun resetFields() {
        oldInput = ""
        newInput = ""
        confirmInput = ""
        error = ""
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "应用锁", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (hasPass) {
                            "已开启 · 启动与回到前台都要密码"
                        } else {
                            "未设置 · 谁拿到手机都能直接改规则"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasPass) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
            Text(
                text = "密码用 PBKDF2 加盐存在本机，明文不落盘。忘记密码没有后门：只能重装静界。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp)
            )
            Row(modifier = Modifier.padding(top = 12.dp)) {
                OutlinedButton(
                    onClick = {
                        resetFields()
                        dialog = if (hasPass) "change" else "set"
                    }
                ) {
                    Text(if (hasPass) "修改密码" else "设置密码")
                }
                if (hasPass) {
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            resetFields()
                            dialog = "clear"
                        }
                    ) { Text("关闭应用锁") }
                }
            }
        }
    }

    dialog?.let { mode ->
        AlertDialog(
            onDismissRequest = {
                dialog = null
                resetFields()
            },
            title = {
                Text(
                    when (mode) {
                        "set" -> "设置密码"
                        "change" -> "修改密码"
                        else -> "关闭应用锁"
                    }
                )
            },
            text = {
                Column {
                    if (mode != "set") {
                        OutlinedTextField(
                            value = oldInput,
                            onValueChange = { oldInput = it.take(24); error = "" },
                            label = { Text("当前密码") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    if (mode != "clear") {
                        OutlinedTextField(
                            value = newInput,
                            onValueChange = { newInput = it.take(24); error = "" },
                            label = { Text(if (mode == "set") "密码（4–24 位）" else "新密码") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = confirmInput,
                            onValueChange = { confirmInput = it.take(24); error = "" },
                            label = { Text("再输一次") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (error.isNotEmpty()) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val authed = mode == "set" ||
                        Passcode.verify(oldInput, Prefs.passcode)
                    if (!authed) {
                        error = "当前密码不对。"
                        return@TextButton
                    }
                    if (mode == "clear") {
                        AppLock.clearPasscode()
                        hasPass = false
                        dialog = null
                        resetFields()
                        return@TextButton
                    }
                    when {
                        !Passcode.isValid(newInput) -> error = "密码长度要在 4–24 位之间。"
                        newInput != confirmInput -> error = "两次输入不一致。"
                        else -> {
                            AppLock.setPasscode(newInput)
                            hasPass = true
                            dialog = null
                            resetFields()
                        }
                    }
                }) {
                    Text(if (mode == "clear") "关闭" else "保存")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    dialog = null
                    resetFields()
                }) { Text("取消") }
            }
        )
    }
}

/** 放行摩擦的开关与三选一（抄句子 / 解数学题 / 写理由）。默认开着——这功能的意义就是别让它太顺。 */
@Composable
private fun FrictionCard() {
    var gate by remember { mutableStateOf(Prefs.passGate) }
    var sentence by remember { mutableStateOf(Prefs.passSentence) }
    var mode by remember { mutableStateOf(Prefs.passFrictionMode) }

    fun pick(value: String) {
        mode = value
        Prefs.passFrictionMode = value
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "放行摩擦", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "点「这次是正事」之后要先等 10 秒，再完成下面选中的那一关才放行。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                Switch(
                    checked = gate,
                    onCheckedChange = {
                        gate = it
                        Prefs.passGate = it
                    }
                )
            }

            Text(
                text = "等待 10 秒之后的摩擦方式（三选一）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp)
            )
            FrictionOption(
                title = "抄一遍长句",
                desc = "把下面这句话一字不差抄一遍",
                selected = mode == Prefs.FRICTION_SENTENCE,
                onClick = { pick(Prefs.FRICTION_SENTENCE) }
            )
            FrictionOption(
                title = "解一道数学题",
                desc = "两位数乘两位数再加 / 减一个数，答错换一道新题",
                selected = mode == Prefs.FRICTION_MATH,
                onClick = { pick(Prefs.FRICTION_MATH) }
            )
            FrictionOption(
                title = "写一句理由",
                desc = "至少 10 个字，写下的理由会跟着放行记录存下来",
                selected = mode == Prefs.FRICTION_REASON,
                onClick = { pick(Prefs.FRICTION_REASON) }
            )

            when (mode) {
                Prefs.FRICTION_SENTENCE -> {
                    OutlinedTextField(
                        value = sentence,
                        onValueChange = { sentence = it; Prefs.passSentence = it },
                        label = { Text("要抄的那句话") },
                        placeholder = { Text(Prefs.PASS_SENTENCE) },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                    Text(
                        text = "留空就用默认那句。抄写不区分多余空格，但要一字不差。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Prefs.FRICTION_MATH -> {
                    Text(
                        text = "例：17 × 23 + 45 = ?  答错会换一道新题重来，不扣这一轮的放行次数。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                else -> {
                    Text(
                        text = "放行时写的理由会和这条放行记录一起存在本机，看板的时间轴里能看到当时写了什么。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }

            Text(
                text = "硬模式与额度用完的页面本来就没有放行按钮，不受这个开关影响。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

@Composable
private fun FrictionOption(
    title: String,
    desc: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = desc,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 防卸载：设备管理员只是加一道系统确认，不授予/不夺取任何数据权限。 */
@Composable
private fun AntiUninstallCard() {
    val context = LocalContext.current
    var active by remember { mutableStateOf(isAdminActive(context)) }

    // 激活是在系统页面完成的，回来时要重新问一次系统，不能靠 remember 的旧值
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                active = isAdminActive(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "防卸载", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (active) {
                            "已开启 · 卸载前必须先停用「静界 · 防卸载」"
                        } else {
                            "未开启 · 现在可以在设置里直接卸载"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
            Text(
                text = "Android 不允许普通应用真正阻止卸载，这里做的是加一道摩擦：" +
                    "停用设备管理员时会弹系统确认，并且有一条提醒。它不碰你的数据，也不申请锁屏以外的策略。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp)
            )
            Row(modifier = Modifier.padding(top = 12.dp)) {
                if (active) {
                    OutlinedButton(onClick = {
                        val dpm = context.getSystemService(DevicePolicyManager::class.java)
                        val cn = ComponentName(context, FocusAdminReceiver::class.java)
                        dpm?.removeActiveAdmin(cn)
                        active = false
                    }) { Text("停用防卸载") }
                } else {
                    Button(onClick = { requestAdmin(context) }) { Text("开启防卸载") }
                }
            }
        }
    }
}

private fun isAdminActive(context: Context): Boolean {
    val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return false
    return dpm.isAdminActive(ComponentName(context, FocusAdminReceiver::class.java))
}

private fun requestAdmin(context: Context) {
    val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(
            DevicePolicyManager.EXTRA_DEVICE_ADMIN,
            ComponentName(context, FocusAdminReceiver::class.java)
        )
        .putExtra(
            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
            "开启后，卸载静界之前必须先停用它。静界只声明锁屏策略，不碰任何数据。"
        )
    context.startActivity(intent)
}

/**
 * 拦截页文案自定义。留空等于用默认那两句，改坏了点「恢复默认」就能回去。
 */
@Composable
private fun BlockTextCard() {
    var title by remember { mutableStateOf(Prefs.blockTitle) }
    var sleepTitle by remember { mutableStateOf(Prefs.sleepTitle) }
    var quota by remember { mutableStateOf(Prefs.quotaText) }
    var saved by remember { mutableStateOf(false) }
    val dirty = title != Prefs.blockTitle ||
        sleepTitle != Prefs.sleepTitle ||
        quota != Prefs.quotaText

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "拦截页文案", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "专注、睡眠、额度用完这三张拦截页说什么，你说了算。留空则用默认。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(20)
                    saved = false
                },
                label = { Text("专注拦截主标题") },
                placeholder = { Text(Prefs.DEFAULT_BLOCK_TITLE) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )

            OutlinedTextField(
                value = sleepTitle,
                onValueChange = {
                    sleepTitle = it.take(20)
                    saved = false
                },
                label = { Text("睡眠拦截主标题") },
                placeholder = { Text(Prefs.DEFAULT_SLEEP_TITLE) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            )

            OutlinedTextField(
                value = quota,
                onValueChange = {
                    quota = it.take(40)
                    saved = false
                },
                label = { Text("额度用完的提示词") },
                placeholder = { Text(Prefs.DEFAULT_QUOTA_TEXT) },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        Prefs.blockTitle = title.trim()
                        Prefs.sleepTitle = sleepTitle.trim()
                        Prefs.quotaText = quota.trim()
                        title = Prefs.blockTitle
                        sleepTitle = Prefs.sleepTitle
                        quota = Prefs.quotaText
                        saved = true
                    },
                    enabled = dirty
                ) {
                    Text(if (saved) "已保存" else "保存")
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        Prefs.blockTitle = ""
                        Prefs.sleepTitle = ""
                        Prefs.quotaText = ""
                        title = ""
                        sleepTitle = ""
                        quota = ""
                        saved = false
                    }
                ) {
                    Text("恢复默认")
                }
            }

            Text(
                text = "预览（专注）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.background)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 22.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title.ifBlank { Prefs.DEFAULT_BLOCK_TITLE },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = quota.ifBlank { Prefs.DEFAULT_QUOTA_TEXT },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "关掉应用",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = "预览（睡眠）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.background)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 22.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = sleepTitle.ifBlank { Prefs.DEFAULT_SLEEP_TITLE },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "睡眠屏蔽 23:30 – 07:00",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}