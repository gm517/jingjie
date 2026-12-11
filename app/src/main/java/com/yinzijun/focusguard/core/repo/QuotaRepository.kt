package com.yinzijun.focusguard.core.repo

import com.yinzijun.focusguard.core.data.QuotaDao
import com.yinzijun.focusguard.core.data.entity.QuotaRule
import kotlinx.coroutines.flow.Flow

class QuotaRepository(private val dao: QuotaDao) {

    fun observeAll(): Flow<List<QuotaRule>> = dao.observeAll()

    suspend fun all(): List<QuotaRule> = dao.all()

    /** 0 / 0 视为「不限」，直接删掉这条规则。 */
    suspend fun save(type: String, key: String, sessionMinutes: Int, dailyMinutes: Int) {
        if (sessionMinutes <= 0 && dailyMinutes <= 0) {
            dao.deleteTarget(type, key)
            return
        }
        dao.upsert(
            QuotaRule(
                targetType = type,
                targetKey = key,
                sessionMinutes = sessionMinutes.coerceAtLeast(0),
                dailyMinutes = dailyMinutes.coerceAtLeast(0)
            )
        )
    }

    suspend fun clear(type: String, key: String) = dao.deleteTarget(type, key)
}