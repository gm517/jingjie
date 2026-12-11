package com.yinzijun.focusguard.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.yinzijun.focusguard.core.data.entity.QuotaRule
import kotlinx.coroutines.flow.Flow

@Dao
interface QuotaDao {

    @Query("SELECT * FROM quota_rule")
    fun observeAll(): Flow<List<QuotaRule>>

    @Query("SELECT * FROM quota_rule")
    suspend fun all(): List<QuotaRule>

    /** targetType + targetKey 上有唯一索引，重复保存会覆盖旧规则。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: QuotaRule): Long

    @Query("DELETE FROM quota_rule WHERE targetType = :type AND targetKey = :key")
    suspend fun deleteTarget(type: String, key: String)

    @Query("DELETE FROM quota_rule WHERE id = :id")
    suspend fun delete(id: Long)
}