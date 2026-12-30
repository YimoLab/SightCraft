package com.sightcraft.core.overlay

/**
 * 前台服务心跳（M4-02「权限与保活自检」页「最近一次心跳」，W7）。
 *
 * [OverlayService] 运行期间每 [INTERVAL_MS] 把 [OverlayStatus.lastHeartbeatAtMs] 刷成
 * `SystemClock.elapsedRealtime()`（单调时钟，跨灭屏休眠仍有效）。纯函数给出展示文案与新鲜度：
 * 超过 [FRESH_MS] 未刷新视为不新鲜（服务可能被系统冻结 / 即将被回收）。
 */
object OverlayHeartbeat {

    /** 服务心跳间隔（ms）：每 15 秒一次。 */
    const val INTERVAL_MS = 15_000L

    /** 心跳新鲜阈值（ms）：超过 60 秒（连续错过 4 次）视为不新鲜。 */
    const val FRESH_MS = 60_000L

    /** 心跳是否新鲜：有心跳且距上次不超过 [FRESH_MS]。 */
    fun isFresh(nowElapsedMs: Long, lastAtMs: Long): Boolean =
        lastAtMs > 0L && nowElapsedMs >= lastAtMs && nowElapsedMs - lastAtMs <= FRESH_MS

    /**
     * 展示文案：`无心跳`（从未心跳）、`刚刚 · 无异常`（< 10 秒）、`N 秒前`（< 60 秒）、
     * `N 分钟前`（< 1 小时）、`N 小时前`；时钟回拨按 0 处理。
     */
    fun label(nowElapsedMs: Long, lastAtMs: Long): String {
        if (lastAtMs <= 0L) return "无心跳"
        val age = (nowElapsedMs - lastAtMs).coerceAtLeast(0L)
        return when {
            age < 10_000L -> "刚刚 · 无异常"
            age < 60_000L -> "${age / 1000} 秒前"
            age < 3_600_000L -> "${age / 60_000} 分钟前"
            else -> "${age / 3_600_000} 小时前"
        }
    }
}
