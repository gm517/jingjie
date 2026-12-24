package com.yinzijun.focusguard.core.data

import androidx.room.Database
import androidx.room.RoomDatabase
import com.yinzijun.focusguard.core.data.entity.AppEntry
import com.yinzijun.focusguard.core.data.entity.BlockEvent
import com.yinzijun.focusguard.core.data.entity.FocusSession
import com.yinzijun.focusguard.core.data.entity.GroupDef
import com.yinzijun.focusguard.core.data.entity.QuotaRule
import com.yinzijun.focusguard.core.data.entity.RemoteEvent
import com.yinzijun.focusguard.core.data.entity.SchedulePlan

@Database(
    entities = [
        GroupDef::class,
        AppEntry::class,
        FocusSession::class,
        BlockEvent::class,
        SchedulePlan::class,
        QuotaRule::class,
        RemoteEvent::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun groupDao(): GroupDao
    abstract fun appDao(): AppDao
    abstract fun sessionDao(): SessionDao
    abstract fun eventDao(): EventDao
    abstract fun planDao(): PlanDao
    abstract fun quotaDao(): QuotaDao
    abstract fun remoteEventDao(): RemoteEventDao
}