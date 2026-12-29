package com.sightcraft.core.overlay

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.sightcraft.core.model.ReticleAnimation
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import java.util.Locale

/**
 * 悬浮准星前台服务（M1-02 悬浮窗管理 / M1-03 前台服务 / M1-04 实时更新管线）。
 *
 * 职责：
 * - 以 `specialUse` 前台服务常驻（低优先级通知「准星运行中」），Android 14+ 显式传 `FOREGROUND_SERVICE_TYPE_SPECIAL_USE`；
 * - 通过 `TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_HARDWARE_ACCELERATED`
 *   添加一个「包围盒 + 抗锯齿留白」大小的悬浮窗（不铺满屏幕），默认居中并避让挖孔 / 系统栏；
 * - 参数变化只 `invalidate()`，窗口边长变化才 `updateViewLayout`（不重建窗口）；
 * - `ACTION_SCREEN_OFF` 暂停（隐藏窗口），`ACTION_SCREEN_ON` / `ACTION_USER_PRESENT` 恢复；不持有 WakeLock；
 * - `onConfigurationChanged`（旋转 / 折叠 / 分辨率 / 密度变化）按当前 WindowMetrics 重算窗口尺寸与位置；
 * - 状态写入 [OverlayRuntime.status]；失败原因写入 `lastError`（不崩溃）。
 *
 * 进程模型：与 App 同进程，[OverlayController] 通过 [activeInstance] 直接驱动更新，避免 Intent 排队带来的额外时延。
 * 停止由 [OverlayController.stop] → `stopService` 触发，[onDestroy] 移除窗口、注销广播并撤掉前台通知（FR-05-06 不残留）。
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: CrosshairOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var lastContent: OverlayContent? = null
    private var inForeground = false
    private var receiverRegistered = false
    private var offsetXRatio = 0f
    private var offsetYRatio = 0f

    /** 灭屏 / 锁屏暂停中。 */
    private var screenPaused = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> setScreenPaused(true)
                // 亮屏时若仍处于锁屏（需解锁），保持暂停；解锁（USER_PRESENT）后恢复（FR-05-04）
                Intent.ACTION_SCREEN_ON -> setScreenPaused(isKeyguardLocked())
                Intent.ACTION_USER_PRESENT -> setScreenPaused(false)
            }
        }
    }

    private fun isKeyguardLocked(): Boolean =
        getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        windowManager = getSystemService(WindowManager::class.java)
        ensureChannel()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
        receiverRegistered = true
        OverlayRuntime.update { it.copy(running = true) }
        Log.i(TAG, "service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 无论哪个分支都先进入前台：Android 8+ 由 startForegroundService 拉起的服务必须尽快 startForeground，
        // 即使随后因无内容立即 stopSelf，也要先满足该约束（onDestroy 会撤掉通知）。
        if (!inForeground) enterForeground()
        if (intent?.action == ACTION_START) {
            val content = intent.toContent()
            if (content == null) {
                Log.w(TAG, "start without valid content")
                stopSelf()
                return START_NOT_STICKY
            }
            offsetXRatio = intent.getFloatExtra(EXTRA_OFFSET_X, 0f)
            offsetYRatio = intent.getFloatExtra(EXTRA_OFFSET_Y, 0f)
            applyContent(content)
            return START_STICKY
        }
        // 系统重建（START_STICKY 且 intent == null）：进程内仍持有最近内容则按原位置恢复，否则停止避免空转
        // （崩溃 / 被杀后的持久化恢复与频率限制属 M4-04）
        val content = lastContent
        if (content == null) {
            Log.w(TAG, "restarted without content, stopping")
            stopSelf()
            return START_NOT_STICKY
        }
        applyContent(content)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val view = overlayView ?: return
        val lp = layoutParams ?: return
        // 密度可能随「显示大小」设置变化：按当前 resources 重新计算窗口边长、位置并重绘
        val side = view.requiredSidePx()
        lp.width = side
        lp.height = side
        positionWindow(lp, side)
        windowManager.updateViewLayout(view, lp)
        view.invalidate()
        updateWindowStatus(lp, side)
        Log.i(TAG, "config changed -> recenter x=${lp.x} y=${lp.y} side=${side}px")
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            receiverRegistered = false
        }
        overlayView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
                .onFailure { Log.w(TAG, "removeView failed", it) }
        }
        overlayView = null
        layoutParams = null
        if (inForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            inForeground = false
        }
        lastContent = null
        if (activeInstance === this) activeInstance = null
        OverlayRuntime.update { OverlayStatus() }
        Log.i(TAG, "service destroyed, overlay removed")
        super.onDestroy()
    }

    // ---------------------------------------------------------------------------------------------
    // 内容与窗口
    // ---------------------------------------------------------------------------------------------

    /**
     * 应用新内容（M1-04 实时更新入口）：
     * - 窗口已存在且边长不变 → 只 `invalidate()`（不触碰 WindowManager）；
     * - 窗口已存在且边长变化 → 同步 LayoutParams 尺寸、保持中心重算位置后一次 `updateViewLayout`；
     * - 窗口尚未添加 → 创建 View 与窗口参数并 `addView`。
     */
    internal fun applyContent(content: OverlayContent) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { applyContent(content) }
            return
        }
        val startNs = System.nanoTime()
        lastContent = content
        val view = overlayView
        if (view == null) {
            showOverlay(content, startNs)
            return
        }
        val lp = layoutParams ?: return
        val sizeChanged = view.setContent(content)
        val side = view.requiredSidePx()
        val path: String
        if (sizeChanged && (lp.width != side || lp.height != side)) {
            lp.width = side
            lp.height = side
            positionWindow(lp, side)
            windowManager.updateViewLayout(view, lp)
            path = PATH_UPDATE_LAYOUT
        } else {
            path = PATH_INVALIDATE
        }
        view.pendingSinceNs = startNs
        view.invalidate()
        val scheduleMs = elapsedMs(startNs)
        OverlayRuntime.update {
            it.copy(
                running = true,
                visible = true,
                paused = screenPaused,
                content = content,
                lastError = null,
                lastUpdatePath = path,
                lastScheduleMs = scheduleMs,
                windowX = lp.x,
                windowY = lp.y,
                windowSidePx = side,
            )
        }
        Log.i(
            TAG,
            "update shape=${content.shape.wireName} size=${content.params.size} path=$path " +
                "schedule=${formatMs(scheduleMs)}ms window=[${lp.x},${lp.y},$side]",
        )
    }

    private fun showOverlay(content: OverlayContent, startNs: Long) {
        val view = CrosshairOverlayView(this).apply {
            paused = screenPaused
            onDrawLatency = { ms ->
                OverlayRuntime.update { it.copy(lastDrawMs = ms) }
                Log.i(TAG, "draw after update: ${formatMs(ms)}ms")
            }
        }
        view.setContent(content)
        val side = view.requiredSidePx()
        val lp = WindowManager.LayoutParams(
            side,
            side,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WINDOW_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // 显式声明完全不透明（颜色 / 透明度由 ReticleParams.alpha 在绘制层控制）。
            // 注：HyperOS 会把 TYPE_APPLICATION_OVERLAY 窗口的 alpha 钳制为 0.8（见 docs/W3_开发记录.md 实测），
            // 这是系统行为，显式设置 1f 也无法覆盖；不做颜色补偿，避免其它 ROM 上过饱和。
            alpha = 1f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // 窗口本身可延伸到挖孔短边区域（位置由 OverlayWindowLayout 避让安全区决定，避免系统二次挪动）
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        positionWindow(lp, side)
        view.pendingSinceNs = startNs
        try {
            windowManager.addView(view, lp)
        } catch (e: RuntimeException) {
            // 悬浮窗权限被回收（BadTokenException / SecurityException 等）：不崩溃，记录原因供 UI 提示
            Log.w(TAG, "addView failed", e)
            OverlayRuntime.update {
                it.copy(
                    running = true,
                    visible = false,
                    content = content,
                    lastError = "悬浮窗添加失败：请在系统设置中允许「显示在其他应用上层」后重试",
                )
            }
            return
        }
        overlayView = view
        layoutParams = lp
        OverlayRuntime.update {
            it.copy(
                running = true,
                visible = true,
                paused = screenPaused,
                content = content,
                lastError = null,
                windowX = lp.x,
                windowY = lp.y,
                windowSidePx = side,
            )
        }
        Log.i(TAG, "overlay shown side=${side}px x=${lp.x} y=${lp.y}")
    }

    /** 按当前显示区域 / 安全区 / 偏移比例重算窗口左上角（M1-02）。 */
    private fun positionWindow(lp: WindowManager.LayoutParams, side: Int) {
        val point = OverlayWindowLayout.position(
            area = currentArea(),
            insets = currentSafeInsets(),
            windowSidePx = side,
            offsetXRatio = offsetXRatio,
            offsetYRatio = offsetYRatio,
        )
        lp.x = point.x
        lp.y = point.y
    }

    private fun currentArea(): OverlayWindowLayout.Area {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            OverlayWindowLayout.Area(bounds.left, bounds.top, bounds.right, bounds.bottom)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            OverlayWindowLayout.Area(0, 0, dm.widthPixels, dm.heightPixels)
        }
    }

    private fun currentSafeInsets(): OverlayWindowLayout.Insets {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return OverlayWindowLayout.Insets()
        val insets = windowManager.currentWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        return OverlayWindowLayout.Insets(insets.left, insets.top, insets.right, insets.bottom)
    }

    private fun updateWindowStatus(lp: WindowManager.LayoutParams, side: Int) {
        OverlayRuntime.update { it.copy(windowX = lp.x, windowY = lp.y, windowSidePx = side) }
    }

    // ---------------------------------------------------------------------------------------------
    // 灭屏暂停 / 亮屏恢复（不持有 WakeLock）
    // ---------------------------------------------------------------------------------------------

    private fun setScreenPaused(paused: Boolean) {
        if (screenPaused == paused) return
        screenPaused = paused
        val view = overlayView
        view?.paused = paused
        if (view != null) {
            view.visibility = if (paused) View.INVISIBLE else View.VISIBLE
            if (!paused) view.invalidate()
        }
        OverlayRuntime.update { it.copy(paused = paused) }
        Log.i(TAG, if (paused) "paused (screen off)" else "resumed (screen on)")
    }

    // ---------------------------------------------------------------------------------------------
    // 前台服务与通知（M1-03）
    // ---------------------------------------------------------------------------------------------

    private fun enterForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        inForeground = true
        Log.i(TAG, "entered foreground")
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW).apply {
            description = CHANNEL_DESCRIPTION
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
        Log.i(TAG, "notification channel created: $CHANNEL_ID")
    }

    private fun buildNotification(): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, flags)
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_crosshair)
            .setContentTitle("准星运行中")
            .setContentText("悬浮准星正在显示，点击返回准星工坊")
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .apply { if (launchIntent != null) setContentIntent(launchIntent) }
            .build()
    }

    companion object {
        private const val TAG = "SightCraftOverlay"

        /** 通知渠道：低优先级、静音、无角标（M1-03；渠道创建后不可删除——应用不提供删除入口，D9）。 */
        const val CHANNEL_ID = "crosshair_running"
        const val CHANNEL_NAME = "准星运行中"
        const val CHANNEL_DESCRIPTION = "悬浮准星运行时的常驻通知（低优先级，不打扰）"
        const val NOTIFICATION_ID = 1001

        /** ACTION_START：携带形状与参数启动 / 更新悬浮窗（由 [OverlayController.start] 发送）。 */
        const val ACTION_START = "com.sightcraft.core.overlay.action.START"

        const val PATH_INVALIDATE = "invalidate"
        const val PATH_UPDATE_LAYOUT = "updateViewLayout"

        /** M1-02：TYPE_APPLICATION_OVERLAY 必需的 4 个 flag（PoC-1 验证：触控穿透、不抢焦点、全屏坐标、硬件加速）。 */
        private const val WINDOW_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        private const val EXTRA_SHAPE = "shape"
        private const val EXTRA_COLOR = "color"
        private const val EXTRA_SIZE = "size"
        private const val EXTRA_THICKNESS = "thickness"
        private const val EXTRA_OUTLINE = "outline"
        private const val EXTRA_OUTLINE_COLOR = "outline_color"
        private const val EXTRA_GAP = "gap"
        private const val EXTRA_ALPHA = "alpha"
        private const val EXTRA_ROTATION = "rotation"
        private const val EXTRA_ANIMATION = "animation"
        private const val EXTRA_OFFSET_X = "offset_x_ratio"
        private const val EXTRA_OFFSET_Y = "offset_y_ratio"

        /** 当前运行中的服务实例（同进程）；未运行时为 null。 */
        @Volatile
        var activeInstance: OverlayService? = null
            private set

        private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

        /** 构造启动 Intent：首帧所需的全部形状与参数通过 extra 传入（服务被杀后由系统重建时不依赖 App 存活）。 */
        fun startIntent(
            context: Context,
            content: OverlayContent,
            offsetXRatio: Float,
            offsetYRatio: Float,
        ): Intent {
            val p = content.params
            return Intent(context, OverlayService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_SHAPE, content.shape.wireName)
                .putExtra(EXTRA_COLOR, p.color)
                .putExtra(EXTRA_SIZE, p.size)
                .putExtra(EXTRA_THICKNESS, p.thickness)
                .putExtra(EXTRA_OUTLINE, p.outline)
                .putExtra(EXTRA_OUTLINE_COLOR, p.outlineColor)
                .putExtra(EXTRA_GAP, p.gap)
                .putExtra(EXTRA_ALPHA, p.alpha)
                .putExtra(EXTRA_ROTATION, p.rotation)
                .putExtra(EXTRA_ANIMATION, p.animation.name)
                .putExtra(EXTRA_OFFSET_X, offsetXRatio)
                .putExtra(EXTRA_OFFSET_Y, offsetYRatio)
        }

        private fun Intent.toContent(): OverlayContent? {
            val shape = getStringExtra(EXTRA_SHAPE)?.let(ReticleShape::fromWireName) ?: return null
            val d = ReticleParams()
            val params = ReticleParams(
                color = getStringExtra(EXTRA_COLOR) ?: d.color,
                size = getIntExtra(EXTRA_SIZE, d.size),
                thickness = getIntExtra(EXTRA_THICKNESS, d.thickness),
                outline = getIntExtra(EXTRA_OUTLINE, d.outline),
                outlineColor = getStringExtra(EXTRA_OUTLINE_COLOR) ?: d.outlineColor,
                gap = getIntExtra(EXTRA_GAP, d.gap),
                alpha = getIntExtra(EXTRA_ALPHA, d.alpha),
                rotation = getIntExtra(EXTRA_ROTATION, d.rotation),
                animation = getStringExtra(EXTRA_ANIMATION)
                    ?.let { name -> ReticleAnimation.entries.firstOrNull { it.name == name } }
                    ?: d.animation,
            )
            return OverlayContent(shape, params)
        }

        private fun elapsedMs(startNs: Long): Float = (System.nanoTime() - startNs) / 1_000_000f

        private fun formatMs(ms: Float): String = String.format(Locale.US, "%.2f", ms)
    }
}
