package com.yinzijun.focusguard.core.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 一个 App 只能属于一个分组（一对一）。groupId 为空表示不受管控。
 */
@Entity(
    tableName = "app_entry",
    foreignKeys = [
        ForeignKey(
            entity = GroupDef::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("groupId")]
)
data class AppEntry(
    @PrimaryKey val packageName: String,
    val label: String,
    val groupId: Long? = null,
    val isSystem: Boolean = false,
    val updatedAt: Long = 0L
)