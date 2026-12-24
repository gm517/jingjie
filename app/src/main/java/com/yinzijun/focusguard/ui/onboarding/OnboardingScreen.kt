package com.yinzijun.focusguard.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yinzijun.focusguard.core.permission.OemPermissions
import com.yinzijun.focusguard.core.permission.PermissionChecker
import com.yinzijun.focusguard.core.permission.PermissionKind
import com.yinzijun.focusguard.ui.common.PermissionRow
import com.yinzijun.focusguard.ui.common.rememberPermissionAction

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onPermission = rememberPermissionAction()

    var status by remember { mutableStateOf(PermissionChecker.snapshot(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = PermissionChecker.snapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requiredMissing = PermissionKind.entries.filter { it.required && status[it] != true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
            Text(text = "先通两项开关", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "静界不会偷偷运行。它必须拿到系统级的两个授权才能拦住别的应用，其余几项可以稍后补。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)
        ) {
            items(PermissionKind.entries.toList()) { kind ->
                val granted = status[kind] == true
                PermissionRow(
                    kind = kind,
                    granted = granted,
                    onOpen = { onPermission(kind) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }

            if (OemPermissions.needsBackgroundPopup) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.padding(top = 16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = OemPermissions.cardTitle,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "这几步系统不给接口，只能你自己点，但漏了它们拦截会静默失效（尤其第 1 步）。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Text(
                                text = "1. " + OemPermissions.backgroundPopupStep + "\n" +
                                    "2. 自启动：设置 → 应用与权限 → 权限管理 → 权限 → 自启动，打开静界\n" +
                                    "3. 多任务界面把静界的卡片下拉加锁（最容易被忽略的一步）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                            TextButton(
                                onClick = { OemPermissions.openBackgroundPopupSettings(context) },
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(OemPermissions.openLabel)
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDone,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (requiredMissing.isEmpty()) "稍后再说" else "先看看")
            }
            Button(
                onClick = onDone,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (requiredMissing.isEmpty()) "进入静界" else "还差 ${requiredMissing.size} 项")
            }
        }
    }
}