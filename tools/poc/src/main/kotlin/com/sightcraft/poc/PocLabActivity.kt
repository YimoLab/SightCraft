package com.sightcraft.poc

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

/** M0-01 PoC 实验室页面（测试包 com.sightcraft.poc，不进入正式包）。 */
class PocLabActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PocTheme { PocLabScreen() } }
    }
}

@Composable
private fun PocTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFFF6A1F),
            onPrimary = Color(0xFF190B03),
            background = Color(0xFF0A101A),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF121A28),
            onSurface = Color(0xFFF1F5F9),
        ),
        content = content,
    )
}

@Composable
private fun PocLabScreen() {
    val context = LocalContext.current
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notificationsGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    val serviceRunning by PocState.serviceRunning.collectAsState()
    val overlayVisible by PocState.overlayVisible.collectAsState()
    val overlayRect by PocState.overlayRect.collectAsState()
    val screenSize by PocState.screenSize.collectAsState()
    var logText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            overlayGranted = Settings.canDrawOverlays(context)
            notificationsGranted = hasNotificationPermission(context)
            logText = PocLog.read(context).lines().takeLast(12).joinToString("\n")
            delay(1000)
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> notificationsGranted = granted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A101A))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "SightCraft PoC 实验室（M0-01）",
            color = Color(0xFFFF6A1F),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "设备：${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）",
            color = Color(0xFF93A3B8),
            fontSize = 12.sp,
        )

        StatusLine("悬浮窗权限 SYSTEM_ALERT_WINDOW", overlayGranted)
        StatusLine("通知权限 POST_NOTIFICATIONS", notificationsGranted)
        StatusLine("前台服务运行中（specialUse）", serviceRunning)
        StatusLine("准星悬浮窗显示中", overlayVisible)
        Text(
            "屏幕 ${screenSize[0]}x${screenSize[1]} px · 准星窗口 [x,y,w,h]=$overlayRect",
            color = Color(0xFFC6D0DD),
            fontSize = 12.sp,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
            ) { Text("去授权悬浮窗", fontSize = 13.sp) }
            Button(
                onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                modifier = Modifier.weight(1f),
            ) { Text("请求通知权限", fontSize = 13.sp) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    ContextCompat.startForegroundService(
                        context,
                        PocOverlayService.intent(context, PocOverlayService.ACTION_START),
                    )
                },
                enabled = overlayGranted,
                modifier = Modifier.weight(1f),
            ) { Text("启动服务 + 显示准星", fontSize = 13.sp) }
            Button(
                onClick = { context.startService(PocOverlayService.intent(context, PocOverlayService.ACTION_STOP)) },
                enabled = serviceRunning,
                modifier = Modifier.weight(1f),
            ) { Text("停止服务", fontSize = 13.sp) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { context.startService(PocOverlayService.intent(context, PocOverlayService.ACTION_SHOW)) },
                enabled = serviceRunning,
                modifier = Modifier.weight(1f),
            ) { Text("显示准星", fontSize = 13.sp) }
            OutlinedButton(
                onClick = { context.startService(PocOverlayService.intent(context, PocOverlayService.ACTION_HIDE)) },
                enabled = serviceRunning,
                modifier = Modifier.weight(1f),
            ) { Text("隐藏准星", fontSize = 13.sp) }
            OutlinedButton(
                onClick = { context.startService(PocOverlayService.intent(context, PocOverlayService.ACTION_CENTER)) },
                enabled = serviceRunning,
                modifier = Modifier.weight(1f),
            ) { Text("归中", fontSize = 13.sp) }
        }

        Text(
            "触摸穿透（PoC-1/2）：在下方区域滑动、双指缩放；即使准星窗口压在下方区域上，事件也应正常到达。",
            color = Color(0xFF93A3B8),
            fontSize = 12.sp,
        )
        TouchTestArea(Modifier.fillMaxWidth().height(220.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                PocLog.clear(context)
                logText = ""
            }) { Text("清空日志", fontSize = 12.sp) }
            TextButton(onClick = { logText = PocLog.read(context).lines().takeLast(12).joinToString("\n") }) {
                Text("刷新日志", fontSize = 12.sp)
            }
        }
        Text(
            logText.ifEmpty { "（无日志）" },
            color = Color(0xFF7C8DA4),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun StatusLine(label: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(if (ok) Color(0xFF3DDC84) else Color(0xFFFF5D5D)),
        )
        Text("$label：${if (ok) "是" else "否"}", color = Color(0xFFF1F5F9), fontSize = 13.sp)
    }
}

@Composable
private fun TouchTestArea(modifier: Modifier = Modifier) {
    var eventCount by remember { mutableIntStateOf(0) }
    var maxPointers by remember { mutableIntStateOf(0) }
    var lastPointerCount by remember { mutableIntStateOf(0) }
    val positions = remember { mutableStateListOf<Offset>() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1A2435))
            .border(1.dp, Color(0xFF2E3F5C), RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        eventCount++
                        val pressed = event.changes.filter { it.pressed }
                        lastPointerCount = pressed.size
                        if (pressed.size > maxPointers) maxPointers = pressed.size
                        positions.clear()
                        pressed.forEach { positions.add(it.position) }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            positions.forEach { pos ->
                drawCircle(color = Color(0x5535D0E0), radius = 48f, center = pos)
                drawCircle(color = Color(0xFF35D0E0), radius = 10f, center = pos)
            }
        }
        Text(
            "触摸事件 $eventCount · 当前触点数 $lastPointerCount · 最大触点数 $maxPointers",
            color = Color(0xFFF1F5F9),
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(8.dp),
        )
    }
}

private fun hasNotificationPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
