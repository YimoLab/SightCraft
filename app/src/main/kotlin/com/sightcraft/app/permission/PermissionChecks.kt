package com.sightcraft.app.permission

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * 权限与保活页（M4-02，W7，design/permission.html）用到的系统状态读取与跳转 Intent。
 * 「显示在其他应用上层」「通知权限」由 [com.sightcraft.core.overlay.OverlayController] 提供，此处只补充电池优化与运行时通知权限。
 */
object PermissionChecks {

    /** 是否已加入电池优化白名单（`PowerManager.isIgnoringBatteryOptimizations`）。 */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val power = context.getSystemService(PowerManager::class.java) ?: return false
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** 请求加入电池优化白名单（系统弹窗，需 Manifest `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`）；无对应页面时回退到电池优化列表。 */
    fun batteryOptimizationRequestIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        )

    /** 系统「电池优化」列表（用于已忽略时让用户自行改回，或直接请求页不可用时回退）。 */
    fun batteryOptimizationSettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    /** Android 13+ 是否已授予 `POST_NOTIFICATIONS` 运行时权限（13 以下恒为 true）。 */
    fun hasNotificationRuntimePermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
}
