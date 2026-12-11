package com.yinzijun.focusguard.core.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "group_def")
data class GroupDef(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String,
    val sortOrder: Int,
    val createdAt: Long
)