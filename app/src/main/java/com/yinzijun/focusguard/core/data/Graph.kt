package com.yinzijun.focusguard.core.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.yinzijun.focusguard.core.repo.AppRepository
import com.yinzijun.focusguard.core.repo.GuardRepository
import com.yinzijun.focusguard.core.repo.GroupRepository
import com.yinzijun.focusguard.core.repo.PlanRepository
import com.yinzijun.focusguard.core.repo.QuotaRepository
import com.yinzijun.focusguard.core.repo.StatsRepository

/**
 * 轻量服务定位器：项目只有一个进程、一套依赖，不值得引入 Hilt。
 */
object Graph {

    private lateinit var appContext: Context
    private lateinit var db: AppDatabase

    /** v1 → v2：新增专注会话表与拦截流水表，旧的用户数据全部保留。 */
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `focus_session` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`startedAt` INTEGER NOT NULL, " +
                    "`plannedMinutes` INTEGER NOT NULL, " +
                    "`endedAt` INTEGER, " +
                    "`endedEarly` INTEGER NOT NULL, " +
                    "`hardMode` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `block_event` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`packageName` TEXT NOT NULL, " +
                    "`label` TEXT NOT NULL, " +
                    "`at` INTEGER NOT NULL, " +
                    "`action` TEXT NOT NULL, " +
                    "`mode` TEXT NOT NULL, " +
                    "`sessionId` INTEGER, " +
                    "`passMinutes` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_block_event_at` ON `block_event` (`at`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_block_event_packageName` ON `block_event` (`packageName`)"
            )
        }
    }

    /** v2 → v3：新增定时屏蔽计划表与弹性额度规则表。 */
    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `schedule_plan` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`startMinute` INTEGER NOT NULL, " +
                    "`endMinute` INTEGER NOT NULL, " +
                    "`daysMask` INTEGER NOT NULL, " +
                    "`enabled` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `quota_rule` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`targetType` TEXT NOT NULL, " +
                    "`targetKey` TEXT NOT NULL, " +
                    "`sessionMinutes` INTEGER NOT NULL, " +
                    "`dailyMinutes` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_quota_rule_targetType_targetKey` " +
                    "ON `quota_rule` (`targetType`, `targetKey`)"
            )
        }
    }

    /** v3 → v4：计划增加 mode（BLOCK 屏蔽 / ALLOW 宽限），老计划一律按屏蔽处理。 */
    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `schedule_plan` ADD COLUMN `mode` TEXT NOT NULL DEFAULT 'BLOCK'"
            )
        }
    }

    /** v4 → v5：多设备同步。本地两张流水表加「已上传」标记，再加一张存「另一台设备」记录的镜像表。 */
    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `block_event` ADD COLUMN `synced` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `focus_session` ADD COLUMN `synced` INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `remote_event` (" +
                    "`clientId` TEXT NOT NULL PRIMARY KEY, " +
                    "`deviceId` TEXT NOT NULL, " +
                    "`deviceName` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, " +
                    "`packageName` TEXT NOT NULL, " +
                    "`label` TEXT NOT NULL, " +
                    "`at` INTEGER NOT NULL, " +
                    "`minutes` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_remote_event_at` ON `remote_event` (`at`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_remote_event_deviceId` ON `remote_event` (`deviceId`)"
            )
        }
    }

    /**
     * v5 → v6：一键专注可以只锁一个分组，并且专注结束后接一段放松。
     * 老会话一律按「全部受管 App + 专注阶段」补齐，历史统计口径不变。
     */
    private val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `focus_session` ADD COLUMN `groupId` INTEGER")
            db.execSQL(
                "ALTER TABLE `focus_session` ADD COLUMN `phase` TEXT NOT NULL DEFAULT 'focus'"
            )
        }
    }

    /** v6 → v7：放行摩擦支持「写一句理由」，理由跟着放行流水一起存下来。 */
    private val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `block_event` ADD COLUMN `passReason` TEXT NOT NULL DEFAULT ''")
        }
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        db = Room.databaseBuilder(appContext, AppDatabase::class.java, "focusguard.db")
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7
            )
            .build()
    }

    /** 给闹钟、通知这类需要 Context 的地方用。 */
    val context: Context get() = appContext

    val statsRepository: StatsRepository by lazy {
        StatsRepository(db.appDao(), db.groupDao(), db.sessionDao(), db.eventDao())
    }

    val groupRepository: GroupRepository by lazy { GroupRepository(db.groupDao()) }

    val appRepository: AppRepository by lazy { AppRepository(appContext, db.appDao()) }

    val guardRepository: GuardRepository by lazy {
        GuardRepository(db.sessionDao(), db.eventDao())
    }

    val planRepository: PlanRepository by lazy { PlanRepository(db.planDao()) }

    val quotaRepository: QuotaRepository by lazy { QuotaRepository(db.quotaDao()) }

    val remoteEventDao: RemoteEventDao get() = db.remoteEventDao()

    val syncManager: com.yinzijun.focusguard.core.sync.SyncManager by lazy {
        com.yinzijun.focusguard.core.sync.SyncManager(db.eventDao(), db.sessionDao(), db.remoteEventDao())
    }
}