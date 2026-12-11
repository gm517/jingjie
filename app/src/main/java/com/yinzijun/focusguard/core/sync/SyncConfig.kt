package com.yinzijun.focusguard.core.sync

import com.yinzijun.focusguard.BuildConfig

/**
 * 联网配置。地址与 anon key 来自 local.properties 里的 SUPABASE_URL / SUPABASE_ANON_KEY，
 * 两者任一为空时，同步功能整块关闭，App 退化成纯本地版本（不发一个字节）。
 */
object SyncConfig {

    val url: String = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val anonKey: String = BuildConfig.SUPABASE_ANON_KEY.trim()

    val available: Boolean get() = url.startsWith("http") && anonKey.isNotEmpty()
}