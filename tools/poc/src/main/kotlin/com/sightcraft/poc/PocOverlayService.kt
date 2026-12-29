package com.sightcraft.poc

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
import android.view.Gravity
import android.view.WindowManager
import androidx.core.content.ContextCompat

/**
 * M0-01 PoC 前台服务：
 * - PoC-5：Android 14+ 以 `specialUse` 类型启动（Manifest 含子类型说明）
 * - PoC-1/2/3：管理 TYPE_APPLICATION_OVERLAY 准星窗口（仅包围盒、不带触摸），旋转 / 分辨率变化后重新居中
 * - PoC-4：每 30s 写心跳到私有日志文件，并记录亮灭屏事件，用于灭屏 10 分钟存活判定
 */
class PocOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: CrosshairOverlayView? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private val handler = Handler(Looper.getMainLooper())
    private var startedAt = 0L
    private var beats = 0

    private val heartbeat = object : Runnable {
        override fun run() {
            beats++
            val elapsed = (System.currentTimeMillis() - startedAt) / 1000
            PocLog.append(this@PocOverlayService, "heartbeat #$beats (+${elapsed}s)")
            handler.postDelayed(this, HEARTBEAT_INTERVAL_MS)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            PocLog.append(this@PocOverlayService, "screen: ${intent.action?.substringAfterLast('.')}")
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_START) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_HIDE -> removeOverlay()
            ACTION_CENTER -> centerOverlay()
            ACTION_SHOW -> showOverlay()
            else -> {
                enterForeground()
                showOverlay()
            }
        }
        return START_STICKY
    }

    private fun enterForeground() {
        if (startedAt != 0L) return
        startedAt = System.currentTimeMillis()
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("SightCraft PoC")
            .setContentText("悬浮准星测试服务运行中")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        PocState.serviceRunning.value = true
        PocLog.append(
            this,
            "service started: sdk=${Build.VERSION.SDK_INT} " +
                "fgsType=${if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) "specialUse" else "default"}",
        )
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        handler.post(heartbeat)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        PocLog.append(this, "configuration changed: orientation=${newConfig.orientation} screen=${screenSize()}")
        // PoC-3：旋转 / 折叠 / 分辨率变化后重新居中
        centerOverlay()
    }

    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = resources.displayMetrics
            metrics.widthPixels to metrics.heightPixels
        }
    }

    private fun showOverlay() {
        if (overlayView != null) return
        val box = (120 * resources.displayMetrics.density).toInt()
        val (screenW, screenH) = screenSize()
        val params = WindowManager.LayoutParams(
            box,
            box,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenW - box) / 2
            y = (screenH - box) / 2
        }
        val view = CrosshairOverlayView(this)
        try {
            windowManager.addView(view, params)
        } catch (t: Throwable) {
            PocLog.append(this, "addView failed: ${t.javaClass.simpleName}: ${t.message}")
            return
        }
        overlayView = view
        overlayParams = params
        publishGeometry(screenW, screenH)
        PocLog.append(this, "overlay shown rect=(${params.x},${params.y},${box}x$box) screen=${screenW}x$screenH")
    }

    private fun centerOverlay() {
        val view = overlayView ?: return
        val params = overlayParams ?: return
        val (screenW, screenH) = screenSize()
        params.x = (screenW - params.width) / 2
        params.y = (screenH - params.height) / 2
        windowManager.updateViewLayout(view, params)
        publishGeometry(screenW, screenH)
    }

    private fun publishGeometry(screenW: Int, screenH: Int) {
        val params = overlayParams ?: return
        PocState.overlayVisible.value = true
        PocState.overlayRect.value = listOf(params.x, params.y, params.width, params.height)
        PocState.screenSize.value = listOf(screenW, screenH)
    }

    private fun removeOverlay() {
        val view = overlayView ?: return
        runCatching { windowManager.removeView(view) }
        overlayView = null
        overlayParams = null
        PocState.overlayVisible.value = false
        PocLog.append(this, "overlay hidden")
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "PoC 测试服务", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(screenReceiver) }
        removeOverlay()
        stopForeground(STOP_FOREGROUND_REMOVE)
        PocState.serviceRunning.value = false
        PocLog.append(this, "service destroyed")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.sightcraft.poc.action.START"
        const val ACTION_STOP = "com.sightcraft.poc.action.STOP"
        const val ACTION_SHOW = "com.sightcraft.poc.action.SHOW"
        const val ACTION_HIDE = "com.sightcraft.poc.action.HIDE"
        const val ACTION_CENTER = "com.sightcraft.poc.action.CENTER"

        private const val CHANNEL_ID = "poc_overlay"
        private const val NOTIFICATION_ID = 1001
        private const val HEARTBEAT_INTERVAL_MS = 30_000L

        fun intent(context: Context, action: String): Intent =
            Intent(context, PocOverlayService::class.java).setAction(action)
    }
}
