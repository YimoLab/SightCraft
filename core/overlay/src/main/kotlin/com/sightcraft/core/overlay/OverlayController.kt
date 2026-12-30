package com.sightcraft.core.overlay

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.sightcraft.core.model.BallSize
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 悬浮准星 / 悬浮小窗对外的唯一入口（M1-03 / M1-04 / M1-05 / M2-01）：启动 / 停止前台服务、实时更新参数、
 * 位置调整、小窗控制、读取运行状态。
 *
 * 由应用级容器单例持有。与 [OverlayService] 同进程：
 * - [start] 通过 `startForegroundService` 启动（首帧内容、偏移比例与小窗配置随 Intent 传入）；
 * - [update] 直接调用运行中的服务实例（同进程、主线程同步生效，无 Intent 排队开销，满足 ≤100ms 目标）；
 * - [stop] 通过 `stopService` 触发服务 `onDestroy` 清理窗口与通知；
 * - 位置调整 / 小窗方法同样直接调用运行中的服务实例；未运行时为 no-op（返回 false）；
 * - 权限不足时 [start] 不抛异常，服务在 `addView` 失败时写入 `status.lastError`（UI 应在调用前用 [canDrawOverlays] 引导授权）。
 */
class OverlayController(context: Context) {

    private val appContext: Context = context.applicationContext

    /** 运行状态（进程内共享，见 [OverlayRuntime]）。 */
    val status: StateFlow<OverlayStatus> = OverlayRuntime.status

    /** 悬浮小窗菜单动作事件（M2-02）：App 侧持久化桥消费后写回 DataStore。 */
    val menuEvents: SharedFlow<OverlayMenuEvent> = OverlayRuntime.menuEvents

    /** 是否已获得「显示在其他应用上层」权限（`Settings.ACTION_MANAGE_OVERLAY_PERMISSION`）。 */
    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(appContext)

    /** 跳转系统「显示在其他应用上层」授权页（带包名直达本应用）。 */
    fun overlayPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${appContext.packageName}"))

    /**
     * 启动（或更新）悬浮准星。
     * @param offsetXRatio 相对屏幕最短边的横向偏移比例（来自 `OverlayState.offsetXRatio`）
     * @param offsetYRatio 相对屏幕最短边的纵向偏移比例（来自 `OverlayState.offsetYRatio`）
     * @param ball 悬浮小窗配置（可见性 / 三档尺寸 / 锁定 / 位置比例）
     */
    fun start(
        content: OverlayContent,
        offsetXRatio: Float = 0f,
        offsetYRatio: Float = 0f,
        ball: BallConfig = BallConfig(),
    ) {
        val intent = OverlayService.startIntent(appContext, content, offsetXRatio, offsetYRatio, ball)
        appContext.startForegroundService(intent)
    }

    /**
     * 实时更新形状 / 参数（M1-04）。仅在服务运行时生效；未运行时为 no-op（返回 false）。
     * 可在任意线程调用：服务内部会切回主线程执行。
     */
    fun update(content: OverlayContent): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.applyContent(content)
        return true
    }

    /** 进入 / 退出位置调整模式（M1-05）：进入后准星窗口临时可拖动，退出后立即恢复不可触摸。 */
    fun setPositionAdjustMode(enabled: Boolean): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.setPositionAdjustMode(enabled)
        return true
    }

    /** 归中（M1-05）：偏移比例清零并提交。 */
    fun recenter(): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.recenter()
        return true
    }

    /** 显示 / 隐藏悬浮小窗（M2-01）。 */
    fun setBallVisible(visible: Boolean): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.setBallVisible(visible)
        return true
    }

    /** 切换悬浮小窗尺寸档位（小 48 / 中 60 / 大 72dp，M2-01）。 */
    fun setBallSize(size: BallSize): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.setBallSize(size)
        return true
    }

    /** 固定 / 解除固定小窗位置（锁定后不可拖动，M2-01）。 */
    fun setBallLocked(locked: Boolean): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.setBallLocked(locked)
        return true
    }

    /** 直接按比例设置小窗位置（启动恢复 / 后续快捷控制页使用）；正常拖动由服务内部提交。 */
    fun setBallPosition(xRatio: Float, yRatio: Float): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.setBallPosition(xRatio, yRatio)
        return true
    }

    /**
     * 更新小窗菜单「我的预设」与通知栏的当前准星名（M2-02 / M2-03）。
     * 服务运行中时同步刷新（菜单展开中会立即重绘，通知栏立即更新标题）；未运行时为 no-op。
     */
    fun setPresetFeed(feed: OverlayPresetFeed): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.setPresetFeed(feed)
        return true
    }

    /** 显示 / 隐藏准星（M2-02 小窗菜单「显示准星」开关）：只切换准星可见性，不停止服务与小窗。 */
    fun setReticleVisible(visible: Boolean): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.setReticleVisible(visible)
        return true
    }

    /** 操作反馈振动开关（M2-04，`AppSettings.hapticsEnabled`，默认开）；未运行时为 no-op，下次启动后由 App 侧重新推送。 */
    fun setHapticsEnabled(enabled: Boolean): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.setHapticsEnabled(enabled)
        return true
    }

    /**
     * 常驻通知快捷控制开关（M5-04，`AppSettings.notificationEnabled`，默认开）：关闭后常驻通知改为精简内容、
     * 不显示动作按钮（前台服务仍保留低优先级通知）；未运行时为 no-op，下次启动后由 App 侧重新推送。
     */
    fun setNotificationControlsEnabled(enabled: Boolean): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.setNotificationControlsEnabled(enabled)
        return true
    }

    /**
     * 通知栏入口是否可用（M2-03）：系统通知权限被拒（Android 13+ `POST_NOTIFICATIONS`）或
     * 渠道「准星运行中」被用户关闭。此时前台服务与小窗照常运行，UI 应提示如何前往系统设置恢复。
     */
    fun notificationAccess(): NotificationAccess {
        val manager = appContext.getSystemService(NotificationManager::class.java)
            ?: return NotificationAccess.APP_BLOCKED
        if (!manager.areNotificationsEnabled()) return NotificationAccess.APP_BLOCKED
        val channel = manager.getNotificationChannel(OverlayService.CHANNEL_ID)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
            return NotificationAccess.CHANNEL_BLOCKED
        }
        return NotificationAccess.ENABLED
    }

    /** 系统「本应用通知设置」页（恢复通知权限 / 重新开启「准星运行中」渠道，M2-03）。 */
    fun notificationSettingsIntent(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)

    /** 停止悬浮准星：移除准星与小窗窗口并撤掉前台通知（FR-05-06 不残留）。 */
    fun stop() {
        appContext.stopService(Intent(appContext, OverlayService::class.java))
    }
}

/** 通知栏入口可用性（M2-03，PRD FR-02-05）。 */
enum class NotificationAccess {
    /** 通知权限与渠道都可用。 */
    ENABLED,

    /** 系统未授予通知权限（Android 13+ 拒绝 `POST_NOTIFICATIONS`，或用户在系统设置关闭了本应用通知）。 */
    APP_BLOCKED,

    /** 通知权限正常，但「准星运行中」渠道被用户关闭。 */
    CHANNEL_BLOCKED,
}
