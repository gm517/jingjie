package com.yinzijun.focusguard.core.security

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * 设备管理员：唯一目的是给「卸载静界」这件事加一道系统级的拦路。
 *
 * Android 不允许普通应用真的阻止卸载，但一个处于激活状态的设备管理员必须先被停用、
 * 才能卸载本应用，而且停用时会弹系统确认框。这就是我们能做到的「防卸载」——
 * 摩擦，而不是锁死。激活本身不授予任何危险能力，策略只声明 force-lock。
 */
class FocusAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, "防卸载已开启：卸载前需要先停用设备管理员。", Toast.LENGTH_LONG).show()
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Toast.makeText(context, "防卸载已关闭，现在可以直接卸载静界了。", Toast.LENGTH_LONG).show()
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "停用它之后，静界就只剩一层普通应用，三分钟后的你可以直接把它卸载。" +
            "如果只是为了关掉今天的规则，去首页把「自律模式」关掉就够了。"
}