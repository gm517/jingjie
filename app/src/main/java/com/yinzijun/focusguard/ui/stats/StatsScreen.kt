package com.yinzijun.focusguard.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.data.entity.BlockEvent
import com.yinzijun.focusguard.core.data.entity.FocusSession
import com.yinzijun.focusguard.core.data.entity.HeatCell
import com.yinzijun.focusguard.core.repo.StatsRepository
import com.yinzijun.focusguard.core.util.TimeUtil
import com.yinzijun.focusguard.ui.common.AppIcon

/**
 * M3 看板：今日概览、7×24 拦截热力图、App 用时排行（带分组）、专注时间轴。
 * 手机单列滚动，平板左右两栏。
 */
@Composable
fun StatsScreen(wide: Boolean) {
    val context = LocalContext.current
    var refreshKey by remember { mutableIntStateOf(0) }

    val snapshot by produceState<StatsRepository.Snapshot?>(initialValue = null, refreshKey) {
        value = Graph.statsRepository.load(context)
    }

    val data = snapshot
    if (data == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "正在读取…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "看板", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "今天的数据 + 最近 28 天的拦截分布",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            TextButton(onClick = { refreshKey++ }) { Text("刷新") }
        }

        Spacer(Modifier.height(16.dp))

        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    WeeklyCard(data.week)
                    TodayCard(data)
                    HeatCard(data.heat, data.heatMax)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    UsageCard(data.usage)
                    TimelineCard(data.sessions, data.passesToday)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                WeeklyCard(data.week)
                TodayCard(data)
                HeatCard(data.heat, data.heatMax)
                UsageCard(data.usage)
                TimelineCard(data.sessions, data.passesToday)
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "「估算省下」按每次拦截 3 分钟折算，只是给你一个量级，不精确。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 本周报告：一句话结论 + 专注 / 拦截 / 复犯率 + 最常被拦 App。 */
@Composable
private fun WeeklyCard(week: StatsRepository.WeeklyReport) {
    val focusMin = week.focusMillis / 60_000L
    val lastMin = week.lastWeekFocusMillis / 60_000L
    val diffMin = focusMin - lastMin
    val diffText = when {
        diffMin > 0 -> "较上周 +$diffMin 分钟"
        diffMin < 0 -> "较上周 $diffMin 分钟"
        else -> "与上周持平"
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "本周报告", style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (week.passed == 0) {
                    "本周还没有放行记录——要么没被拦过，要么一次都没松口。"
                } else {
                    "本周放行 ${week.passed} 次，其中 ${week.lateNightPassed} 次在 23 点后"
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            ) {
                Metric("专注", "$focusMin", "分钟", MaterialTheme.colorScheme.primary)
                Metric("拦截", "${week.blocked}", "次", MaterialTheme.colorScheme.onSurface)
                Metric(
                    "复犯率",
                    if (week.passed == 0) "—" else "${week.relapseRatePercent}",
                    if (week.passed == 0) "" else "%",
                    MaterialTheme.colorScheme.tertiary
                )
            }
            Text(
                text = (if (focusMin == 0L && lastMin == 0L) "本周还没有专注记录" else diffText) +
                    " · " + (week.topBlockedLabel?.let { "最常被拦：$it" } ?: "本周还没有拦截"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp)
            )
            Text(
                text = "复犯率 = 放行后 30 分钟内同一 App 又被拦下的比例（${week.relapseCount}/${week.passed}）。" +
                    "深夜按 23 点到次日 6 点算。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun TodayCard(data: StatsRepository.Snapshot) {
    val minutes = data.focusMillisToday / 60_000L
    val saved = data.blockedToday * 3L
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "今天", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            ) {
                Metric("专注", "$minutes", "分钟", MaterialTheme.colorScheme.primary)
                Metric("拦截", "${data.blockedToday}", "次", MaterialTheme.colorScheme.onSurface)
                Metric("放行", "${data.passedToday}", "次", MaterialTheme.colorScheme.tertiary)
                Metric("估算省下", "$saved", "分钟", MaterialTheme.colorScheme.secondary)
            }
            Text(
                text = if (data.topBlockedLabel == null) {
                    "今天还没有被拦下的 App。"
                } else {
                    "最常被点开：${data.topBlockedLabel}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp)
            )
        }
    }
}

@Composable
private fun RowScope.Metric(label: String, value: String, unit: String, color: Color) {
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp, bottom = 3.dp)
            )
        }
    }
}

