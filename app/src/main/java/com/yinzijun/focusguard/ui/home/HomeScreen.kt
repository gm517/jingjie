package com.yinzijun.focusguard.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.permission.OemPermissions
import com.yinzijun.focusguard.core.permission.PermissionChecker
import com.yinzijun.focusguard.core.permission.PermissionKind
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.util.TimeUtil
import com.yinzijun.focusguard.service.FocusSessionService
import com.yinzijun.focusguard.ui.common.PasscodeDialog
import com.yinzijun.focusguard.ui.common.PermissionRow
import com.yinzijun.focusguard.ui.common.rememberPermissionAction
import com.yinzijun.focusguard.widget.Shortcuts
import kotlinx.coroutines.delay

private val DURATIONS = listOf(15, 25, 45, 60)
private val BREAKS = listOf(5, 10, 15)

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repo = remember { Graph.guardRepository }

    var status by remember { mutableStateOf(PermissionChecker.snapshot(context)) }
    var minutes by rememberSaveable { mutableIntStateOf(Prefs.focusMinutes) }
    var breakMinutes by rememberSaveable { mutableIntStateOf(Prefs.focusBreakMinutes) }
    var groupId by rememberSaveable { mutableLongStateOf(Prefs.focusGroupId) }
    var hardMode by rememberSaveable { mutableStateOf(Prefs.hardMode) }
    var receipt by remember { mutableStateOf<Int?>(null) }
    var askPasscodeOff by remember { mutableStateOf(false) }
    val onPermission = rememberPermissionAction()

    val managedCount by remember { Graph.appRepository.observeManagedCount() }
        .collectAsState(initial = 0)
    val session by GuardState.session.collectAsState()
    val loop by GuardState.loop.collectAsState()
    val groups by remember { Graph.groupRepository.observeSummaries() }
        .collectAsState(initial = emptyList())
    val guardEnabled by GuardState.enabled.collectAsState()
    val sleepEnabled by GuardState.sleepEnabled.collectAsState()
    val sleepActive by GuardState.sleepActive.collectAsState()
    val plans by GuardState.plans.collectAsState()

    var blockedToday by remember { mutableIntStateOf(0) }
    var passedToday by remember { mutableIntStateOf(0) }
    var focusMsToday by remember { mutableLongStateOf(0L) }
    var breakMsToday by remember { mutableLongStateOf(0L) }
    var weeklyPassed by remember { mutableIntStateOf(0) }
    var weeklyLateNight by remember { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = PermissionChecker.snapshot(context)
                // 上一次会话还在，或循环还没结束（进程被系统回收过），把前台服务和倒数接回来
                if (GuardState.session.value != null || Prefs.loopActive) {
                    FocusSessionService.resume(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        var ticks = 0
        while (true) {
            now = System.currentTimeMillis()
            GuardState.tickSleepWindow(now)
            focusMsToday = repo.focusMillisToday()
            breakMsToday = repo.breakMillisToday()
            // 权限可能在别的入口被改（系统设置、adb、无障碍被系统回收），首页停留时也要跟上
            if (ticks++ % 2 == 0) status = PermissionChecker.snapshot(context)
            delay(1000)
        }
    }

    LaunchedEffect(Unit) {
        repo.observeBlockedToday().collect { blockedToday = it }
    }
    LaunchedEffect(Unit) {
        repo.observePassedToday().collect { passedToday = it }
    }
    LaunchedEffect(Unit) {
        repo.observeWeeklyPassed().collect { weeklyPassed = it }
    }
    LaunchedEffect(Unit) {
        repo.observeWeeklyLateNightPassed().collect { weeklyLateNight = it }
    }

    // 快捷方式的标签跟着上次选的分组 / 时长 / 硬模式走，改了就刷新
    LaunchedEffect(minutes, breakMinutes, groupId, hardMode, groups.size) {
        Shortcuts.refresh(context)
    }

    val requiredMissing = PermissionKind.entries.filter { it.required && status[it] != true }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(text = "静界", style = MaterialTheme.typography.displaySmall)
                Text(
                    text = "把该消失的时间还给你",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        item {
            val enabled = guardEnabled
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (enabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "自律模式",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (enabled) "已开启 · 拦截正在生效" else "已关闭 · 不监控也不拦截",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (enabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { on ->
                                if (!on && Prefs.hasPasscode) {
                                    askPasscodeOff = true
                                } else {
                                    GuardState.setEnabled(context, on)
                                    if (!on) {
                                        // 关掉监控时把正在跑的会话收尾，避免出现「在专注但没人管」
                                        if (GuardState.session.value != null) {
                                            FocusSessionService.stop(context)
                                        }
                                    }
                                }
                            }
                        )
                    }
                    Text(
                        text = if (enabled) {
                            "关掉它，分组、时段、额度全部暂停，静界只是一个记录本。"
                        } else {
                            "现在打开任何 App 都不会被拦。想重新上锁，把开关拨回来。"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "防护状态", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = when {
                                !guardEnabled -> "已暂停"
                                requiredMissing.isEmpty() -> "可拦截"
                                else -> "不可拦截"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                !guardEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                requiredMissing.isEmpty() -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.error
                            }
                        )
                    }
                    Text(
                        text = when {
                            !guardEnabled -> "自律模式关着，下面这些权限暂时用不上。"
                            requiredMissing.isEmpty() -> "两项关键权限都在，拦截链路已就绪。"
                            else -> "还差 ${requiredMissing.joinToString("、") { it.title }}，" +
                                "缺一项拦截就不会发生。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outline
                    )
                    PermissionKind.entries.forEach { kind ->
                        PermissionRow(
                            kind = kind,
                            granted = status[kind] == true,
                            onOpen = { onPermission(kind) }
                        )
                    }
                    if (OemPermissions.needsBackgroundPopup) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "后台弹出界面（${if (OemPermissions.isVivo) "OriginOS" else "国产系统"}必开）",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "这一项系统不给接口，静界读不到它的状态，只能你自己去开。没开时，" +
                                        "专注中打开受管 App 不会被拦下，也不会报任何错。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            TextButton(onClick = { OemPermissions.openBackgroundPopupSettings(context) }) {
                                Text("去设置")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "今天", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                    ) {
                        StatCell(
                            value = (focusMsToday / 60_000L).toString(),
                            unit = "分钟专注",
                            modifier = Modifier.weight(1f)
                        )
                        StatCell(value = blockedToday.toString(), unit = "次拦截", modifier = Modifier.weight(1f))
                        StatCell(value = passedToday.toString(), unit = "次放行", modifier = Modifier.weight(1f))
                    }
                    if (breakMsToday > 0) {
                        Text(
                            text = "放松 ${breakMsToday / 60_000L} 分钟 · 不计入专注",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                    if (weeklyPassed > 0) {
                        Text(
                            text = "本周放行 $weeklyPassed 次" +
                                if (weeklyLateNight > 0) "，其中 $weeklyLateNight 次在深夜" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "一键专注", style = MaterialTheme.typography.titleMedium)

                    if (session != null) {
                        val active = session!!
                        val isBreak = active.isBreak
                        val remaining = (active.endsAt - now).coerceAtLeast(0L)
                        Text(
                            text = (if (isBreak) "放松中，还剩 " else "还剩 ") +
                                TimeUtil.formatRemaining(remaining),
                            style = MaterialTheme.typography.displaySmall,
                            color = if (isBreak) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        Text(
                            text = if (isBreak) {
                                "第 ${loop.round}/${loop.rounds} 轮 · 这段什么都能用，结束后自动接下一轮"
                            } else {
                                "第 ${loop.round}/${loop.rounds} 轮 · 计划 ${active.plannedMinutes} 分钟" +
                                    (active.groupId?.let { " · ${GuardState.groupLabel(it)}" }
                                        ?: " · 全部受管") +
                                    if (active.hardMode) " · 硬模式" else ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        if (isBreak) {
                            Text(
                                text = "睡眠屏蔽、定时计划、额度仍然生效。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            Button(
                                onClick = { FocusSessionService.skipBreak(context) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp)
                            ) {
                                Text("跳过放松，直接下一轮")
                            }
                            TextButton(
                                onClick = { FocusSessionService.endLoop(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("结束这一轮循环")
                            }
                        } else {
                            LongPressToEnd(
                                modifier = Modifier.padding(top = 18.dp),
                                onComplete = {
                                    val spent = active.elapsedMinutes()
                                    FocusSessionService.endLoop(context)
                                    receipt = spent
                                }
                            )
                        }
                    } else {
                        Text(
                            text = "选一个分组和时长，这轮只锁这个分组；走完给一段放松，然后自动接下一轮。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )

                        Text(
                            text = "专注时长",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 14.dp)
                        )
                        Row(
                            modifier = Modifier.padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DURATIONS.forEach { value ->
                                ChoiceChip(
                                    text = "$value 分",
                                    selected = minutes == value,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        minutes = value
                                        Prefs.focusMinutes = value
                                    }
                                )
                            }
                        }

                        Text(
                            text = "锁定分组",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 14.dp)
                        )
                        Row(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChoiceChip(
                                text = "全部受管",
                                selected = groupId == Prefs.ALL_GROUPS,
                                onClick = {
                                    groupId = Prefs.ALL_GROUPS
                                    Prefs.focusGroupId = groupId
                                }
                            )
                            groups.forEach { summary ->
                                ChoiceChip(
                                    text = summary.group.name,
                                    selected = groupId == summary.group.id,
                                    onClick = {
                                        groupId = summary.group.id
                                        Prefs.focusGroupId = groupId
                                    }
                                )
                            }
                        }
                        if (groups.isEmpty()) {
                            Text(
                                text = "还没有分组。先去「分组」页把要管的 App 收进来。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }

                        Text(
                            text = "放松时长",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 14.dp)
                        )
                        Row(
                            modifier = Modifier.padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BREAKS.forEach { value ->
                                ChoiceChip(
                                    text = "$value 分",
                                    selected = breakMinutes == value,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        breakMinutes = value
                                        Prefs.focusBreakMinutes = value
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "硬模式", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "这一轮 0 放行，只能关掉应用。别当默认。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = hardMode,
                                onCheckedChange = {
                                    hardMode = it
                                    Prefs.hardMode = it
                                }
                            )
                        }

                        Button(
                            onClick = {
                                FocusSessionService.start(
                                    context = context,
                                    minutes = minutes,
                                    hardMode = hardMode,
                                    groupId = groupId,
                                    breakMinutes = breakMinutes,
                                    rounds = 4
                                )
                            },
                            enabled = requiredMissing.isEmpty() && guardEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp)
                        ) {
                            Text(
                                when {
                                    !guardEnabled -> "自律模式关着，先打开再开始"
                                    requiredMissing.isEmpty() ->
                                        "开始 $minutes 分钟专注 · 放松 $breakMinutes 分钟"
                                    else -> "先补齐必需权限"
                                }
                            )
                        }
                        Text(
                            text = "最多 4 轮；撞上睡眠时段、或你点「结束循环」就停。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "睡眠屏蔽", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "每天 " +
                                    TimeUtil.formatMinuteOfDay(GuardState.SLEEP_START_MINUTE) + " – " +
                                    TimeUtil.formatMinuteOfDay(GuardState.SLEEP_END_MINUTE) +
                                    "，到点自动开，到点自动解。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        Switch(
                            checked = sleepEnabled,
                            enabled = guardEnabled,
                            onCheckedChange = { GuardState.setSleepEnabled(context, it) }
                        )
                    }
                    if (!guardEnabled) {
                        Text(
                            text = "自律模式关着，睡眠屏蔽跟着一起暂停。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    } else if (sleepEnabled) {
                        Text(
                            text = if (sleepActive) "现在正处于睡眠屏蔽时段" else "现在不在时段内",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sleepActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
            }
        }

        item {
            val activePlan = GuardState.activePlan(now)
            val enabledPlans = plans.count { it.enabled }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "定时计划", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = when {
                            !guardEnabled -> "自律模式关着，计划跟着一起暂停。"
                            activePlan != null && activePlan.isGrace ->
                                "宽限中 " + GuardState.planDetail(activePlan) + "，这段时间一切放行"
                            activePlan != null ->
                                "正在执行 " + GuardState.planDetail(activePlan)
                            enabledPlans == 0 -> "还没有启用的计划，去「规则」里新建一条。"
                            else -> "$enabledPlans 条计划已启用，现在不在任何计划时段。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activePlan != null && guardEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "管控范围", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (managedCount == 0) {
                                "还没纳入任何应用，去「分组」把分心的 App 拉进来。"
                            } else {
                                "已有 $managedCount 个应用，专注或屏蔽时段会被拦在门外。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = managedCount.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(2.dp))
                Text(
                    text = if (com.yinzijun.focusguard.BuildConfig.SUPABASE_URL.isBlank()) {
                        "全程离线：这一版没有配置云端地址，所有记录只存在这台设备上。"
                    } else {
                        "记录只存在这台设备上；只有你在设置里主动登录多设备同步后才会联网。"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    receipt?.let { spent ->
        AlertDialog(
            onDismissRequest = { receipt = null },
            title = { Text("专注提前结束") },
            text = { Text("这次只专注了 $spent 分钟。下一段可以短一点，但别空着。") },
            confirmButton = {
                TextButton(onClick = { receipt = null }) { Text("知道了") }
            }
        )
    }

    if (askPasscodeOff) {
        PasscodeDialog(
            title = "关掉自律模式？",
            message = "关掉之后分组、计划、额度、睡眠全部暂停。因为你设了应用锁密码，" +
                "这里要输一次才能关。",
            confirmText = "关掉",
            onDismiss = { askPasscodeOff = false },
            onConfirmed = {
                askPasscodeOff = false
                GuardState.setEnabled(context, false)
                if (GuardState.session.value != null) FocusSessionService.stop(context)
            }
        )
    }
}

@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StatCell(value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 长按 3 秒才结束专注：用一条进度条把「正在发生什么」画出来。 */
@Composable
private fun LongPressToEnd(modifier: Modifier = Modifier, onComplete: () -> Unit) {
    val progress = remember { Animatable(0f) }
    var pressing by remember { mutableStateOf(false) }

    LaunchedEffect(pressing) {
        if (pressing) {
            progress.snapTo(0f)
            runCatching {
                progress.animateTo(1f, tween(3000, easing = LinearEasing))
            }
            if (progress.value >= 1f) {
                onComplete()
            } else {
                progress.snapTo(0f)
            }
        } else {
            progress.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressing = true
                        tryAwaitRelease()
                        pressing = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                .height(56.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                .align(Alignment.CenterStart)
        )
        Text(
            text = if (pressing) "继续按住…" else "长按 3 秒结束",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}