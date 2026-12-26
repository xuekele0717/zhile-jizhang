package com.zhile.jizhang.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 更新状态中心：冷启动静默查一次 GitHub Release，有新版本就点亮红点。
 *
 * 只在「设置」这个 Tab 上亮红点 —— 用户打开设置看到版本信息后红点消失，
 * 没装之前「检查更新」那一行仍然显示「发现新版本 vX.Y」。
 */
object UpdateCenter {

    /** 有新版本时非空 */
    var available by mutableStateOf<Updater.Result.Available?>(null)
        private set

    private const val PREFS = "zhile_update"
    private const val KEY_LAST = "last_check"
    private const val KEY_FAIL_LAST = "last_fail_check"
    private const val INTERVAL = 6L * 60 * 60 * 1000  // 6 小时内不重复查
    private const val FAIL_INTERVAL = 2L * 60 * 1000  // 上次没连通（GitHub 被墙/断网）时 2 分钟后再试，避免用户打开设置时列表是空的

    /** 冷启动调用；失败静默，不打扰用户，但不像成功那样锁定 6 小时 */
    fun silentCheck(ctx: Context) {
        if (available != null) return
        val app = ctx.applicationContext
        val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - sp.getLong(KEY_LAST, 0L) < INTERVAL) return
        if (now - sp.getLong(KEY_FAIL_LAST, 0L) < FAIL_INTERVAL) return
        sp.edit().putLong(KEY_LAST, now).apply()
        Updater.check(app) { r ->
            if (r is Updater.Result.Available) {
                available = r
            } else {
                // 没查到（网络不通/超时），把「上次成功」时间退掉，让下次进设置时能重新查
                sp.edit().remove(KEY_LAST).apply()
                sp.edit().putLong(KEY_FAIL_LAST, System.currentTimeMillis()).apply()
            }
        }
    }

    /** 手动检查拿到结果后同步进来，避免红点和设置页文案打架 */
    fun update(r: Updater.Result) {
        available = r as? Updater.Result.Available
    }
}
