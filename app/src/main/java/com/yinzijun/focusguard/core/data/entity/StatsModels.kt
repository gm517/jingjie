package com.yinzijun.focusguard.core.data.entity

/** 热力图单格：周几（0=周日 … 6=周六）+ 小时 + 次数。 */
data class HeatCell(
    val dow: Int,
    val hour: Int,
    val count: Int
)

/** 某个包名在某个区间内的拦截次数。 */
data class PackageCount(
    val packageName: String,
    val count: Int
)