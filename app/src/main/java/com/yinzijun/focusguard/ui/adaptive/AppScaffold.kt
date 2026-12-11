package com.yinzijun.focusguard.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.yinzijun.focusguard.ui.groups.GroupsTab
import com.yinzijun.focusguard.ui.home.HomeScreen
import com.yinzijun.focusguard.ui.rules.RulesTab
import com.yinzijun.focusguard.ui.settings.SettingsScreen
import com.yinzijun.focusguard.ui.stats.StatsScreen

enum class Dest(val label: String, val icon: ImageVector) {
    Home("首页", Icons.Filled.Home),
    Groups("分组", Icons.Filled.List),
    Rules("规则", Icons.Filled.Lock),
    Stats("看板", Icons.Filled.DateRange),
    Settings("设置", Icons.Filled.Settings)
}

/** 手机走底部导航，≥600dp 走侧边导航轨，两种形态共用同一套内容。 */
@Composable
fun AppScaffold(onReplayOnboarding: () -> Unit) {
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    var dest by rememberSaveable { mutableStateOf(Dest.Home) }

    if (wide) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                Spacer(Modifier.height(12.dp))
                Dest.entries.forEach { item ->
                    NavigationRailItem(
                        selected = dest == item,
                        onClick = { dest = item },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
                    )
                }
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outline)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                DestContent(dest, onReplayOnboarding, wide)
            }
        }
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Dest.entries.forEach { item ->
                        NavigationBarItem(
                            selected = dest == item,
                            onClick = { dest = item },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                DestContent(dest, onReplayOnboarding, wide)
            }
        }
    }
}

@Composable
private fun DestContent(dest: Dest, onReplayOnboarding: () -> Unit, wide: Boolean) {
    when (dest) {
        Dest.Home -> HomeScreen()
        Dest.Groups -> GroupsTab(wide = wide)
        Dest.Rules -> RulesTab(wide = wide)
        Dest.Stats -> StatsScreen(wide = wide)
        Dest.Settings -> SettingsScreen(onReplayOnboarding = onReplayOnboarding)
    }
}