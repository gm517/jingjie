package com.yinzijun.focusguard.ui.groups

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val ROUTE_LIST = "list"
private const val ROUTE_DETAIL = "detail"
private const val ROUTE_PICK = "pick"

/**
 * 手机：单栏逐级进入（列表 → 详情 → 选应用）。
 * 平板（≥600dp）：左右双栏，左边常驻分组列表，右边直接显示选中分组的详情/选应用。
 */
@Composable
fun GroupsTab(wide: Boolean = false) {
    var route by rememberSaveable { mutableStateOf(ROUTE_LIST) }
    var activeGroupId by rememberSaveable { mutableLongStateOf(-1L) }

    BackHandler(enabled = route != ROUTE_LIST) {
        route = if (route == ROUTE_PICK) ROUTE_DETAIL else ROUTE_LIST
    }

    if (wide) {
        val selected = activeGroupId.takeIf { it > 0 }
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(340.dp)
                    .fillMaxHeight()
            ) {
                GroupsListScreen(
                    onOpenGroup = { id ->
                        activeGroupId = id
                        route = ROUTE_DETAIL
                    },
                    selectedId = selected,
                    dense = true
                )
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outline)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                when {
                    selected == null -> EmptyDetailPane()
                    route == ROUTE_PICK -> AppPickerScreen(
                        groupId = selected,
                        onBack = { route = ROUTE_DETAIL }
                    )
                    else -> GroupDetailScreen(
                        groupId = selected,
                        onBack = {
                            activeGroupId = -1L
                            route = ROUTE_LIST
                        },
                        onAddApps = { route = ROUTE_PICK },
                        showBack = false
                    )
                }
            }
        }
        return
    }

    when (route) {
        ROUTE_DETAIL -> GroupDetailScreen(
            groupId = activeGroupId,
            onBack = { route = ROUTE_LIST },
            onAddApps = { route = ROUTE_PICK }
        )
        ROUTE_PICK -> AppPickerScreen(
            groupId = activeGroupId,
            onBack = { route = ROUTE_DETAIL }
        )
        else -> GroupsListScreen(
            onOpenGroup = { id ->
                activeGroupId = id
                route = ROUTE_DETAIL
            }
        )
    }
}

@Composable
private fun EmptyDetailPane() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "从左边选一个分组",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "这里会显示组内的应用、重命名和删除。也可以在左边点「新建分组」。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}