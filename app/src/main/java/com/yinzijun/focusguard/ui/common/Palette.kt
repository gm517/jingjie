package com.yinzijun.focusguard.ui.common

import androidx.compose.ui.graphics.Color

/** 分组配色：低饱和、深色背景下不刺眼。 */
val GroupPalette = listOf("#7CE0B9", "#E8B87A", "#7FB3E8", "#B49CE8", "#E8918A")

fun groupColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF7CE0B9))