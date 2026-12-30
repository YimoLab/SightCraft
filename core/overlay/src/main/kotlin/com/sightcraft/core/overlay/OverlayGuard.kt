package com.sightcraft.core.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import com.sightcraft.core.model.BallSize
import com.sightcraft.core.model.ReticleAnimation
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape

/**
 * 服务自重启所需的最近一次启动参数（M4-04）：由 [OverlayGuard] 持久化，进程被系统重建后可直接恢复。
 */
data class SavedLaunch(
    val content: OverlayContent,
    val offsetXRatio: Float,
    val offsetYRatio: Float,
    val ball: BallConfig,
)

/**
 * 悬浮服务异常恢复记录（M4-04，PRD FR-05-05）。
 *
 * 独立于 DataStore 的 SharedPreferences（`sightcraft_overlay_guard`）：服务同进程重建、崩溃记录器
 * （`SightCraftApplication` 的未捕获异常处理器，需在主线程同步落盘）都能同步读写，不依赖协程。
 *
 * - 保活记录（最近一次启动参数）：`ACTION_START` / 内容更新时写入；用户主动停止（[clearLaunch]）后清除；
 * - 异常退出原因码（[recordExit] / [lastExit]）：崩溃、限频、意外销毁、悬浮窗添加失败时写入；
 *   正常开始 / 自重启成功后清除；无记录时由展示层按 [OverlayExitReason.KILLED] 推断；
 * - 自动重启时间戳（[lastAutoRestartAtMs] / [markAutoRestart]）：崩溃自重启限频 ≤ 1 次/分钟
 *   （判定见 [OverlayRecovery.canAutoRestart]）。
 */
