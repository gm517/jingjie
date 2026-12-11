package com.yinzijun.focusguard.core.repo

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.yinzijun.focusguard.core.data.AppDao
import com.yinzijun.focusguard.core.data.entity.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class AppRepository(
    private val context: Context,
    private val dao: AppDao
) {

    fun observeAll(): Flow<List<AppEntry>> = dao.observeAll()

    fun observeByGroup(groupId: Long): Flow<List<AppEntry>> = dao.observeByGroup(groupId)

    fun observeManagedCount(): Flow<Int> = dao.observeManagedCount()

    /**
     * 只收录有启动图标的 App（这些才是用户能"点开"的），过滤掉系统组件与自身。
     * 已存在的行只刷新名称和时间，不会重置用户已做的分组。
     */
    suspend fun syncInstalled(): Int = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        // 不能带 MATCH_DEFAULT_ONLY：它要求 intent-filter 里显式声明 CATEGORY_DEFAULT，
        // 而很多国产 App（抖音就是）只写了 MAIN + LAUNCHER，带这个 flag 会整批漏掉。
        val resolved = pm.queryIntentActivities(intent, 0)
        val now = System.currentTimeMillis()
        val self = context.packageName

        val found = resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == self) return@mapNotNull null
            val appInfo = runCatching { pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0)) }
                .getOrNull() ?: return@mapNotNull null
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            AppEntry(packageName = pkg, label = label, isSystem = isSystem, updatedAt = now)
        }.distinctBy { it.packageName }

        dao.insertIgnore(found)
        found.forEach { dao.refreshMeta(it.packageName, it.label, it.isSystem, now) }
        dao.deleteStale(now)
        found.size
    }

    suspend fun assignToGroup(packageName: String, groupId: Long?) = dao.setGroup(packageName, groupId)
}