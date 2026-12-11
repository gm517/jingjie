package com.yinzijun.focusguard.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yinzijun.focusguard.core.data.Graph
import com.yinzijun.focusguard.ui.common.AppIcon
import com.yinzijun.focusguard.ui.common.groupColor
import kotlinx.coroutines.launch

@Composable
fun GroupDetailScreen(
    groupId: Long,
    onBack: () -> Unit,
    onAddApps: () -> Unit,
    showBack: Boolean = true
) {
    val groupRepo = remember { Graph.groupRepository }
    val appRepo = remember { Graph.appRepository }
    val scope = rememberCoroutineScope()

    val group by groupRepo.observeById(groupId).collectAsStateWithLifecycle(null)
    val apps by appRepo.observeByGroup(groupId).collectAsStateWithLifecycle(emptyList())

    var showDelete by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, enabled = showBack) {
                    if (showBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(groupColor(group?.colorHex ?: "#7CE0B9"))
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp)
                ) {
                    Text(
                        text = group?.name ?: "分组",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = if (apps.isEmpty()) "还没有应用" else "${apps.size} 个应用",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showRename = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = "重命名")
                }
                IconButton(onClick = { showDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除分组")
                }
            }
        }

        item {
            Button(
                onClick = onAddApps,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 8.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(text = "添加应用", modifier = Modifier.padding(start = 8.dp))
            }
        }

        if (apps.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 12.dp)
                ) {
                    Text(
                        text = "这个分组还是空的。点上面的「添加应用」，把要管控的 App 放进来。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        items(apps, key = { it.packageName }) { app ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(packageName = app.packageName, size = 38.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp)
                ) {
                    Text(text = app.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { scope.launch { appRepo.assignToGroup(app.packageName, null) } }) {
                    Text("移出")
                }
            }
        }
    }

    if (showRename && group != null) {
        var draft by remember(group?.name) { mutableStateOf(group?.name ?: "") }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("重命名分组") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("分组名称") }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        scope.launch {
                            groupRepo.rename(groupId, draft)
                            showRename = false
                        }
                    }
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("取消") } }
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除分组") },
            text = { Text("组内 ${apps.size} 个应用会回到「未分组」，不会被卸载，也不会再被这个分组管控。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            groupRepo.delete(groupId)
                            showDelete = false
                            onBack()
                        }
                    }
                ) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消") } }
        )
    }

    Spacer(Modifier.height(0.dp))
}