package com.yinzijun.focusguard.ui.block

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.core.data.entity.BlockEvent
import com.yinzijun.focusguard.core.design.FocusGuardTheme
import com.yinzijun.focusguard.core.guard.GuardState
import com.yinzijun.focusguard.core.prefs.Prefs
import com.yinzijun.focusguard.core.util.TimeUtil
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 拦截页：深色全屏、一句主文案、一行数据、一个极慢的呼吸圆。
 * 从无障碍服务拉起，靠 SYSTEM_ALERT_WINDOW 拿到后台启动 Activity 的豁免。
 */
class BlockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val packageName = intent.getStringExtra(EXTRA_PACKAGE)
        if (packageName.isNullOrBlank()) {
            finish()
            return
        }
        val label = intent.getStringExtra(EXTRA_LABEL) ?: packageName
        val mode = intent.getStringExtra(EXTRA_MODE) ?: BlockEvent.MODE_FOCUS
        val sessionId = intent.getLongExtra(EXTRA_SESSION, -1L).takeIf { it > 0 }
        val detail = intent.getStringExtra(EXTRA_DETAIL)

        setContent {
            FocusGuardTheme(darkTheme = true) {
                BlockScreen(
                    packageName = packageName,
                    label = label,
                    mode = mode,
                    sessionId = sessionId,
                    detail = detail,
                    onClose = { recordAndClose(packageName, label, mode, sessionId) },
                    onPass = { minutes, reason ->
                        recordPass(packageName, label, mode, sessionId, minutes, reason)
                        GuardState.grantPass(packageName, minutes)
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // 换了被拦的 App，整页重建一次，避免文案还停在上一个 App 上
        setIntent(intent)
        recreate()
    }

    private fun recordAndClose(packageName: String, label: String, mode: String, sessionId: Long?) {
        lifecycleScope.launch {
            Graph.guardRepository.log(
                packageName = packageName,
                label = label,
                action = BlockEvent.ACTION_CLOSED,
                mode = mode,
                sessionId = sessionId
            )
        }
        goHome()
    }

    private fun recordPass(
        packageName: String,
        label: String,
        mode: String,
        sessionId: Long?,
        minutes: Int,
        reason: String?
    ) {
        lifecycleScope.launch {
            Graph.guardRepository.log(
                packageName = packageName,
                label = label,
                action = BlockEvent.ACTION_PASSED,
                mode = mode,
                sessionId = sessionId,
                passMinutes = minutes,
                passReason = reason.orEmpty()
            )
        }
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finishAndRemoveTask()
    }

    companion object {
        private const val EXTRA_PACKAGE = "pkg"
        private const val EXTRA_LABEL = "label"
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_SESSION = "session"
        private const val EXTRA_DETAIL = "detail"

        fun intent(
            context: Context,
            packageName: String,
            label: String,
            mode: String,
            sessionId: Long?,
            detail: String? = null
        ): Intent = Intent(context, BlockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(EXTRA_PACKAGE, packageName)
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_MODE, mode)
            putExtra(EXTRA_SESSION, sessionId ?: -1L)
            putExtra(EXTRA_DETAIL, detail)
        }
    }
}

@Composable
private fun BlockScreen(
    packageName: String,
    label: String,
    mode: String,
    sessionId: Long?,
    detail: String?,
    onClose: () -> Unit,
    onPass: (Int, String?) -> Unit
) {
    val isSleep = mode == BlockEvent.MODE_SLEEP
    val isPlan = mode == BlockEvent.MODE_PLAN
    val isQuota = mode == BlockEvent.MODE_QUOTA
    var todayCount by remember { mutableIntStateOf(0) }
    var logged by rememberSaveable { mutableStateOf(false) }
    var passesLeft by remember { mutableIntStateOf(GuardState.passesLeft()) }
    val session by GuardState.session.collectAsState()
    val hardMode = (session?.hardMode ?: false) || isQuota
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // 放行前的摩擦：先等 10 秒，再把一句话抄一遍
    var pendingPass by remember { mutableStateOf<Int?>(null) }

    fun requestPass(minutes: Int) {
        if (Prefs.passGate) pendingPass = minutes else onPass(minutes, null)
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000)
        }
    }

    LaunchedEffect(packageName) {
        if (!logged) {
            Graph.guardRepository.log(
                packageName = packageName,
                label = label,
                action = BlockEvent.ACTION_BLOCKED,
                mode = mode,
                sessionId = sessionId
            )
            logged = true
        }
        todayCount = Graph.guardRepository.blockedTodayFor(packageName)
        passesLeft = GuardState.passesLeft()
    }

    BackHandler { onClose() }

    pendingPass?.let { minutes ->
        PassGateDialog(
            minutes = minutes,
            onCancel = { pendingPass = null },
            onConfirm = { reason ->
                pendingPass = null
                onPass(minutes, reason)
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        MaterialTheme.colorScheme.background
                    ),
                    radius = 1400f
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            BreathingCircle()

            Spacer(Modifier.height(40.dp))

            Text(
                text = if (isSleep) {
                    Prefs.sleepTitle.ifBlank { Prefs.DEFAULT_SLEEP_TITLE }
                } else {
                    Prefs.blockTitle.ifBlank { Prefs.DEFAULT_BLOCK_TITLE }
                },
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = when {
                    isQuota -> detail ?: "今天的额度已经用完"
                    isSleep -> "睡眠屏蔽 " +
                        TimeUtil.formatMinuteOfDay(GuardState.SLEEP_START_MINUTE) + " – " +
                        TimeUtil.formatMinuteOfDay(GuardState.SLEEP_END_MINUTE)
                    isPlan -> detail ?: "现在是屏蔽计划时段"
                    else -> {
                        val remain = session?.let { (it.endsAt - now).coerceAtLeast(0L) } ?: 0L
                        val head = detail?.let { "专注「$it」还剩" } ?: "专注还剩"
                        "$head ${TimeUtil.formatRemaining(remain)}"
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "今天第 $todayCount 次打开 $label",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(56.dp))

            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text("关掉 $label")
            }

            if (!hardMode && passesLeft > 0) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { requestPass(5) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("这次是正事 · 5 分钟")
                }
                TextButton(onClick = { requestPass(15) }) {
                    Text("15 分钟")
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = when {
                        isQuota -> Prefs.quotaText.ifBlank { "今天到这儿了，明天再来" }
                        hardMode -> "硬模式：这一轮不给放行"
                        else -> Prefs.quotaText.ifBlank { Prefs.DEFAULT_QUOTA_TEXT }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = when {
                        !hardMode && passesLeft > 0 -> if (Prefs.passGate) {
                            "放行要等 10 秒再" + when (Prefs.passFrictionMode) {
                                Prefs.FRICTION_MATH -> "解一道题"
                                Prefs.FRICTION_REASON -> "写一句理由"
                                else -> "抄一句"
                            } + " · 这一轮还剩 $passesLeft 次"
                        } else {
                            "放行会计入统计 · 这一轮还剩 $passesLeft 次"
                        }
                        isQuota -> "每日额度零点重置 · 单次额度离开后重置"
                        else -> "关掉之后你会回到桌面，不会回到 $label"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 放行前的摩擦：先坐着等 10 秒，再完成三选一里选中的那一关——
 * 抄一句长句 / 解一道两位数算式 / 写一句至少 10 个字的理由。
 * 目的不是刁难，而是把「点一下就进去」变成「点一下、等一会、动一下脑子」。
 */
@Composable
private fun PassGateDialog(minutes: Int, onCancel: () -> Unit, onConfirm: (String?) -> Unit) {
    var remain by remember { mutableIntStateOf(10) }
    val mode = remember { Prefs.passFrictionMode }

    // 抄句子
    var typed by remember { mutableStateOf("") }
    val sentence = Prefs.effectivePassSentence
    val matched = typed.trim() == sentence

    // 解数学题
    var problem by remember { mutableStateOf(newMathProblem()) }
    var mathInput by remember { mutableStateOf("") }
    var mathWrong by remember { mutableStateOf(false) }

    // 写理由
    var reason by remember { mutableStateOf("") }
    val reasonLen = reason.trim().length
    val reasonOk = reasonLen >= 10

    LaunchedEffect(Unit) {
        while (remain > 0) {
            kotlinx.coroutines.delay(1000)
            remain -= 1
        }
    }

    val canConfirm = remain == 0 && when (mode) {
        Prefs.FRICTION_MATH -> mathInput.isNotBlank()
        Prefs.FRICTION_REASON -> reasonOk
        else -> matched
    }

    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Text(
                when {
                    remain > 0 -> "先等 10 秒"
                    mode == Prefs.FRICTION_MATH -> "解一道题"
                    mode == Prefs.FRICTION_REASON -> "写一句为什么想开"
                    else -> "抄一遍这句话"
                }
            )
        },
        text = {
            Column {
                if (remain > 0) {
                    Text(
                        text = "$remain",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "这 10 秒什么都不用做。刷不刷这 5 分钟，其实一秒就能决定，" +
                            "剩下 9 秒是留给「真的要现在看吗」这个问题。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                } else {
                    when (mode) {
                        Prefs.FRICTION_MATH -> {
                            Text(
                                text = "${problem.a} × ${problem.b} ${problem.op} ${problem.c} = ?",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            OutlinedTextField(
                                value = mathInput,
                                onValueChange = {
                                    mathInput = it.filter { ch -> ch.isDigit() }.take(6)
                                    mathWrong = false
                                },
                                label = { Text("填答案") },
                                singleLine = true,
                                isError = mathWrong,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = if (mathWrong) "答错了，换了一道新题，再来。" else "答错会换一道新题重来。",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (mathWrong) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(top = 10.dp)
                            )
                            Text(
                                text = "确认之后会放行 $minutes 分钟，并记一次放行。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }

                        Prefs.FRICTION_REASON -> {
                            OutlinedTextField(
                                value = reason,
                                onValueChange = { reason = it.take(80) },
                                label = { Text("为什么现在要打开它") },
                                placeholder = { Text("比如：回室友一条消息，回完就退") },
                                minLines = 2,
                                isError = reason.isNotEmpty() && !reasonOk,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = if (reasonOk) {
                                    "这条理由会跟着放行记录一起存下来，看板时间轴里能看到。"
                                } else {
                                    "还差 ${10 - reasonLen} 个字（至少 10 个字）。"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                            Text(
                                text = "确认之后会放行 $minutes 分钟，并记一次放行。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }

                        else -> {
                            Text(
                                text = sentence,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            OutlinedTextField(
                                value = typed,
                                onValueChange = { typed = it.take(40) },
                                label = { Text("照抄上面这句") },
                                singleLine = true,
                                isError = typed.isNotEmpty() && !matched,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "确认之后会放行 $minutes 分钟，并记一次放行。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when (mode) {
                        Prefs.FRICTION_MATH -> {
                            if (mathInput.trim().toIntOrNull() == problem.answer) {
                                onConfirm(null)
                            } else {
                                // 答错：换一道新题，清空输入，留在弹窗里重来
                                mathWrong = true
                                problem = newMathProblem()
                                mathInput = ""
                            }
                        }
                        Prefs.FRICTION_REASON -> onConfirm(reason.trim())
                        else -> onConfirm(null)
                    }
                },
                enabled = canConfirm
            ) {
                Text("放行 $minutes 分钟")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("算了") }
        }
    )
}

private data class MathProblem(val a: Int, val b: Int, val c: Int, val op: Char) {
    val answer: Int get() = if (op == '+') a * b + c else a * b - c
}

/** 两位数乘两位数再加 / 减一个数：心算要动一下脑子，但不至于卡死。 */
private fun newMathProblem(): MathProblem {
    val a = (11..19).random()
    val b = (11..19).random()
    val plus = Random.nextBoolean()
    val c = if (plus) (1..99).random() else (1..(a * b - 10)).random()
    return MathProblem(a, b, c, if (plus) '+' else '-')
}

/** 极慢呼吸圆：7 秒一次，用来把注意力从「马上打开」拉到「先呼吸一下」。 */
@Composable
private fun BreathingCircle() {
    val transition = rememberInfiniteTransition(label = "breath")
    val scale by transition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    val primary = MaterialTheme.colorScheme.primary

    Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val base = size.minDimension / 2f
            val radius = base * (0.55f + 0.45f * scale)
            drawCircle(
                color = primary.copy(alpha = 0.30f + 0.18f * (1f - scale)),
                radius = radius,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = primary.copy(alpha = 0.10f + 0.10f * (1f - scale)),
                radius = radius * 0.72f
            )
            drawCircle(
                color = primary,
                radius = 3.dp.toPx(),
                center = Offset(size.width / 2f, size.height / 2f - radius * 0.95f)
            )
        }
    }
}