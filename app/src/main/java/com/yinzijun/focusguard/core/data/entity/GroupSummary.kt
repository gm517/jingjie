package com.yinzijun.focusguard.core.data.entity

import androidx.room.Embedded

data class GroupSummary(
    @Embedded val group: GroupDef,
    val appCount: Int
)