private val DOW_LABELS = listOf("日", "一", "二", "三", "四", "五", "六")

@Composable
private fun HeatCard(cells: List<HeatCell>, max: Int) {
    val map = remember(cells) { cells.associateBy { it.dow * 100 + it.hour } }
    val mint = MaterialTheme.colorScheme.primary

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "拦截热力图", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "最近 28 天，哪天的哪个小时最容易破防。格子越亮，拦得越多。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // 周一排最上面更符合「一周」的直觉，周日放最后
                val order = listOf(1, 2, 3, 4, 5, 6, 0)
                order.forEach { dow ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = DOW_LABELS[dow],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            (0 until 24).forEach { hour ->
                                val count = map[dow * 100 + hour]?.count ?: 0
                                val alpha = when {
                                    count == 0 || max == 0 -> 0.06f
                                    else -> 0.2f + 0.8f * (count.toFloat() / max)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(mint.copy(alpha = alpha))
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, start = 20.dp)
            ) {
                listOf("0", "6", "12", "18", "23").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageCard(rows: List<StatsRepository.UsageRow>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "App 用时", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "今天前台最久的 6 个，颜色标签是它所在的分组。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            if (rows.isEmpty()) {
                Text(
                    text = "还没有可读的用量。若一直为空，去系统设置确认「使用情况访问」已授权。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 14.dp)
                )
                return@Column
            }

            val top = rows.take(6)
            val max = top.maxOf { it.millis }.coerceAtLeast(1L)

            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                top.forEach { row ->
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(packageName = row.packageName, size = 26.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = row.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )
                            GroupChip(row.groupName, row.groupColor)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = TimeUtil.formatDuration(row.millis),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, start = 36.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(row.millis.toFloat() / max)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        parseHex(row.groupColor) ?: MaterialTheme.colorScheme.primary
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupChip(name: String?, colorHex: String?) {
    val background = parseHex(colorHex)?.copy(alpha = 0.18f)
        ?: MaterialTheme.colorScheme.surfaceContainerHigh
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = name ?: "未分组",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TimelineCard(sessions: List<FocusSession>, passes: List<BlockEvent>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "专注时间轴", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "今天每一段专注落在一天的哪个位置。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(Modifier.height(14.dp))

            val dayStart = TimeUtil.dayStart()
            val mint = MaterialTheme.colorScheme.primary

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                // 按半小时一格画，简单又能对齐刻度
                Row(modifier = Modifier.fillMaxSize()) {
                    (0 until 48).forEach { slot ->
                        val slotStart = dayStart + slot * 30L * 60_000L
                        val slotEnd = slotStart + 30L * 60_000L
                        val hit = sessions.any { s ->
                            val e = s.endedAt ?: System.currentTimeMillis()
                            s.startedAt < slotEnd && e > slotStart
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(if (hit) mint else Color.Transparent)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                listOf("0", "6", "12", "18", "24").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (sessions.isEmpty()) {
                Text(
                    text = "今天还没有专注会话。去首页开一段，这条时间轴就会长出来。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 14.dp)
                )
            } else {
                Column(
                    modifier = Modifier.padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sessions.reversed().forEach { session ->
                        val end = session.endedAt
                        val realMinutes =
                            ((end ?: System.currentTimeMillis()) - session.startedAt) / 60_000L
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(mint)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = TimeUtil.formatClock(session.startedAt) +
                                    if (end != null) " – " + TimeUtil.formatClock(end) else " – 进行中",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$realMinutes 分" +
                                    if (session.endedEarly) " · 提前结束" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (passes.isNotEmpty()) {
                Text(
                    text = "今天的放行",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 18.dp)
                )
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    passes.forEach { pass ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${TimeUtil.formatClock(pass.at)} 放行了 ${pass.label}" +
                                        if (pass.passMinutes > 0) " ${pass.passMinutes} 分钟" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pass.passReason.isNotBlank()) {
                                Text(
                                    text = "「${pass.passReason}」",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 15.dp, top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 把 "#7CE0B9" 这类分组色解析成 Compose Color。 */
private fun parseHex(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return runCatching {
        val clean = hex.removePrefix("#")
        Color(("FF$clean").toLong(16))
    }.getOrNull()
}