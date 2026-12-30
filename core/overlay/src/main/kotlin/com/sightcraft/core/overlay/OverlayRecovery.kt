package com.sightcraft.core.overlay

/**
 * 服务异常退出原因码（M4-04，PRD FR-05-05）。
 *
 * `code` 面向日志 / 原因码展示（`E-xxx`），`message` 面向用户（首页横幅 / 恢复通知正文）；
 * 由 [OverlayGuard] 持久化、由首页横幅与恢复通知读取展示。
 */
enum class OverlayExitReason(val code: String, val message: String) {
    /** 准星悬浮窗 `addView` 失败（悬浮窗权限被回收等，M1-03 原有 `lastError` 路径）。 */
    OVERLAY_ADD_FAILED("E-101", "悬浮窗添加失败"),

    /** 悬浮小窗 `addView` 失败（M2-01 原有 `lastError` 路径）。 */
    BALL_ADD_FAILED("E-102", "悬浮小窗添加失败"),

    /** 服务运行中进程崩溃（未捕获异常，由 `SightCraftApplication` 崩溃记录器写入）。 */
    CRASH("E-201", "服务异常退出"),

    /** 服务被系统结束 / 强行停止（无正常停止记录，进程重启后推断）。 */
    KILLED("E-202", "服务被系统结束"),

    /** 自动重启触发过于频繁（1 分钟内已有一次自动重启），已暂停自动恢复。 */
    RATE_LIMITED("E-203", "自动重启过于频繁，已暂停自动恢复"),

    /** 服务在运行中被非用户操作销毁（系统回收等）。 */
    DESTROYED("E-204", "服务被意外停止");

    companion object {
        /** 按原因码（`E-xxx`）反查；未知 / null 返回 null。 */
        fun fromCode(code: String?): OverlayExitReason? = code?.let { c -> entries.firstOrNull { it.code == c } }
    }
}

/**
 * 一条异常退出记录（[OverlayGuard] 持久化；[shape] 为退出时准星形状的 wireName，用于埋点 `overlay_crash`）。
 */
data class ExitRecord(
    val reason: OverlayExitReason,
    val atMs: Long,
    val shape: String? = null,
)

/**
 * 异常恢复纯逻辑（M4-04；单测覆盖）：崩溃自重启限频判定与原因码展示文案。
 */
object OverlayRecovery {

    /** 崩溃自重启频率上限：≤ 1 次/分钟（FR-05-05「避免死循环耗电」）。 */
    const val AUTO_RESTART_WINDOW_MS = 60_000L

    /** 恢复通知标题 / 动作按钮文案（FR-05-05「首页与通知提示一键重启」）。 */
    const val RECOVERY_TITLE = "准星服务已停止"
    const val RECOVERY_ACTION_LABEL = "一键重启"

    /**
     * 是否允许本次自动重启：从未自动重启过（[lastAutoRestartMs] ≤ 0）、时钟回拨（视为允许并重新计时），
     * 或距上次自动重启已满 [AUTO_RESTART_WINDOW_MS]（1 分钟）。
     */
    fun canAutoRestart(nowMs: Long, lastAutoRestartMs: Long): Boolean =
        lastAutoRestartMs <= 0L || nowMs < lastAutoRestartMs ||
            nowMs - lastAutoRestartMs >= AUTO_RESTART_WINDOW_MS

    /** 原因码说明文案：`原因码 E-202 · 服务被系统结束`；无记录时按 [OverlayExitReason.KILLED] 推断。 */
    fun describe(reason: OverlayExitReason?): String {
        val effective = reason ?: OverlayExitReason.KILLED
        return "原因码 ${effective.code} · ${effective.message}"
    }
}
