package com.yinzijun.focusguard.ui.rules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.data.entity.AppEntry
import com.yinzijun.focusguard.core.data.entity.GroupSummary
import com.yinzijun.focusguard.core.data.entity.QuotaRule
import com.yinzijun.focusguard.core.data.entity.SchedulePlan
import com.yinzijun.focusguard.core.guard.QuotaState
import com.yinzijun.focusguard.core.guard.RuleLock
import com.yinzijun.focusguard.core.util.TimeUtil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAB_PLAN = 0
private const val TAB_QUOTA = 1

/**
 * 「规则」页：定时屏蔽计划 + 弹性额度。
 * 手机与平板共用同一套 Tab 结构，平板只是把内容宽度收窄、留白变大。
 */
@Composable
fun RulesTab(wide: Boolean = false) {
    var tab by remember { mutableIntStateOf(TAB_PLAN) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = tab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Tab(
                selected = tab == TAB_PLAN,
                onClick = { tab = TAB_PLAN },
                text = { Text("定时计划") }
            )
            Tab(
                selected = tab == TAB_QUOTA,
                onClick = { tab = TAB_QUOTA },
                text = { Text("弹性额度") }
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            if (tab == TAB_PLAN) {
                PlanScreen(wide = wide)
            } else {
                QuotaScreen(wide = wide)
            }
        }
    }
}

// ---------------------------------------------------------------- 定时计划

