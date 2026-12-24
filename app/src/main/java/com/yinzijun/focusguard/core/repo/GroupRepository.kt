package com.yinzijun.focusguard.core.repo

import com.yinzijun.focusguard.core.data.GroupDao
import com.yinzijun.focusguard.core.data.entity.GroupDef
import com.yinzijun.focusguard.core.data.entity.GroupSummary
import kotlinx.coroutines.flow.Flow

class GroupRepository(private val dao: GroupDao) {

    fun observeSummaries(): Flow<List<GroupSummary>> = dao.observeSummaries()

    fun observeById(id: Long): Flow<GroupDef?> = dao.observeById(id)

    suspend fun create(name: String, colorHex: String): Long {
        val order = dao.nextSortOrder()
        return dao.insert(
            GroupDef(
                name = name.trim(),
                colorHex = colorHex,
                sortOrder = order,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim())

    /** 删分组时外键会把组内 App 的 groupId 置空，App 本身不删。 */
    suspend fun delete(id: Long) = dao.delete(id)

    /** 按 id 查分组名（小组件、快捷方式这类非 Compose 场景用）。 */
    suspend fun nameOf(id: Long): String? = dao.all().firstOrNull { it.id == id }?.name
}