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
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import com.sightcraft.core.model.BallSize
import com.sightcraft.core.model.ReticleAnimation
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 悬浮准星前台服务（M1-02 悬浮窗管理 / M1-03 前台服务 / M1-04 实时更新管线 / M1-05 位置调整 / M2-01 悬浮小窗）。
 *
 * 职责：
 * - 以 `specialUse` 前台服务常驻（低优先级通知「准星运行中」），Android 14+ 显式传 `FOREGROUND_SERVICE_TYPE_SPECIAL_USE`；
 * - 准星窗口：`TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_HARDWARE_ACCELERATED`，
 *   默认居中并避让挖孔 / 系统栏；参数变化只 `invalidate()`，窗口边长变化才 `updateViewLayout`（不重建窗口）；
 * - 位置调整模式（M1-05）：临时去掉 `FLAG_NOT_TOUCHABLE` 并把窗口扩到至少 48dp 触控区（中心不变），
 *   拖动只走 `updateViewLayout`（M1-04 剩余管线的位置路径）；松手按 1dp 精度量化偏移并提交，归中恢复偏移 0；
 *   退出模式立即恢复 `FLAG_NOT_TOUCHABLE`；
 * - 悬浮小窗（M2-01）：独立可触摸 overlay 窗口，三档尺寸 / 拖动 / 松手吸边 / 最短边比例记忆 / 静置 3 秒 40% 透明 /
 *   触摸恢复 / 固定小窗位置锁 / 可关闭；与准星同时受灭屏暂停与旋转重排管理；
 * - 悬浮小窗菜单（M2-02，FR-02-03）：单击小窗展开半透明菜单（显示准星开关、我的预设横向列表点选即切换、
 *   编辑当前准星、位置调整 / 归中、打开 App、隐藏悬浮小窗、停止准星）；拖动仍走拖动路径（超过 touchSlop 才进入拖动），
 *   锁定位置时仍可单击开菜单；点菜单外空白处（ACTION_OUTSIDE）收起，5 秒无操作自动收起；动作结果通过
 *   [OverlayRuntime.menuEvents] 通知 App 侧持久化桥；
 * - `ACTION_SCREEN_OFF` 暂停（隐藏两个窗口），`ACTION_SCREEN_ON` / `ACTION_USER_PRESENT` 恢复；不持有 WakeLock；
 * - `onConfigurationChanged`（旋转 / 折叠 / 分辨率 / 密度变化）按当前 WindowMetrics 重算窗口尺寸与位置；
 * - 常驻通知（M2-03，FR-02-05）：显示「当前准星名 · 运行中 / 已关闭」，提供 开关 / 下一套 / 打开 App 三个动作按钮
 *   （通知与小窗菜单共用 [OverlayPresetFeed]；通知动作直接回到本服务的 `onStartCommand`，结果经
 *   [OverlayRuntime.menuEvents] 写回 DataStore）；通知权限被拒时 `startForeground` 仍可运行，由 App 侧提示恢复入口；
 * - 操作反馈（M2-04，FR-02-07）：小窗菜单每次动作按 `hapticsEnabled` 振动（View 级振动反馈，不需要 VIBRATE 权限），
 *   菜单卡片右侧显示 1.6 秒状态文案；通知栏动作以通知标题 / 按钮文案即时更新作为状态反馈；
 * - 状态写入 [OverlayRuntime.status]；失败原因写入 `lastError`（不崩溃）。
 * - 异常恢复（M4-04，FR-05-05）：最近一次生效内容 / 偏移 / 小窗配置与异常退出原因码写入 [OverlayGuard]；
 *   系统重建（`START_STICKY`，intent == null，进程内无内容）时按保活记录自重启，限频 ≤ 1 次/分钟；
 *   `ACTION_RESTART` 为手动「一键重启」（恢复通知动作，不受限频约束）；用户主动停止清除保活记录（FR-05-06 无残留、不自动恢复）。
 *
 * 进程模型：与 App 同进程，[OverlayController] 通过 [activeInstance] 直接驱动更新，避免 Intent 排队带来的额外时延。
 * 停止由 [OverlayController.stop] → `stopService`（先 [prepareExplicitStop]）或小窗菜单「停止准星」触发，
 * [onDestroy] 移除窗口、注销广播并撤掉前台通知（FR-05-06 不残留）。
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

    // ---- M1-05 位置调整 ----
    private var positionAdjusting = false
    private var adjustDragging = false
    private var adjustMoveLogged = false
    private var adjustGrabDx = 0f
    private var adjustGrabDy = 0f
    private var offsetCommitSeq = 0

    // ---- M4-04 异常恢复 ----
    private lateinit var guard: OverlayGuard

    /** 用户主动停止（[OverlayController.stop] / 小窗菜单「停止准星」）：onDestroy 清除保活记录，不记异常退出。 */
    @Volatile
    private var explicitStop = false

    // ---- M2-01 悬浮小窗 ----
    private var ballView: FloatingBallView? = null
    private var ballLayoutParams: WindowManager.LayoutParams? = null
    private var ballConfig = BallConfig()
    private var ballDragging = false
    private var ballMoveLogged = false
    private var ballGrabDx = 0f
    private var ballGrabDy = 0f
    private var ballDimmed = false
    private var ballSnapEdge: String? = null
    private var ballCommitSeq = 0
    private var ballTouchDownX = 0f
    private var ballTouchDownY = 0f
    private var ballTapCandidate = false

    // ---- M2-02 悬浮小窗菜单 / M2-03 通知栏 / M2-04 操作反馈 ----
    private var menuView: BallMenuView? = null
    private var menuLayoutParams: WindowManager.LayoutParams? = null
    private var menuOpen = false
    private var presetFeed = OverlayPresetFeed()
    private var reticleVisible = true
    private var menuDismissedAt = 0L
    private var hapticsEnabled = true

    /** 通知栏快捷控制开关（M5-04 `AppSettings.notificationEnabled`，默认开）：关闭后通知只保留前台服务必需的精简内容。 */
    private var notificationControlsEnabled = true

    private val menuAutoDismiss = Runnable {
        if (menuOpen) closeMenu("auto 5s idle")
    }

    // ---- M4-02 服务心跳（W7）：运行期间每 15 秒刷新 lastHeartbeatAtMs，「权限与保活自检」页展示 ----
    private val heartbeatRunnable = object : Runnable {
        override fun run() {
            if (lastContent == null) return
            beatHeartbeat()
            mainHandler.postDelayed(this, OverlayHeartbeat.INTERVAL_MS)
        }
    }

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
        guard = OverlayGuard(this)
        ensureChannel(this)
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
        when (intent?.action) {
            ACTION_START -> {
                val content = intent.toContent()
                if (content == null) {
                    Log.w(TAG, "start without valid content")
                    stopSelf()
                    return START_NOT_STICKY
                }
                offsetXRatio = intent.getFloatExtra(EXTRA_OFFSET_X, 0f)
                offsetYRatio = intent.getFloatExtra(EXTRA_OFFSET_Y, 0f)
                ballConfig = intent.toBallConfig()
                // ACTION_START 是一次显式开启：若准星此前被小窗菜单隐藏，重新显示（悬浮小窗保持运行）
                reticleVisible = true
                guard.clearExit()
                applyContent(content)
                return START_STICKY
            }
            ACTION_RESTART -> {
                // M4-04：恢复通知「一键重启」/ 手动重启：按保活记录恢复上次内容（不受自动重启限频约束）
                val saved = guard.launch()
                if (saved == null) {
                    Log.w(TAG, "manual restart without saved launch, stopping")
                    stopSelf()
                    return START_NOT_STICKY
                }
                applySavedLaunch(saved)
                Log.i(TAG, "manual restart from saved launch")
                return START_STICKY
            }
            ACTION_TOGGLE_RETICLE, ACTION_NEXT_PRESET -> {
                // M2-03 通知栏动作按钮：通知只在服务运行中存在，正常情况下 lastContent 必有值；
                // 若服务已被清理（残留的 PendingIntent 触发重建）则直接停止，不空转。
                if (lastContent == null) {
                    Log.w(TAG, "notification action ${intent.action} without content, stopping")
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!notificationControlsEnabled) {
                    // 关闭通知栏快捷控制后残留的 PendingIntent：忽略，不改变准星状态
                    Log.i(TAG, "notification action ${intent.action} ignored: controls disabled")
                    refreshNotification()
                    return START_STICKY
                }
                if (intent.action == ACTION_TOGGLE_RETICLE) onNotificationToggleReticle() else onNotificationNextPreset()
                return START_STICKY
            }
        }
        // 系统重建（START_STICKY 且 intent == null）：
        // - 进程内仍持有最近内容（同进程重建，如被 stopSelf 前再次拉起）→ 按原位置恢复；
        // - 全新进程（崩溃 / 被系统结束后的自重启，M4-04）→ 按保活记录恢复，限频 ≤ 1 次/分钟（FR-05-05）；
        //   无保活记录（用户已主动停止）或触发限频 → 记录原因码并停止，避免死循环耗电。
        val content = lastContent
        if (content == null) {
            val saved = guard.launch()
            if (saved == null) {
                Log.w(TAG, "restarted without content, stopping")
                stopSelf()
                return START_NOT_STICKY
            }
            val now = System.currentTimeMillis()
            if (!OverlayRecovery.canAutoRestart(now, guard.lastAutoRestartAtMs())) {
                Log.w(TAG, "auto restart rate limited (<= 1/min), stopping")
                guard.recordExit(OverlayExitReason.RATE_LIMITED, saved.content.shape.wireName, now)
                stopSelf()
                return START_NOT_STICKY
            }
            guard.markAutoRestart(now)
            applySavedLaunch(saved)
            Log.i(TAG, "auto restarted from saved launch")
            return START_STICKY
        }
        applyContent(content)
        return START_STICKY
    }

    /**
     * 按保活记录恢复（M4-04）：还原偏移 / 小窗配置 / 准星可见性，清除异常退出原因码并应用内容。
     * 手动「一键重启」（[ACTION_RESTART]）与系统重建自重启共用。
     */
    private fun applySavedLaunch(saved: SavedLaunch) {
        offsetXRatio = saved.offsetXRatio
        offsetYRatio = saved.offsetYRatio
        ballConfig = saved.ball
        reticleVisible = true
        guard.clearExit()
        applyContent(saved.content)
    }

    /** 用户主动停止前调用（[OverlayController.stop]）：onDestroy 清除保活记录、不写异常退出原因码。 */
    fun prepareExplicitStop() {
        explicitStop = true
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val view = overlayView ?: return
        val lp = layoutParams ?: return
        val area = currentArea()
        val insets = currentSafeInsets()
        // 密度可能随「显示大小」设置变化：按当前 resources 重新计算窗口边长、位置并重绘
        val side = windowSideFor(view)
        lp.width = side
        lp.height = side
        positionWindow(lp, side, area, insets)
        windowManager.updateViewLayout(view, lp)
        view.invalidate()

        val ball = ballView
        val ballLp = ballLayoutParams
        if (ball != null && ballLp != null) {
            val ballSide = ballSidePx()
            ballLp.width = ballSide
            ballLp.height = ballSide
            val point = OverlayWindowLayout.ballPosition(area, insets, ballSide, ballConfig.xRatio, ballConfig.yRatio)
            ballLp.x = point.x
            ballLp.y = point.y
            windowManager.updateViewLayout(ball, ballLp)
            ball.invalidate()
            OverlayRuntime.update {
                it.copy(
                    ballX = ballLp.x,
                    ballY = ballLp.y,
                    ballSidePx = ballSide,
                    ballXRatio = ballConfig.xRatio,
                    ballYRatio = ballConfig.yRatio,
                )
            }
            Log.i(TAG, "ball config changed -> reposition x=${ballLp.x} y=${ballLp.y} side=${ballSide}px")
        }
        // 菜单展开中：跟随小窗重新定位（否则直接收起，避免停在旧位置）
        if (menuOpen) {
            val mv = menuView
            val mlp = menuLayoutParams
            if (mv != null && mlp != null && ballLp != null) {
                val mp = OverlayWindowLayout.menuPosition(
                    area = area,
                    insets = insets,
                    menuWidthPx = mlp.width,
                    menuHeightPx = mlp.height,
                    ballX = ballLp.x,
                    ballY = ballLp.y,
                    ballSidePx = ballLp.width,
                    gapPx = menuGapPx(),
                )
                mlp.x = mp.x
                mlp.y = mp.y
                windowManager.updateViewLayout(mv, mlp)
                mv.invalidate()
            } else {
                closeMenu("config change")
            }
        }
        updateWindowStatus(lp, side)
        Log.i(TAG, "config changed -> recenter x=${lp.x} y=${lp.y} side=${side}px")
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(heartbeatRunnable)
        closeMenu("destroy")
        removeBall()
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
        positionAdjusting = false
        adjustDragging = false
        if (inForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            inForeground = false
        }
        // M4-04：用户主动停止 → 清除保活记录（不再自动恢复、无残留，FR-05-06）；
        // 运行中被意外销毁（非用户停止）→ 记录原因码 E-204，供首页横幅 / 恢复通知提示一键重启。
        if (explicitStop) {
            guard.clearLaunch()
            guard.clearExit()
        } else if (lastContent != null) {
            guard.recordExit(OverlayExitReason.DESTROYED, lastContent?.shape?.wireName)
        }
        lastContent = null
        reticleVisible = true
        presetFeed = OverlayPresetFeed()
        hapticsEnabled = true
        notificationControlsEnabled = true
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
     * - 窗口尚未添加 → 创建 View 与窗口参数并 `addView`（随后按配置显示悬浮小窗）。
     */
    internal fun applyContent(content: OverlayContent) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { applyContent(content) }
            return
        }
        val startNs = System.nanoTime()
        lastContent = content
        // M4-04：最近一次生效内容写入保活记录（崩溃 / 被系统结束后的自重启与「一键重启」依据）
        guard.saveLaunch(content, offsetXRatio, offsetYRatio, ballConfig)
        // M4-02：内容生效即记一次心跳，并确保心跳定时器在跑（首次 start / 重建 / 实时更新均覆盖）
        beatHeartbeat()
        scheduleHeartbeat()
        val view = overlayView
        if (view == null) {
            showOverlay(content, startNs)
            return
        }
        val lp = layoutParams ?: return
        view.setContent(content)
        ballView?.setContent(content)
        updateReticleVisibility()
        val side = windowSideFor(view)
        val path: String
        if (lp.width != side || lp.height != side) {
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
                lastErrorCode = null,
                lastUpdatePath = path,
                lastScheduleMs = scheduleMs,
                windowX = lp.x,
                windowY = lp.y,
                windowSidePx = side,
                positionAdjusting = positionAdjusting,
                offsetXRatio = offsetXRatio,
                offsetYRatio = offsetYRatio,
                offsetCommitSeq = offsetCommitSeq,
                reticleVisible = reticleVisible,
                menuOpen = menuOpen,
            )
        }
        refreshNotification()
        Log.i(
            TAG,
            "update shape=${content.shape.wireName} size=${content.params.size} path=$path " +
                "schedule=${formatMs(scheduleMs)}ms window=[${lp.x},${lp.y},$side]",
        )
    }

    private fun showOverlay(content: OverlayContent, startNs: Long) {
        val view = CrosshairOverlayView(this).apply {
            paused = screenPaused
            adjusting = positionAdjusting
            onAdjustTouch = ::onAdjustTouch
            onDrawLatency = { ms ->
                OverlayRuntime.update { it.copy(lastDrawMs = ms) }
                Log.i(TAG, "draw after update: ${formatMs(ms)}ms")
            }
        }
        view.setContent(content)
        val side = windowSideFor(view)
        val lp = WindowManager.LayoutParams(
            side,
            side,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            if (positionAdjusting) WINDOW_FLAGS_TOUCHABLE else WINDOW_FLAGS,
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
        view.visibility = if (screenPaused || !reticleVisible) View.INVISIBLE else View.VISIBLE
        try {
            windowManager.addView(view, lp)
        } catch (e: RuntimeException) {
            // 悬浮窗权限被回收（BadTokenException / SecurityException 等）：不崩溃，记录原因供 UI 提示
            Log.w(TAG, "addView failed", e)
            guard.recordExit(OverlayExitReason.OVERLAY_ADD_FAILED, content.shape.wireName)
            OverlayRuntime.update {
                it.copy(
                    running = true,
                    visible = false,
                    content = content,
                    lastError = "悬浮窗添加失败：请在系统设置中允许「显示在其他应用上层」后重试",
                    lastErrorCode = OverlayExitReason.OVERLAY_ADD_FAILED.code,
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
                lastErrorCode = null,
                windowX = lp.x,
                windowY = lp.y,
                windowSidePx = side,
                positionAdjusting = positionAdjusting,
                offsetXRatio = offsetXRatio,
                offsetYRatio = offsetYRatio,
                offsetCommitSeq = offsetCommitSeq,
                reticleVisible = reticleVisible,
                menuOpen = menuOpen,
            )
        }
        Log.i(TAG, "overlay shown side=${side}px x=${lp.x} y=${lp.y} adjust=$positionAdjusting")
        if (ballConfig.visible) showBall()
    }

    /** 准星窗口当前所需边长：位置调整模式（M1-05）下至少 48dp 触控区，其余情况等于内容边距。 */
    private fun windowSideFor(view: CrosshairOverlayView): Int {
        val contentSide = view.requiredSidePx()
        if (!positionAdjusting) return contentSide
        val minSide = ceil(TOUCH_TARGET_MIN_DP * resources.displayMetrics.density).toInt()
        return max(contentSide, minSide)
    }

    /** 按当前偏移比例与显示区域 / 安全区重算窗口左上角（M1-02 / M1-05）。 */
    private fun positionWindow(lp: WindowManager.LayoutParams, side: Int) {
        positionWindow(lp, side, currentArea(), currentSafeInsets())
    }

    private fun positionWindow(lp: WindowManager.LayoutParams, side: Int, area: OverlayWindowLayout.Area, insets: OverlayWindowLayout.Insets) {
        val point = OverlayWindowLayout.position(
            area = area,
            insets = insets,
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
    // M1-05 位置调整
    // ---------------------------------------------------------------------------------------------

    /** 进入 / 退出位置调整模式：临时可触摸（至少 48dp 触控区，中心不变），退出后立即恢复不可触摸。 */
    internal fun setPositionAdjustMode(enabled: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setPositionAdjustMode(enabled) }
            return
        }
        if (positionAdjusting == enabled) return
        positionAdjusting = enabled
        adjustDragging = false
        val view = overlayView
        val lp = layoutParams
        if (view == null || lp == null) {
            OverlayRuntime.update { it.copy(positionAdjusting = enabled) }
            Log.i(TAG, "position adjust ${if (enabled) "ON" else "OFF"} (no window)")
            return
        }
        view.adjusting = enabled
        menuView?.let { mv ->
            mv.positionAdjusting = enabled
            mv.invalidate()
        }
        val area = currentArea()
        val insets = currentSafeInsets()
        val centerX = lp.x + lp.width / 2f
        val centerY = lp.y + lp.height / 2f
        val side = windowSideFor(view)
        lp.width = side
        lp.height = side
        lp.flags = if (enabled) WINDOW_FLAGS_TOUCHABLE else WINDOW_FLAGS
        val point = OverlayWindowLayout.positionForCenter(area, insets, side, centerX, centerY)
        lp.x = point.x
        lp.y = point.y
        windowManager.updateViewLayout(view, lp)
        view.invalidate()
        OverlayRuntime.update {
            it.copy(
                positionAdjusting = enabled,
                windowX = lp.x,
                windowY = lp.y,
                windowSidePx = side,
                offsetXRatio = offsetXRatio,
                offsetYRatio = offsetYRatio,
            )
        }
        Log.i(
            TAG,
            "position adjust ${if (enabled) "ON" else "OFF"} side=${side}px window=[${lp.x},${lp.y}] touchable=$enabled",
        )
    }

    /** 归中：偏移比例清零并提交（M1-05「归中」按钮）。 */
    internal fun recenter() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { recenter() }
            return
        }
        val view = overlayView ?: return
        val lp = layoutParams ?: return
        offsetXRatio = 0f
        offsetYRatio = 0f
        positionWindow(lp, lp.width)
        windowManager.updateViewLayout(view, lp)
        offsetCommitSeq++
        OverlayRuntime.update {
            it.copy(
                windowX = lp.x,
                windowY = lp.y,
                windowSidePx = lp.width,
                offsetXRatio = 0f,
                offsetYRatio = 0f,
                offsetCommitSeq = offsetCommitSeq,
            )
        }
        Log.i(TAG, "recenter -> window=[${lp.x},${lp.y},${lp.width}] commit=$offsetCommitSeq")
    }

    private fun onAdjustTouch(action: Int, rawX: Float, rawY: Float) {
        if (!positionAdjusting) return
        val view = overlayView ?: return
        val lp = layoutParams ?: return
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                adjustDragging = true
                adjustMoveLogged = false
                adjustGrabDx = rawX - (lp.x + lp.width / 2f)
                adjustGrabDy = rawY - (lp.y + lp.height / 2f)
                Log.i(
                    TAG,
                    "adjust down raw=[${rawX.roundToInt()},${rawY.roundToInt()}] side=${lp.width}px",
                )
            }
            MotionEvent.ACTION_MOVE -> {
                if (!adjustDragging) return
                val area = currentArea()
                val insets = currentSafeInsets()
                val point = OverlayWindowLayout.positionForCenter(
                    area, insets, lp.width, rawX - adjustGrabDx, rawY - adjustGrabDy,
                )
                lp.x = point.x
                lp.y = point.y
                val shortest = min(area.width, area.height).coerceAtLeast(1)
                offsetXRatio = (point.x + lp.width / 2f - (area.left + area.right) / 2f) / shortest
                offsetYRatio = (point.y + lp.height / 2f - (area.top + area.bottom) / 2f) / shortest
                windowManager.updateViewLayout(view, lp)
                if (!adjustMoveLogged) {
                    adjustMoveLogged = true
                    Log.i(
                        TAG,
                        "adjust drag path=$PATH_UPDATE_LAYOUT window=[${lp.x},${lp.y},${lp.width}] " +
                            "offset=[${formatRatio(offsetXRatio)},${formatRatio(offsetYRatio)}]",
                    )
                }
                OverlayRuntime.update {
                    it.copy(
                        windowX = lp.x,
                        windowY = lp.y,
                        windowSidePx = lp.width,
                        offsetXRatio = offsetXRatio,
                        offsetYRatio = offsetYRatio,
                    )
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!adjustDragging) return
                adjustDragging = false
                commitPosition(lp, view)
            }
        }
    }

    /** 松手提交：窗口中心偏移量化到 1dp 再换算比例，按量化后的比例重置窗口位置并推进提交序号。 */
    private fun commitPosition(lp: WindowManager.LayoutParams, view: CrosshairOverlayView) {
        val area = currentArea()
        val insets = currentSafeInsets()
        val density = resources.displayMetrics.density
        val ratios = OverlayWindowLayout.ratiosForCenter(
            area, density, lp.x + lp.width / 2f, lp.y + lp.height / 2f,
        )
        offsetXRatio = ratios.x
        offsetYRatio = ratios.y
        val point = OverlayWindowLayout.position(area, insets, lp.width, offsetXRatio, offsetYRatio)
        lp.x = point.x
        lp.y = point.y
        windowManager.updateViewLayout(view, lp)
        offsetCommitSeq++
        OverlayRuntime.update {
            it.copy(
                windowX = lp.x,
                windowY = lp.y,
                windowSidePx = lp.width,
                offsetXRatio = offsetXRatio,
                offsetYRatio = offsetYRatio,
                offsetCommitSeq = offsetCommitSeq,
            )
        }
        Log.i(
            TAG,
            "adjust commit -> offset=[${formatRatio(offsetXRatio)},${formatRatio(offsetYRatio)}] " +
                "window=[${lp.x},${lp.y},${lp.width}] commit=$offsetCommitSeq",
        )
    }

    // ---------------------------------------------------------------------------------------------
    // M2-01 悬浮小窗
    // ---------------------------------------------------------------------------------------------

    internal fun setBallVisible(visible: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setBallVisible(visible) }
            return
        }
        if (ballConfig.visible == visible) {
            publishBallStatus()
            return
        }
        ballConfig = ballConfig.copy(visible = visible)
        if (!visible) {
            closeMenu("ball hidden")
            removeBall()
            publishBallStatus()
            Log.i(TAG, "ball hidden")
            return
        }
        if (overlayView != null) showBall() else publishBallStatus()
    }

    internal fun setBallSize(size: BallSize) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setBallSize(size) }
            return
        }
        if (ballConfig.size == size) return
        ballConfig = ballConfig.copy(size = size)
        refreshBallWindow(reposition = true)
        Log.i(TAG, "ball size=${size.name} (${size.sizeDp}dp)")
    }

    internal fun setBallLocked(locked: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setBallLocked(locked) }
            return
        }
        if (ballConfig.locked == locked) return
        ballConfig = ballConfig.copy(locked = locked)
        refreshBallWindow(reposition = false)
        Log.i(TAG, "ball locked=$locked")
    }

    internal fun setBallPosition(xRatio: Float, yRatio: Float) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setBallPosition(xRatio, yRatio) }
            return
        }
        ballConfig = ballConfig.copy(xRatio = xRatio, yRatio = yRatio)
        refreshBallWindow(reposition = true)
    }

    private fun ballSidePx(): Int =
        ceil(ballConfig.size.sizeDp * resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun refreshBallWindow(reposition: Boolean) {
        val view = ballView
        val lp = ballLayoutParams
        if (view == null || lp == null) {
            publishBallStatus()
            return
        }
        val side = ballSidePx()
        val sizeChanged = lp.width != side || lp.height != side
        view.sizeSpec = ballConfig.size
        view.locked = ballConfig.locked
        if (sizeChanged || reposition) {
            lp.width = side
            lp.height = side
            val point = OverlayWindowLayout.ballPosition(
                currentArea(), currentSafeInsets(), side, ballConfig.xRatio, ballConfig.yRatio,
            )
            lp.x = point.x
            lp.y = point.y
            windowManager.updateViewLayout(view, lp)
        }
        view.invalidate()
        publishBallStatus()
    }

    private fun showBall() {
        if (ballView != null) return
        val view = FloatingBallView(this).apply {
            sizeSpec = ballConfig.size
            locked = ballConfig.locked
            onTouch = ::onBallTouch
            onDimChanged = { dimmed ->
                ballDimmed = dimmed
                OverlayRuntime.update { it.copy(ballDimmed = dimmed) }
                Log.i(
                    TAG,
                    if (dimmed) "ball idle 3s -> dimmed alpha=${FloatingBallView.DIM_ALPHA}"
                    else "ball touched -> awake alpha=1.0",
                )
            }
            lastContent?.let { setContent(it) }
            setPaused(screenPaused)
        }
        val side = ballSidePx()
        val lp = WindowManager.LayoutParams(
            side,
            side,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            BALL_WINDOW_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 1f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val point = OverlayWindowLayout.ballPosition(
            currentArea(), currentSafeInsets(), side, ballConfig.xRatio, ballConfig.yRatio,
        )
        lp.x = point.x
        lp.y = point.y
        try {
            windowManager.addView(view, lp)
        } catch (e: RuntimeException) {
            Log.w(TAG, "ball addView failed", e)
            guard.recordExit(OverlayExitReason.BALL_ADD_FAILED, lastContent?.shape?.wireName)
            OverlayRuntime.update {
                it.copy(
                    lastError = "悬浮小窗添加失败：请检查「显示在其他应用上层」权限",
                    lastErrorCode = OverlayExitReason.BALL_ADD_FAILED.code,
                )
            }
            return
        }
        ballView = view
        ballLayoutParams = lp
        ballDragging = false
        ballTapCandidate = false
        ballDimmed = false
        ballSnapEdge = null
        view.visibility = if (screenPaused) View.INVISIBLE else View.VISIBLE
        if (!screenPaused) view.scheduleIdleDim()
        publishBallStatus()
        Log.i(
            TAG,
            "ball shown side=${side}px x=${lp.x} y=${lp.y} size=${ballConfig.size} locked=${ballConfig.locked}",
        )
    }

    private fun removeBall() {
        closeMenu("ball removed")
        ballView?.let { view ->
            view.cancelIdleDim()
            runCatching { windowManager.removeViewImmediate(view) }
                .onFailure { Log.w(TAG, "ball removeView failed", it) }
        }
        ballView = null
        ballLayoutParams = null
        ballDragging = false
        ballDimmed = false
        ballSnapEdge = null
    }

    private fun publishBallStatus() {
        val view = ballView
        val lp = ballLayoutParams
        OverlayRuntime.update {
            it.copy(
                ballVisible = view != null,
                ballX = lp?.x ?: 0,
                ballY = lp?.y ?: 0,
                ballSidePx = lp?.width ?: 0,
                ballDimmed = ballDimmed,
                ballLocked = ballConfig.locked,
                ballDragging = ballDragging,
                ballSnapEdge = ballSnapEdge,
                ballXRatio = ballConfig.xRatio,
                ballYRatio = ballConfig.yRatio,
                ballCommitSeq = ballCommitSeq,
            )
        }
    }

    private fun onBallTouch(action: Int, rawX: Float, rawY: Float) {
        val view = ballView ?: return
        val lp = ballLayoutParams ?: return
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                // M2-02：单击开/关菜单，移动超过 touchSlop 才进入拖动；锁定位置时只禁用拖动，单击仍可开菜单
                ballTouchDownX = rawX
                ballTouchDownY = rawY
                ballGrabDx = rawX - (lp.x + lp.width / 2f)
                ballGrabDy = rawY - (lp.y + lp.height / 2f)
                ballTapCandidate = true
                ballMoveLogged = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!ballDragging) {
                    if (!ballTapCandidate || ballConfig.locked) return
                    val slop = ViewConfiguration.get(this).scaledTouchSlop
                    val dx = rawX - ballTouchDownX
                    val dy = rawY - ballTouchDownY
                    if (dx * dx + dy * dy <= slop * slop) return
                    ballDragging = true
                    ballTapCandidate = false
                    if (menuOpen) closeMenu("ball drag")
                    OverlayRuntime.update { it.copy(ballDragging = true) }
                }
                val area = currentArea()
                val insets = currentSafeInsets()
                val point = OverlayWindowLayout.positionForCenter(
                    area, insets, lp.width, rawX - ballGrabDx, rawY - ballGrabDy,
                )
                lp.x = point.x
                lp.y = point.y
                windowManager.updateViewLayout(view, lp)
                val shortest = min(area.width, area.height).coerceAtLeast(1)
                val rx = (point.x + lp.width / 2f - (area.left + area.right) / 2f) / shortest
                val ry = (point.y + lp.height / 2f - (area.top + area.bottom) / 2f) / shortest
                if (!ballMoveLogged) {
                    ballMoveLogged = true
                    Log.i(TAG, "ball drag path=$PATH_UPDATE_LAYOUT window=[${lp.x},${lp.y},${lp.width}]")
                }
                OverlayRuntime.update {
                    it.copy(
                        ballX = lp.x,
                        ballY = lp.y,
                        ballSidePx = lp.width,
                        ballXRatio = rx,
                        ballYRatio = ry,
                        ballDragging = true,
                    )
                }
            }
            MotionEvent.ACTION_UP -> {
                if (ballDragging) {
                    ballDragging = false
                    ballTapCandidate = false
                    snapBallAfterDrag(view, lp)
                } else if (ballTapCandidate) {
                    ballTapCandidate = false
                    onBallTap()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                if (ballDragging) {
                    ballDragging = false
                    snapBallAfterDrag(view, lp)
                }
                ballTapCandidate = false
            }
        }
    }

    private fun onBallTap() {
        if (menuOpen) {
            closeMenu("ball tap")
            return
        }
        // 点菜单外空白处时，ACTION_OUTSIDE 先收起菜单；若这一下正好点在悬浮小窗上，不把同一次点击重新当成「展开」
        val sinceDismiss = SystemClock.uptimeMillis() - menuDismissedAt
        if (sinceDismiss in 0 until TAP_REOPEN_GUARD_MS) {
            Log.i(TAG, "ball tap ignored: menu just dismissed by outside touch")
            return
        }
        Log.i(TAG, "ball tap -> toggle menu locked=${ballConfig.locked}")
        openMenu()
    }

    /** 小窗松手：吸附最近的安全区边缘，按 1dp 量化比例记忆并推进提交序号。 */
    private fun snapBallAfterDrag(view: FloatingBallView, lp: WindowManager.LayoutParams) {
        val area = currentArea()
        val insets = currentSafeInsets()
        val density = resources.displayMetrics.density
        val snap = OverlayWindowLayout.snapBall(
            area, insets, lp.width, lp.x + lp.width / 2f, lp.y + lp.height / 2f,
        )
        val ratios = OverlayWindowLayout.ratiosForCenter(area, density, snap.centerX, snap.centerY)
        ballConfig = ballConfig.copy(xRatio = ratios.x, yRatio = ratios.y)
        val point = OverlayWindowLayout.ballPosition(area, insets, lp.width, ratios.x, ratios.y)
        lp.x = point.x
        lp.y = point.y
        windowManager.updateViewLayout(view, lp)
        ballSnapEdge = snap.edge.name
        ballCommitSeq++
        publishBallStatus()
        view.scheduleIdleDim()
        Log.i(
            TAG,
            "ball snap edge=${snap.edge} window=[${lp.x},${lp.y},${lp.width}] " +
                "ratios=[${formatRatio(ratios.x)},${formatRatio(ratios.y)}] commit=$ballCommitSeq",
        )
    }

    // ---------------------------------------------------------------------------------------------
    // M2-02 悬浮小窗菜单
    // ---------------------------------------------------------------------------------------------

    /** 更新小窗菜单「我的预设」与当前选中项、通知栏标题（M2-02 / M2-03；App 侧预设 / 状态变化时调用）。 */
    internal fun setPresetFeed(feed: OverlayPresetFeed) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setPresetFeed(feed) }
            return
        }
        presetFeed = feed
        menuView?.let { view ->
            view.presets = feed.presets
            view.activePresetId = feed.activePresetId
        }
        refreshNotification()
    }

    /** 操作反馈振动开关（M2-04）：只影响悬浮小窗菜单的动作反馈，不影响通知栏动作。 */
    internal fun setHapticsEnabled(enabled: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setHapticsEnabled(enabled) }
            return
        }
        hapticsEnabled = enabled
        menuView?.hapticsEnabled = enabled
        Log.i(TAG, "haptics enabled=$enabled")
    }

    /**
     * 常驻通知的快捷控制开关（M5-04 设置页 `AppSettings.notificationEnabled`）：
     * 关闭后 [buildNotification] 使用 [OverlayNotification.text] 的精简文案且不添加动作按钮
     * （前台服务仍保留低优先级常驻通知，点击通知本体仍可打开 App）；开启后恢复 W6 的三按钮通知。
     */
    internal fun setNotificationControlsEnabled(enabled: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setNotificationControlsEnabled(enabled) }
            return
        }
        if (notificationControlsEnabled == enabled) return
        notificationControlsEnabled = enabled
        refreshNotification()
        Log.i(TAG, "notification controls enabled=$enabled")
    }

    /** 显示 / 隐藏准星（小窗菜单「显示准星」开关）：不停止服务、不隐藏小窗、不撤通知。 */
    internal fun setReticleVisible(visible: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setReticleVisible(visible) }
            return
        }
        if (reticleVisible == visible) {
            menuView?.let { it.reticleVisible = visible }
            return
        }
        reticleVisible = visible
        if (!visible && positionAdjusting) setPositionAdjustMode(false)
        updateReticleVisibility()
        OverlayRuntime.update { it.copy(reticleVisible = visible) }
        menuView?.let { view ->
            view.reticleVisible = visible
            view.invalidate()
        }
        refreshNotification()
        Log.i(TAG, "reticle visible=$visible")
    }

    private fun updateReticleVisibility() {
        val view = overlayView ?: return
        val show = !screenPaused && reticleVisible
        view.visibility = if (show) View.VISIBLE else View.INVISIBLE
        if (show) view.invalidate()
    }

    private fun menuGapPx(): Int = ceil(MENU_GAP_DP * resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun openMenu() {
        if (menuOpen) return
        val ballLp = ballLayoutParams ?: return
        if (ballView == null || overlayView == null) return
        val d = resources.displayMetrics.density
        val widthPx = BallMenuView.widthPx(d)
        val heightPx = BallMenuView.heightPx(d)
        val view = BallMenuView(this).apply {
            presets = presetFeed.presets
            activePresetId = presetFeed.activePresetId
            // 显式限定外层 Service 字段：apply 接收者同名属性会遮蔽 Service 属性
            reticleVisible = this@OverlayService.reticleVisible
            positionAdjusting = this@OverlayService.positionAdjusting
            hapticsEnabled = this@OverlayService.hapticsEnabled
            onAction = ::onMenuAction
            onUserActivity = ::resetMenuAutoDismiss
            onOutsideTouch = ::onMenuOutsideTouch
        }
        val lp = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            MENU_WINDOW_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 1f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val point = OverlayWindowLayout.menuPosition(
            area = currentArea(),
            insets = currentSafeInsets(),
            menuWidthPx = widthPx,
            menuHeightPx = heightPx,
            ballX = ballLp.x,
            ballY = ballLp.y,
            ballSidePx = ballLp.width,
            gapPx = menuGapPx(),
        )
        lp.x = point.x
        lp.y = point.y
        try {
            windowManager.addView(view, lp)
        } catch (e: RuntimeException) {
            Log.w(TAG, "menu addView failed", e)
            return
        }
        menuView = view
        menuLayoutParams = lp
        menuOpen = true
        OverlayRuntime.update { it.copy(menuOpen = true) }
        resetMenuAutoDismiss()
        Log.i(
            TAG,
            "menu opened x=${lp.x} y=${lp.y} size=[${lp.width},${lp.height}] presets=${presetFeed.presets.size}",
        )
    }

    private fun closeMenu(reason: String) {
        if (!menuOpen && menuView == null) return
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { closeMenu(reason) }
            return
        }
        mainHandler.removeCallbacks(menuAutoDismiss)
        val view = menuView
        if (view != null) {
            runCatching { windowManager.removeViewImmediate(view) }
                .onFailure { Log.w(TAG, "menu removeView failed", it) }
        }
        menuView = null
        menuLayoutParams = null
        menuOpen = false
        OverlayRuntime.update { it.copy(menuOpen = false) }
        Log.i(TAG, "menu closed reason=$reason")
    }

    /** 菜单内任意触摸：重置 5 秒自动收起计时（FR-02-03）。 */
    private fun resetMenuAutoDismiss() {
        mainHandler.removeCallbacks(menuAutoDismiss)
        if (menuOpen) mainHandler.postDelayed(menuAutoDismiss, MENU_AUTO_DISMISS_MS)
    }

    /** 点击菜单外空白处：收起菜单（记录时间，避免同一次点击落在小窗上又把菜单打开）。 */
    private fun onMenuOutsideTouch() {
        menuDismissedAt = SystemClock.uptimeMillis()
        mainHandler.post { closeMenu("outside touch") }
    }

    private fun onMenuAction(action: BallMenuAction) {
        when (action) {
            BallMenuAction.ToggleReticle -> {
                val next = !reticleVisible
                setReticleVisible(next)
                OverlayRuntime.emitMenuEvent(OverlayMenuEvent.ReticleVisibilityChanged(next))
                menuView?.showStatus(if (next) "已显示准星" else "已关闭准星")
                Log.i(TAG, "menu toggle reticle -> $next")
            }
            is BallMenuAction.SelectPreset -> {
                val preset = selectPreset(action.presetId)
                if (preset != null) menuView?.showStatus("已切换 · ${preset.name}")
            }
            BallMenuAction.EditCurrent -> {
                closeMenu("edit")
                launchApp(openEditor = true)
            }
            BallMenuAction.TogglePositionAdjust -> {
                setPositionAdjustMode(!positionAdjusting)
                menuView?.showStatus(if (positionAdjusting) "已进入位置调整" else "已退出位置调整")
                resetMenuAutoDismiss()
                Log.i(TAG, "menu position adjust -> $positionAdjusting")
            }
            BallMenuAction.Recenter -> {
                recenter()
                menuView?.showStatus("已归中")
                resetMenuAutoDismiss()
            }
            BallMenuAction.OpenApp -> {
                closeMenu("open app")
                launchApp(openEditor = false)
            }
            BallMenuAction.HideBall -> {
                closeMenu("hide ball")
                setBallVisible(false)
                OverlayRuntime.emitMenuEvent(OverlayMenuEvent.BallHidden)
                Log.i(TAG, "menu hide ball")
            }
            BallMenuAction.Stop -> {
                closeMenu("stop")
                explicitStop = true
                OverlayRuntime.emitMenuEvent(OverlayMenuEvent.StopRequested)
                Log.i(TAG, "menu stop")
                stopSelf()
            }
        }
    }

    /**
     * 切换当前预设（小窗菜单点选 / 通知栏「下一套」共用，M2-02 / M2-03）：
     * 实时切换准星内容（只重绘窗口）、同步菜单高亮与通知栏标题，并发出 [OverlayMenuEvent.PresetSelected] 供 App 侧落盘。
     */
    private fun selectPreset(presetId: String): OverlayPreset? {
        val preset = presetFeed.presets.firstOrNull { it.id == presetId } ?: return null
        presetFeed = presetFeed.copy(activePresetId = preset.id, activePresetName = preset.name)
        menuView?.let { view ->
            view.activePresetId = preset.id
            view.invalidate()
        }
        applyContent(preset.content)
        OverlayRuntime.emitMenuEvent(OverlayMenuEvent.PresetSelected(preset.id))
        refreshNotification()
        Log.i(TAG, "preset selected id=${preset.id} name=${preset.name} from=${if (menuOpen) "menu" else "notification"}")
        return preset
    }

    /** 从悬浮层打开 App（同进程直接拉起 MainActivity）；[openEditor] 时携带路由 extra 直达编辑页。 */
    private fun launchApp(openEditor: Boolean) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (openEditor) putExtra(EXTRA_OPEN_ROUTE, ROUTE_EDITOR)
        }
        if (intent == null) {
            Log.w(TAG, "launch app failed: no launch intent")
            return
        }
        runCatching { startActivity(intent) }
            .onFailure { Log.w(TAG, "launch app failed", it) }
    }

    // ---------------------------------------------------------------------------------------------
    // 灭屏暂停 / 亮屏恢复（不持有 WakeLock）
    // ---------------------------------------------------------------------------------------------

    private fun setScreenPaused(paused: Boolean) {
        if (screenPaused == paused) return
        screenPaused = paused
        if (paused) closeMenu("screen off")
        val view = overlayView
        if (view != null) {
            view.paused = paused
            val showReticle = !paused && reticleVisible
            view.visibility = if (showReticle) View.VISIBLE else View.INVISIBLE
            if (showReticle) view.invalidate()
        }
        val ball = ballView
        if (ball != null) {
            ball.setPaused(paused)
            ball.visibility = if (paused) View.INVISIBLE else View.VISIBLE
            if (!paused) ball.invalidate()
        }
        OverlayRuntime.update { it.copy(paused = paused) }
        refreshNotification()
        Log.i(TAG, if (paused) "paused (screen off)" else "resumed (screen on)")
    }

    // ---------------------------------------------------------------------------------------------
    // 前台服务与通知（M1-03 / M2-03）
    // ---------------------------------------------------------------------------------------------

    /** 记录一次服务心跳（M4-02，W7）：主线程写入 `OverlayStatus.lastHeartbeatAtMs`。 */
    private fun beatHeartbeat() {
        val now = SystemClock.elapsedRealtime()
        OverlayRuntime.update { it.copy(lastHeartbeatAtMs = now) }
    }

    /** 重置心跳定时器（M4-02，W7）：[OverlayHeartbeat.INTERVAL_MS] 后再次记录。 */
    private fun scheduleHeartbeat() {
        mainHandler.removeCallbacks(heartbeatRunnable)
        mainHandler.postDelayed(heartbeatRunnable, OverlayHeartbeat.INTERVAL_MS)
    }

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

    /** 运行中刷新常驻通知（M2-03）：状态 / 预设名 / 显隐变化后由服务内部调用；低优先级 + onlyAlertOnce，静默更新。 */
    private fun refreshNotification() {
        if (!inForeground) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification()) }
            .onFailure { Log.w(TAG, "notify failed", it) }
    }

    private fun ensureChannel() {
        ensureChannel(this)
    }

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, OverlayService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * 常驻通知（M2-03，FR-02-05，D9）：标题「当前准星名 · 运行中 / 已关闭」，正文随显隐 / 锁屏暂停变化；
     * 动作按钮：开关（关闭准星 / 开启准星）、下一套（我的预设循环）、打开 App。点击通知本体同样打开 App。
     * M5-04：设置页关闭「常驻通知」快捷控制后（[notificationControlsEnabled] = false）改为精简文案且不添加动作按钮。
     */
    private fun buildNotification(): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, REQUEST_CODE_OPEN_APP, it, flags)
        }
        val name = OverlayNotification.displayName(presetFeed)
        val text = OverlayNotification.text(name, reticleVisible, screenPaused, notificationControlsEnabled)
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_crosshair)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_SERVICE)
        if (launchIntent != null) {
            builder.setContentIntent(launchIntent)
        }
        if (notificationControlsEnabled) {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_notif_toggle),
                    OverlayNotification.toggleActionLabel(reticleVisible),
                    serviceActionIntent(ACTION_TOGGLE_RETICLE, REQUEST_CODE_TOGGLE),
                ).build(),
            )
            if (presetFeed.presets.isNotEmpty()) {
                builder.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_notif_next),
                        OverlayNotification.ACTION_NEXT_LABEL,
                        serviceActionIntent(ACTION_NEXT_PRESET, REQUEST_CODE_NEXT),
                    ).build(),
                )
            }
            if (launchIntent != null) {
                builder.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_notif_open),
                        OverlayNotification.ACTION_OPEN_APP_LABEL,
                        launchIntent,
                    ).build(),
                )
            }
        }
        return builder.build()
    }

    // ---- M2-03 通知栏动作（经 PendingIntent.getService 回到主线程 onStartCommand） ----

    /** 通知栏「开关」：等同小窗菜单「显示准星」开关（只切换准星显隐，服务 / 小窗 / 通知保持）。 */
    private fun onNotificationToggleReticle() {
        val next = !reticleVisible
        setReticleVisible(next)
        OverlayRuntime.emitMenuEvent(OverlayMenuEvent.ReticleVisibilityChanged(next))
        refreshNotification()
        Log.i(TAG, "notification toggle reticle -> $next")
    }

    /** 通知栏「下一套」：按「我的预设」顺序循环切换，实时更新准星、菜单高亮、通知标题并发出落盘事件。 */
    private fun onNotificationNextPreset() {
        val next = OverlayNotification.nextPreset(presetFeed.presets, presetFeed.activePresetId)
        if (next == null) {
            Log.i(TAG, "notification next preset ignored: no presets")
            return
        }
        selectPreset(next.id)
        Log.i(TAG, "notification next preset -> id=${next.id} name=${next.name}")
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

        /** ACTION_RESTART：按保活记录恢复上一次准星（M4-04 恢复通知「一键重启」，不受自动重启限频约束）。 */
        const val ACTION_RESTART = "com.sightcraft.core.overlay.action.RESTART"

        const val PATH_INVALIDATE = "invalidate"
        const val PATH_UPDATE_LAYOUT = "updateViewLayout"

        /** 位置调整模式的触控区最小边长（dp）：满足可点击区域 ≥ 48dp 的无障碍要求（M1-05）。 */
        private const val TOUCH_TARGET_MIN_DP = 48f

        /** M1-02：TYPE_APPLICATION_OVERLAY 默认 4 个 flag（PoC-1 验证：触控穿透、不抢焦点、全屏坐标、硬件加速）。 */
        private const val WINDOW_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        /** M1-05：位置调整模式下临时去掉 FLAG_NOT_TOUCHABLE；其余 flag 与 [WINDOW_FLAGS] 一致。 */
        private const val WINDOW_FLAGS_TOUCHABLE = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        /** M2-01：悬浮小窗可触摸、不抢焦点、全屏坐标、硬件加速。 */
        private const val BALL_WINDOW_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        /**
         * M2-02：悬浮小窗菜单可触摸、不抢焦点、全屏坐标、硬件加速 + 监听窗口外触摸。
         * 不抢焦点 → 触摸不落在菜单上的部分继续传给下层（游戏操作不被打断），同时以 ACTION_OUTSIDE 通知本窗口收起菜单。
         */
        private const val MENU_WINDOW_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        /** M2-02：菜单无操作自动收起时长（FR-02-03：5 秒）。 */
        private const val MENU_AUTO_DISMISS_MS = 5_000L

        /** M2-02：菜单与小窗之间的间距（dp）。 */
        private const val MENU_GAP_DP = 8f

        /** M2-02：菜单刚被空白处点击收起后的防重开窗口（ms）。 */
        private const val TAP_REOPEN_GUARD_MS = 300L

        /** 悬浮小窗「编辑当前准星」/ 打开 App 拉起 MainActivity 时的路由 extra 与取值。 */
        const val EXTRA_OPEN_ROUTE = "com.sightcraft.core.overlay.extra.OPEN_ROUTE"
        const val ROUTE_EDITOR = "editor"

        /** M2-03 通知栏动作：开关（显示 / 隐藏准星）与下一套预设（服务自己处理，不经过 App UI）。 */
        const val ACTION_TOGGLE_RETICLE = "com.sightcraft.core.overlay.action.TOGGLE_RETICLE"
        const val ACTION_NEXT_PRESET = "com.sightcraft.core.overlay.action.NEXT_PRESET"

        private const val REQUEST_CODE_TOGGLE = 1
        private const val REQUEST_CODE_NEXT = 2
        private const val REQUEST_CODE_OPEN_APP = 3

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
        private const val EXTRA_BALL_VISIBLE = "ball_visible"
        private const val EXTRA_BALL_SIZE = "ball_size"
        private const val EXTRA_BALL_LOCKED = "ball_locked"
        private const val EXTRA_BALL_X = "ball_x_ratio"
        private const val EXTRA_BALL_Y = "ball_y_ratio"

        /** 当前运行中的服务实例（同进程）；未运行时为 null。 */
        @Volatile
        var activeInstance: OverlayService? = null
            private set

        private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

        /** 创建低优先级「准星运行中」通知渠道（M1-03；前台服务与恢复通知共用；已存在则跳过）。 */
        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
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

        /** 构造启动 Intent：首帧所需的全部形状、参数、偏移与小窗配置通过 extra 传入（服务被杀后由系统重建时不依赖 App 存活）。 */
        fun startIntent(
            context: Context,
            content: OverlayContent,
            offsetXRatio: Float,
            offsetYRatio: Float,
            ball: BallConfig = BallConfig(),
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
                .putExtra(EXTRA_BALL_VISIBLE, ball.visible)
                .putExtra(EXTRA_BALL_SIZE, ball.size.name)
                .putExtra(EXTRA_BALL_LOCKED, ball.locked)
                .putExtra(EXTRA_BALL_X, ball.xRatio)
                .putExtra(EXTRA_BALL_Y, ball.yRatio)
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

        private fun Intent.toBallConfig(): BallConfig {
            val d = BallConfig()
            return BallConfig(
                visible = getBooleanExtra(EXTRA_BALL_VISIBLE, d.visible),
                size = BallSize.fromNameOrNull(getStringExtra(EXTRA_BALL_SIZE)) ?: d.size,
                locked = getBooleanExtra(EXTRA_BALL_LOCKED, d.locked),
                xRatio = getFloatExtra(EXTRA_BALL_X, d.xRatio),
                yRatio = getFloatExtra(EXTRA_BALL_Y, d.yRatio),
            )
        }

        private fun elapsedMs(startNs: Long): Float = (System.nanoTime() - startNs) / 1_000_000f

        private fun formatMs(ms: Float): String = String.format(Locale.US, "%.2f", ms)

        private fun formatRatio(value: Float): String = String.format(Locale.US, "%.4f", value)
    }
}