@Composable
private fun PlanScreen(wide: Boolean) {
    val repo = remember { Graph.planRepository }
    val scope = rememberCoroutineScope()
    val plans by repo.observeAll().collectAsStateWithLifecycle(emptyList())

    var editing by remember { mutableStateOf<SchedulePlan?>(null) }
    var creating by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = if (wide) 40.dp else 20.dp,
            end = if (wide) 40.dp else 20.dp,
            top = 20.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("定时屏蔽计划", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "到点自动开始拦，到点自动解除。适合睡眠、早自习、晚自习这种固定时段。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                IconButton(onClick = { creating = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "新建计划")
                }
            }
        }

        if (plans.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("还没有计划", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "点右上角新建一条，比如「睡前」23:30–07:00 每天，或者「晚自习」19:00–22:00 工作日。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }

        items(plans, key = { it.id }) { plan ->
            PlanRow(
                plan = plan,
                locked = RuleLock.planLocked(plan),
                onToggle = { on -> scope.launch { repo.setEnabled(plan, on) } },
                onClick = { editing = plan }
            )
        }

        item {
            OutlinedButton(
                onClick = { creating = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("新建计划", modifier = Modifier.padding(start = 8.dp))
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("优先级", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "宽限时段 > 一键专注 > 弹性额度 > 定时屏蔽 > 固定睡眠时段。" +
                            "同时命中时按前一条的界面提示，放行额度也按当前生效的这一轮单独计算。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    Text(
                        text = "正在执行的计划与今天已用完额度的规则是只读的：到点才能改，免得手一抖把自己放出来。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }

    if (creating) {
        PlanDialog(
            initial = null,
            onDismiss = { creating = false },
            onSave = { name, start, end, mask, mode ->
                scope.launch {
                    repo.create(name, start, end, mask, mode)
                    creating = false
                }
            }
        )
    }

    editing?.let { plan ->
        PlanDialog(
            initial = plan,
            locked = RuleLock.planLocked(plan),
            onDismiss = { editing = null },
            onDelete = {
                scope.launch {
                    repo.delete(plan.id)
                    editing = null
                }
            },
            onSave = { name, start, end, mask, mode ->
                scope.launch {
                    repo.save(
                        plan.copy(
                            name = name,
                            startMinute = start,
                            endMinute = end,
                            daysMask = mask,
                            mode = mode
                        )
                    )
                    editing = null
                }
            }
        )
    }
}

@Composable
private fun PlanRow(
    plan: SchedulePlan,
    locked: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(plan.name, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.size(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (plan.isGrace) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = plan.modeLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (plan.isGrace) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
                Text(
                    text = TimeUtil.formatMinuteOfDay(plan.startMinute) + " – " +
                        TimeUtil.formatMinuteOfDay(plan.endMinute) + " · " + plan.dayLabels(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (plan.enabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (locked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = " 执行中 · 只读，到点后自动解锁",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Switch(
                checked = plan.enabled,
                enabled = !locked,
                onCheckedChange = onToggle
            )
        }
    }
}

@Composable
private fun PlanDialog(
    initial: SchedulePlan?,
    locked: Boolean = false,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (String, Int, Int, Int, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var startText by remember {
        mutableStateOf(initial?.let { TimeUtil.formatMinuteOfDay(it.startMinute) } ?: "23:30")
    }
    var endText by remember {
        mutableStateOf(initial?.let { TimeUtil.formatMinuteOfDay(it.endMinute) } ?: "07:00")
    }
    var mask by remember { mutableIntStateOf(initial?.daysMask ?: SchedulePlan.EVERYDAY) }
    var mode by remember { mutableStateOf(initial?.mode ?: SchedulePlan.MODE_BLOCK) }

    val start = parseClock(startText)
    val end = parseClock(endText)
    val valid = start != null && end != null && start != end

    if (locked && initial != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("计划执行中") },
            text = {
                Column {
                    Text(initial.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = TimeUtil.formatMinuteOfDay(initial.startMinute) + " – " +
                            TimeUtil.formatMinuteOfDay(initial.endMinute) + " · " +
                            initial.dayLabels() + " · " + initial.modeLabel(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = "这条计划现在正在执行，改不了、也关不掉。" +
                            "结束时间到了会自动解锁——这一条没有例外，也没有密码可以绕过。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("知道了") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新建计划" else "编辑计划") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("计划名称") },
                    placeholder = { Text("睡前 / 晚自习 / 早读") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("这段时间做什么", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = mode == SchedulePlan.MODE_BLOCK,
                        onClick = { mode = SchedulePlan.MODE_BLOCK },
                        label = { Text("屏蔽") }
                    )
                    FilterChip(
                        selected = mode == SchedulePlan.MODE_GRACE,
                        onClick = { mode = SchedulePlan.MODE_GRACE },
                        label = { Text("宽限") }
                    )
                }
                Text(
                    text = if (mode == SchedulePlan.MODE_GRACE) {
                        "宽限：这段时间一切放行，连专注也会让路。适合吃饭、通勤这种自己批的假。"
                    } else {
                        "屏蔽：受管应用被拦住，别的照常。"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = { Text("开始") },
                        singleLine = true,
                        isError = start == null,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it },
                        label = { Text("结束") },
                        singleLine = true,
                        isError = end == null,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepeatPreset("睡前", "23:30", "07:00") { s, e ->
                        startText = s
                        endText = e
                    }
                    RepeatPreset("早读", "07:00", "08:00") { s, e ->
                        startText = s
                        endText = e
                    }
                    RepeatPreset("晚自习", "19:00", "22:00") { s, e ->
                        startText = s
                        endText = e
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("重复", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = mask == SchedulePlan.WORKDAYS,
                        onClick = { mask = SchedulePlan.WORKDAYS },
                        label = { Text("工作日") }
                    )
                    FilterChip(
                        selected = mask == SchedulePlan.WEEKEND,
                        onClick = { mask = SchedulePlan.WEEKEND },
                        label = { Text("周末") }
                    )
                    FilterChip(
                        selected = mask == SchedulePlan.EVERYDAY,
                        onClick = { mask = SchedulePlan.EVERYDAY },
                        label = { Text("每天") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0 until 7).forEach { index ->
                        val on = mask and (1 shl index) != 0
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (on) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(onClick = {
                                mask = if (on) mask and (1 shl index).inv() else mask or (1 shl index)
                            }) {
                                Text(
                                    text = DAY_LABELS[index],
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (on) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
                if (!valid) {
                    Text(
                        text = "时间请按 HH:mm 填写，开始和结束不能相同",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, start ?: 0, end ?: 0, mask, mode) },
                enabled = valid && mask != 0
            ) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("删除") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

@Composable
private fun PresetChip(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun RepeatPreset(
    label: String,
    start: String,
    end: String,
    onPick: (String, String) -> Unit
) {
    OutlinedButton(
        onClick = { onPick(start, end) },
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

// ---------------------------------------------------------------- 弹性额度

@Composable
private fun QuotaScreen(wide: Boolean) {
    val quotaRepo = remember { Graph.quotaRepository }
    val groupRepo = remember { Graph.groupRepository }
    val appRepo = remember { Graph.appRepository }
    val scope = rememberCoroutineScope()

    val rules by quotaRepo.observeAll().collectAsStateWithLifecycle(emptyList())
    val groups by groupRepo.observeSummaries().collectAsStateWithLifecycle(emptyList())
    val apps by appRepo.observeAll().collectAsStateWithLifecycle(emptyList())

    // 每 10 秒刷新一次「今天已用」，跟后台结算节奏保持一致
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            tick = System.currentTimeMillis()
            delay(10_000)
        }
    }

    var editingGroup by remember { mutableStateOf<GroupSummary?>(null) }
    var editingApp by remember { mutableStateOf<AppEntry?>(null) }

    val managedApps = apps.filter { it.groupId != null }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = if (wide) 40.dp else 20.dp,
            end = if (wide) 40.dp else 20.dp,
            top = 20.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                Text("弹性额度", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "给分组或单个 App 配额度。额度用完这个 App 就被锁住，只能关掉，" +
                        "没有放行按钮。单次额度离开 App 后重置，每日额度零点重置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        item {
            Text(
                text = "按分组",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (groups.isEmpty()) {
            item {
                Text(
                    text = "还没有分组，先去「分组」页建一个。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(groups, key = { "g-${it.group.id}" }) { summary ->
            val rule = rules.firstOrNull {
                it.targetType == QuotaRule.TYPE_GROUP && it.targetKey == summary.group.id.toString()
            }
            QuotaRow(
                title = summary.group.name,
                subtitle = "${summary.appCount} 个应用",
                rule = rule,
                usedText = null,
                onClick = { editingGroup = summary }
            )
        }

        item {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outline
            )
            Text(
                text = "按应用（覆盖分组设置）",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (managedApps.isEmpty()) {
            item {
                Text(
                    text = "还没有纳入管控的应用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(managedApps, key = { "a-${it.packageName}" }) { app ->
            val rule = rules.firstOrNull {
                it.targetType == QuotaRule.TYPE_APP && it.targetKey == app.packageName
            }
            val used = QuotaState.usedToday(app.packageName)
            QuotaRow(
                title = app.label,
                subtitle = app.packageName,
                rule = rule,
                usedText = if (used > 0) "今天已用 ${TimeUtil.formatDuration(used)}" else null,
                onClick = { editingApp = app }
            )
        }
    }

    editingGroup?.let { summary ->
        val existing = rules.firstOrNull {
            it.targetType == QuotaRule.TYPE_GROUP && it.targetKey == summary.group.id.toString()
        }
        QuotaDialog(
            title = summary.group.name,
            initial = existing,
            locked = existing != null && RuleLock.quotaLocked(existing),
            onDismiss = { editingGroup = null },
            onClear = {
                scope.launch {
                    quotaRepo.clear(QuotaRule.TYPE_GROUP, summary.group.id.toString())
                    editingGroup = null
                }
            },
            onSave = { session, daily ->
                scope.launch {
                    quotaRepo.save(QuotaRule.TYPE_GROUP, summary.group.id.toString(), session, daily)
                    editingGroup = null
                }
            }
        )
    }

    editingApp?.let { app ->
        val existing = rules.firstOrNull {
            it.targetType == QuotaRule.TYPE_APP && it.targetKey == app.packageName
        }
        QuotaDialog(
            title = app.label,
            initial = existing,
            locked = existing != null && RuleLock.quotaLocked(existing),
            onDismiss = { editingApp = null },
            onClear = {
                scope.launch {
                    quotaRepo.clear(QuotaRule.TYPE_APP, app.packageName)
                    editingApp = null
                }
            },
            onSave = { session, daily ->
                scope.launch {
                    quotaRepo.save(QuotaRule.TYPE_APP, app.packageName, session, daily)
                    editingApp = null
                }
            }
        )
    }
}

@Composable
private fun QuotaRow(
    title: String,
    subtitle: String,
    rule: QuotaRule?,
    usedText: String?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = listOfNotNull(subtitle, usedText).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Text(
                text = rule?.summary() ?: "未设置",
                style = MaterialTheme.typography.labelMedium,
                color = if (rule == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        }
    }
}

@Composable
private fun QuotaDialog(
    title: String,
    initial: QuotaRule?,
    locked: Boolean = false,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    var session by remember {
        mutableStateOf(initial?.sessionMinutes?.takeIf { it > 0 }?.toString() ?: "")
    }
    var daily by remember {
        mutableStateOf(initial?.dailyMinutes?.takeIf { it > 0 }?.toString() ?: "")
    }

    if (locked && initial != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("额度 · $title") },
            text = {
                Column {
                    Text(initial.summary(), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "今天的额度已经用完，这条规则现在只读。零点清零之后才能改，" +
                            "所以「先把额度调大再说」这条路今天走不通。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("知道了") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("额度 · $title") },
        text = {
            Column {
                Text(
                    text = "留空 = 这一项不限。两项都留空等于取消这条规则。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = session,
                    onValueChange = { v -> session = v.filter { it.isDigit() }.take(4) },
                    label = { Text("单次会话上限（分钟）") },
                    placeholder = { Text("比如 5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = daily,
                    onValueChange = { v -> daily = v.filter { it.isDigit() }.take(4) },
                    label = { Text("每日累计上限（分钟）") },
                    placeholder = { Text("比如 30") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PresetChip("5 分钟一节") { session = "5" }
                    PresetChip("30 分钟/天") { daily = "30" }
                    PresetChip("60 分钟/天") { daily = "60" }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(session.toIntOrNull() ?: 0, daily.toIntOrNull() ?: 0)
            }) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = onClear) { Text("清除") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

private val DAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

private fun parseClock(text: String): Int? {
    val parts = text.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}