class OverlayGuard(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 写入（覆盖）最近一次启动参数：形状、全部参数、偏移比例与小窗配置。 */
    fun saveLaunch(content: OverlayContent, offsetXRatio: Float, offsetYRatio: Float, ball: BallConfig) {
        val p = content.params
        prefs.edit()
            .putString(KEY_SHAPE, content.shape.wireName)
            .putString(KEY_COLOR, p.color)
            .putInt(KEY_SIZE, p.size)
            .putInt(KEY_THICKNESS, p.thickness)
            .putInt(KEY_OUTLINE, p.outline)
            .putString(KEY_OUTLINE_COLOR, p.outlineColor)
            .putInt(KEY_GAP, p.gap)
            .putInt(KEY_ALPHA, p.alpha)
            .putInt(KEY_ROTATION, p.rotation)
            .putString(KEY_ANIMATION, p.animation.name)
            .putFloat(KEY_OFFSET_X, offsetXRatio)
            .putFloat(KEY_OFFSET_Y, offsetYRatio)
            .putBoolean(KEY_BALL_VISIBLE, ball.visible)
            .putString(KEY_BALL_SIZE, ball.size.name)
            .putBoolean(KEY_BALL_LOCKED, ball.locked)
            .putFloat(KEY_BALL_X, ball.xRatio)
            .putFloat(KEY_BALL_Y, ball.yRatio)
            .apply()
    }

    /** 读取最近一次启动参数；从未启动过或已正常停止（[clearLaunch]）返回 null。 */
    fun launch(): SavedLaunch? {
        val shape = prefs.getString(KEY_SHAPE, null)?.let(ReticleShape::fromWireName) ?: return null
        val d = ReticleParams()
        val params = ReticleParams(
            color = prefs.getString(KEY_COLOR, null) ?: d.color,
            size = prefs.getInt(KEY_SIZE, d.size),
            thickness = prefs.getInt(KEY_THICKNESS, d.thickness),
            outline = prefs.getInt(KEY_OUTLINE, d.outline),
            outlineColor = prefs.getString(KEY_OUTLINE_COLOR, null) ?: d.outlineColor,
            gap = prefs.getInt(KEY_GAP, d.gap),
            alpha = prefs.getInt(KEY_ALPHA, d.alpha),
            rotation = prefs.getInt(KEY_ROTATION, d.rotation),
            animation = prefs.getString(KEY_ANIMATION, null)
                ?.let { name -> ReticleAnimation.entries.firstOrNull { it.name == name } }
                ?: d.animation,
        )
        val bd = BallConfig()
        val ball = BallConfig(
            visible = prefs.getBoolean(KEY_BALL_VISIBLE, bd.visible),
            size = BallSize.fromNameOrNull(prefs.getString(KEY_BALL_SIZE, null)) ?: bd.size,
            locked = prefs.getBoolean(KEY_BALL_LOCKED, bd.locked),
            xRatio = prefs.getFloat(KEY_BALL_X, bd.xRatio),
            yRatio = prefs.getFloat(KEY_BALL_Y, bd.yRatio),
        )
        return SavedLaunch(
            content = OverlayContent(shape, params),
            offsetXRatio = prefs.getFloat(KEY_OFFSET_X, 0f),
            offsetYRatio = prefs.getFloat(KEY_OFFSET_Y, 0f),
            ball = ball,
        )
    }

    /** 用户主动停止（FR-05-06）：清除保活记录，之后不再自动恢复。 */
    fun clearLaunch() {
        prefs.edit()
            .remove(KEY_SHAPE)
            .remove(KEY_COLOR)
            .remove(KEY_SIZE)
            .remove(KEY_THICKNESS)
            .remove(KEY_OUTLINE)
            .remove(KEY_OUTLINE_COLOR)
            .remove(KEY_GAP)
            .remove(KEY_ALPHA)
            .remove(KEY_ROTATION)
            .remove(KEY_ANIMATION)
            .remove(KEY_OFFSET_X)
            .remove(KEY_OFFSET_Y)
            .remove(KEY_BALL_VISIBLE)
            .remove(KEY_BALL_SIZE)
            .remove(KEY_BALL_LOCKED)
            .remove(KEY_BALL_X)
            .remove(KEY_BALL_Y)
            .apply()
    }

    /**
     * 记录异常退出原因码（同步 `commit`：崩溃处理器写入后进程随即终止，必须确保落盘）。
     * lint 的 [SuppressLint] 针对 ApplySharedPref：此处不能用异步 apply。
     */
    @SuppressLint("ApplySharedPref")
    fun recordExit(reason: OverlayExitReason, shape: String? = null, atMs: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putString(KEY_EXIT_CODE, reason.code)
            .putLong(KEY_EXIT_AT, atMs)
            .putString(KEY_EXIT_SHAPE, shape)
            .commit()
    }

    /** 最近一次异常退出记录；正常停止 / 成功重启后为 null。 */
    fun lastExit(): ExitRecord? {
        val reason = OverlayExitReason.fromCode(prefs.getString(KEY_EXIT_CODE, null)) ?: return null
        return ExitRecord(
            reason = reason,
            atMs = prefs.getLong(KEY_EXIT_AT, 0L),
            shape = prefs.getString(KEY_EXIT_SHAPE, null),
        )
    }

    /** 清除退出原因码（重新开始 / 自重启成功 / 用户主动停止）。 */
    fun clearExit() {
        if (!prefs.contains(KEY_EXIT_CODE)) return
        prefs.edit().remove(KEY_EXIT_CODE).remove(KEY_EXIT_AT).remove(KEY_EXIT_SHAPE).apply()
    }

    /** 最近一次自动重启的时间（epoch millis；0 = 从未自动重启）。 */
    fun lastAutoRestartAtMs(): Long = prefs.getLong(KEY_LAST_AUTO_RESTART_AT, 0L)

    /** 记录一次自动重启发生的时间（限频窗口起点）。 */
    fun markAutoRestart(atMs: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_AUTO_RESTART_AT, atMs).apply()
    }

    companion object {
        const val PREFS_NAME = "sightcraft_overlay_guard"

        // 保活记录键名与 OverlayService.startIntent 的 extra 口径一致
        private const val KEY_SHAPE = "shape"
        private const val KEY_COLOR = "color"
        private const val KEY_SIZE = "size"
        private const val KEY_THICKNESS = "thickness"
        private const val KEY_OUTLINE = "outline"
        private const val KEY_OUTLINE_COLOR = "outline_color"
        private const val KEY_GAP = "gap"
        private const val KEY_ALPHA = "alpha"
        private const val KEY_ROTATION = "rotation"
        private const val KEY_ANIMATION = "animation"
        private const val KEY_OFFSET_X = "offset_x_ratio"
        private const val KEY_OFFSET_Y = "offset_y_ratio"
        private const val KEY_BALL_VISIBLE = "ball_visible"
        private const val KEY_BALL_SIZE = "ball_size"
        private const val KEY_BALL_LOCKED = "ball_locked"
        private const val KEY_BALL_X = "ball_x_ratio"
        private const val KEY_BALL_Y = "ball_y_ratio"

        private const val KEY_EXIT_CODE = "exit_code"
        private const val KEY_EXIT_AT = "exit_at"
        private const val KEY_EXIT_SHAPE = "exit_shape"
        private const val KEY_LAST_AUTO_RESTART_AT = "last_auto_restart_at"
    }
}
