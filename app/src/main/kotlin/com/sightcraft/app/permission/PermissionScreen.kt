package com.sightcraft.app.permission

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.analytics.Analytics
import com.sightcraft.app.presets.PresetActions
import com.sightcraft.core.designsystem.component.ScBadge
import com.sightcraft.core.designsystem.component.ScBadgeTone
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonSize
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScSwitch
import com.sightcraft.core.designsystem.component.ScTopBar
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.Preset
import com.sightcraft.core.overlay.NotificationAccess
import com.sightcraft.core.overlay.OverlayHeartbeat
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 权限与保活页（W7 / M4-02，design/permission.html，PRD FR-05-01 / FR-05-04）。
 *
 * - 总览卡片：按「显示在其他应用上层」真实授权状态显示「悬浮层已就绪」/「悬浮层已暂停」；
 * - 核心权限（3 项本地开关）：显示在其他应用上层 / 忽略电池优化 / 通知权限——开关只反映系统真实状态，
 *   点击跳转对应的系统授权页（悬浮窗页、电池优化弹窗、通知设置或 Android 13+ 运行时通知权限弹窗），
 *   从系统页返回时重新读取状态并记录 `permission_grant_result`（`overlay / battery / notification`）；
 * - 后台保活自检：前台服务（`OverlayStatus.running`）、悬浮窗通道（权限）、最近一次心跳（[OverlayHeartbeat]，
 *   服务每 15s 更新，60s 内视为新鲜）、自启动权限（各厂商系统不同，仅提示「未设置 · 可选」）；
 *   「重新检测」模拟检查过程后刷新全部状态并给出结论；自启动权限不做跳转、不做强制（PRD FR-05-04）；
 * - 隐私说明卡片（不读取画面与文字、不收集账号/设备信息、数据仅存本机）；
 * - 首启引导进入时（[fromOnboarding]）：底部显示「稍后再说 / 开启悬浮层」；点击「开启悬浮层」时若尚未授权则跳系统授权页，
 *   返回后自动以默认准星（当前预设 → 红点圈）开启悬浮层并回到首页；已授权则直接开启。
 *   开启成功 / 稍后再说 / 顶栏「完成」都会把 `AppSettings.onboardingCompleted` 置为 true（AC-12：清除数据回到初始引导）。
 */
@Composable
fun PermissionRoute(
    container: AppContainer,
    fromOnboarding: Boolean,
    onBack: () -> Unit,
    onComplete: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = SightCraftTheme.colors
    val controller = container.overlayController
    val repository = container.stateRepository
    val overlayStatus by controller.status.collectAsStateWithLifecycle()

    var overlayGranted by remember { mutableStateOf(controller.canDrawOverlays()) }
    var batteryIgnored by remember { mutableStateOf(PermissionChecks.isIgnoringBatteryOptimizations(context)) }
    var notificationAccess by remember { mutableStateOf(controller.notificationAccess()) }
    var notificationPermissionAsked by rememberSaveable { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingAutoEnable by rememberSaveable { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var checkMessage by remember { mutableStateOf<String?>(null) }
    var checkMessageOk by remember { mutableStateOf(true) }
    var nowMs by remember { mutableStateOf(SystemClock.elapsedRealtime()) }

    fun refreshAll() {
        overlayGranted = controller.canDrawOverlays()
        batteryIgnored = PermissionChecks.isIgnoringBatteryOptimizations(context)
        notificationAccess = controller.notificationAccess()
    }

    fun openSystem(intent: Intent): Boolean = runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    fun openOverlaySettings(autoEnable: Boolean) {
        pending = Analytics.PERMISSION_OVERLAY
        pendingAutoEnable = autoEnable
        if (!openSystem(controller.overlayPermissionIntent())) {
            pending = null
            pendingAutoEnable = false
            Toast.makeText(context, "无法打开系统权限页，请手动在系统设置中授权", Toast.LENGTH_LONG).show()
        }
    }

    // 开启默认悬浮层：当前预设 → 首装推荐「红点圈」→ 第一套预设；成功后标记引导完成并离开本页
    val enableOverlay: () -> Unit = enable@{
        scope.launch {
            val state = repository.state.first()
            val presets = container.presetRepository.presets.first()
            val preset = presets.firstOrNull { it.id == state.overlay.activePresetId }
                ?: presets.firstOrNull { it.id == BuiltinTemplates.defaultRecommendedId }
                ?: presets.firstOrNull { !it.isBuiltin }
                ?: presets.firstOrNull()
                ?: BuiltinTemplates.find(BuiltinTemplates.defaultRecommendedId)?.let { template ->
                    Preset(
                        id = template.recommendedId ?: template.id,
                        name = template.name,
                        shape = template.shape,
                        params = template.params,
                    )
                }
            if (preset == null) {
                Toast.makeText(context, "暂无可用准星，请稍后重试", Toast.LENGTH_LONG).show()
                return@launch
            }
            repository.updateSettings { it.copy(onboardingCompleted = true) }
            when (container.presetActions.applyAndEnable(preset)) {
                PresetActions.ApplyOutcome.NEEDS_OVERLAY_PERMISSION -> {
                    refreshAll()
                    Toast.makeText(context, "需要允许「显示在其他应用上层」才能开启准星", Toast.LENGTH_LONG).show()
                }
                else -> onFinished()
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        Analytics.record(
            Analytics.EVENT_PERMISSION_GRANT_RESULT,
            mapOf(
                Analytics.PARAM_PERMISSION to Analytics.PERMISSION_NOTIFICATION,
                Analytics.PARAM_GRANTED to granted.toString(),
            ),
        )
        refreshAll()
    }

    // 每次回到前台：刷新系统权限状态；若刚从某个系统授权页返回，记录结果并在需要时自动开启悬浮层
    LifecycleResumeEffect(Unit) {
        refreshAll()
        nowMs = SystemClock.elapsedRealtime()
        val waiting = pending
        if (waiting != null) {
            pending = null
            val granted = when (waiting) {
                Analytics.PERMISSION_OVERLAY -> controller.canDrawOverlays()
                Analytics.PERMISSION_BATTERY -> PermissionChecks.isIgnoringBatteryOptimizations(context)
                else -> controller.notificationAccess() == NotificationAccess.ENABLED
            }
            Analytics.record(
                Analytics.EVENT_PERMISSION_GRANT_RESULT,
                mapOf(
                    Analytics.PARAM_PERMISSION to waiting,
                    Analytics.PARAM_GRANTED to granted.toString(),
                ),
            )
            if (waiting == Analytics.PERMISSION_OVERLAY && pendingAutoEnable) {
                pendingAutoEnable = false
                if (granted) enableOverlay()
            }
        }
        onPauseOrDispose { }
    }

    // 心跳读数每秒刷新（服务每 15s 打点，60s 内视为新鲜）
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = SystemClock.elapsedRealtime()
            delay(1_000L)
        }
    }

    BackHandler { onBack() }

    val heartFresh = OverlayHeartbeat.isFresh(nowMs, overlayStatus.lastHeartbeatAtMs)
    val heartbeatText = OverlayHeartbeat.label(nowMs, overlayStatus.lastHeartbeatAtMs)
    val heartbeatTone = when {
        overlayStatus.running && heartFresh -> colors.ok
        overlayStatus.running -> colors.warn
        else -> colors.muted
    }
    val heartbeatDot = if (heartbeatTone == colors.muted) colors.subtle else heartbeatTone

    val onRecheck: () -> Unit = {
        if (!checking) {
            checking = true
            checkMessage = null
            scope.launch {
                delay(900L)
                refreshAll()
                nowMs = SystemClock.elapsedRealtime()
                val overlayOk = controller.canDrawOverlays()
                val batteryOk = PermissionChecks.isIgnoringBatteryOptimizations(context)
                val notifyOk = controller.notificationAccess() == NotificationAccess.ENABLED
                val missing = listOf(overlayOk, batteryOk, notifyOk).count { !it }
                checkMessageOk = overlayOk && missing == 0
                checkMessage = when {
                    overlayOk && missing == 0 -> "检测完成：3 项正常，自启动为可选项"
                    !overlayOk -> "检测完成：悬浮层开关已关闭，请重新打开"
                    else -> "检测完成：还有 $missing 项未开启"
                }
                checking = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScTopBar(
                title = "权限与保活",
                onBack = onBack,
                modifier = Modifier.statusBarsPadding(),
            ) {
                Text(
                    text = "完成",
                    style = SightCraftType.label,
                    color = colors.accent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            if (fromOnboarding) {
                                scope.launch {
                                    repository.updateSettings { it.copy(onboardingCompleted = true) }
                                    onComplete()
                                }
                            } else {
                                onComplete()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SightCraftSpacing.pad)
                    .padding(top = 2.dp, bottom = 16.dp),
            ) {
                PermHero(ready = overlayGranted)
                Spacer(Modifier.height(15.dp))

                PermSectionTitle(title = "核心权限", hint = "3 项 · 全部为本地开关")
                ScCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                    ) {
                        PermRow(
                            icon = SightCraftIcons.DeviceMobile,
                            title = "显示在其他应用上层",
                            badge = "必需",
                            subtitle = "让准星能覆盖在游戏画面之上",
                            checked = overlayGranted,
                            onCheckedChange = { wantOn ->
                                if (wantOn != overlayGranted) openOverlaySettings(autoEnable = false) else refreshAll()
                            },
                        )
                        RowDivider()
                        PermRow(
                            icon = SightCraftIcons.Battery,
                            title = "忽略电池优化",
                            subtitle = "防止系统在后台清理悬浮服务",
                            checked = batteryIgnored,
                            onCheckedChange = { wantOn ->
                                when {
                                    wantOn == batteryIgnored -> refreshAll()
                                    wantOn -> {
                                        pending = Analytics.PERMISSION_BATTERY
                                        val opened = openSystem(PermissionChecks.batteryOptimizationRequestIntent(context)) ||
                                            openSystem(PermissionChecks.batteryOptimizationSettingsIntent())
                                        if (!opened) {
                                            pending = null
                                            Toast.makeText(context, "无法打开电池优化设置，请手动设置", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                    else -> {
                                        pending = Analytics.PERMISSION_BATTERY
                                        if (!openSystem(PermissionChecks.batteryOptimizationSettingsIntent())) {
                                            pending = null
                                            Toast.makeText(context, "无法打开电池优化设置，请手动设置", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            },
                        )
                        RowDivider()
                        PermRow(
                            icon = SightCraftIcons.Bell,
                            title = "通知权限",
                            subtitle = "在通知栏提供快捷开关入口",
                            checked = notificationAccess == NotificationAccess.ENABLED,
                            onCheckedChange = { wantOn ->
                                when {
                                    wantOn == (notificationAccess == NotificationAccess.ENABLED) -> refreshAll()
                                    wantOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !PermissionChecks.hasNotificationRuntimePermission(context) &&
                                        !notificationPermissionAsked -> {
                                        notificationPermissionAsked = true
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    else -> {
                                        pending = Analytics.PERMISSION_NOTIFICATION
                                        if (!openSystem(controller.notificationSettingsIntent())) {
                                            pending = null
                                            Toast.makeText(context, "无法打开通知设置，请手动设置", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
                Spacer(Modifier.height(15.dp))

                PermSectionTitle(title = "后台保活自检", hint = "建议每次系统更新后检查一次")
                ScCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp),
                    ) {
                        CheckRow(
                            key = "前台服务",
                            value = if (overlayStatus.running) "运行中" else "未运行",
                            tone = if (overlayStatus.running) colors.ok else colors.warn,
                        )
                        RowDivider()
                        CheckRow(
                            key = "悬浮窗通道",
                            value = if (overlayGranted) "已连接" else "未授权",
                            tone = if (overlayGranted) colors.ok else colors.warn,
                        )
                        RowDivider()
                        CheckRow(
                            key = "最近一次心跳",
                            value = heartbeatText,
                            tone = heartbeatTone,
                            dot = heartbeatDot,
                        )
                        RowDivider()
                        CheckRow(
                            key = "自启动权限",
                            value = "未设置 · 可选",
                            tone = colors.muted,
                            dot = colors.subtle,
                            mono = false,
                        )
                        checkMessage?.let { message ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = message,
                                style = SightCraftType.captionSm,
                                color = if (checkMessageOk) colors.ok else colors.warn,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        ScButton(
                            text = when {
                                checking -> "检测中…"
                                checkMessage != null -> "再次检测"
                                else -> "重新检测"
                            },
                            onClick = onRecheck,
                            modifier = Modifier.fillMaxWidth(),
                            variant = ScButtonVariant.Ghost,
                            size = ScButtonSize.Sm,
                            enabled = !checking,
                            leadingIcon = {
                                ScIcon(
                                    icon = SightCraftIcons.Refresh,
                                    contentDescription = null,
                                    tint = colors.ink,
                                    size = 16.dp,
                                )
                            },
                        )
                    }
                }
                Spacer(Modifier.height(15.dp))

                PrivacyCard()
                Spacer(Modifier.height(6.dp))
            }

            if (fromOnboarding) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = SightCraftSpacing.pad)
                        .padding(top = 10.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScButton(
                        text = "稍后再说",
                        onClick = {
                            scope.launch {
                                repository.updateSettings { it.copy(onboardingCompleted = true) }
                                onFinished()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        variant = ScButtonVariant.Ghost,
                    )
                    ScButton(
                        text = "开启悬浮层",
                        onClick = {
                            if (controller.canDrawOverlays()) {
                                enableOverlay()
                            } else {
                                openOverlaySettings(autoEnable = true)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        leadingIcon = {
                            ScIcon(
                                icon = SightCraftIcons.ShieldCheck,
                                contentDescription = null,
                                tint = colors.accentInk,
                                size = 16.dp,
                            )
                        },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 总览卡片
// ---------------------------------------------------------------------------------------------

@Composable
private fun PermHero(ready: Boolean, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(20.dp)
    val tint = if (ready) colors.ok else colors.warn
    val borderColor = tint.copy(alpha = if (ready) 0.26f else 0.30f)
    val glow = tint.copy(alpha = if (ready) 0.20f else 0.18f)
    val bgStops = if (ready) {
        arrayOf(0f to Color(0xFF10231D), 0.58f to Color(0xFF111C2A), 1f to Color(0xFF0E1622))
    } else {
        arrayOf(0f to Color(0xFF231B0F), 0.60f to Color(0xFF141C2A), 1f to Color(0xFF0E1622))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(colorStops = bgStops, start = Offset.Zero, end = Offset(900f, 700f)))
            .border(1.dp, borderColor, shape)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to glow,
                            0.68f to glow.copy(alpha = 0f),
                            1f to Color.Transparent,
                        ),
                        center = Offset(size.width - 40.dp.toPx(), 30.dp.toPx()),
                        radius = 70.dp.toPx(),
                    ),
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(tint.copy(alpha = 0.14f), RoundedCornerShape(15.dp))
                    .border(1.dp, tint.copy(alpha = 0.22f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ScIcon(
                    icon = SightCraftIcons.ShieldCheck,
                    contentDescription = null,
                    tint = tint,
                    size = 24.dp,
                )
            }
            Spacer(Modifier.width(13.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (ready) "悬浮层已就绪" else "悬浮层已暂停",
                        style = SightCraftType.h2,
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (ready) {
                            "准星将在授权后显示在游戏与训练画面最上层。"
                        } else {
                            "打开下方「显示在其他应用上层」，准星即可恢复显示。"
                        },
                        style = SightCraftType.captionSm,
                        color = colors.muted,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(tint.copy(alpha = 0.12f))
                        .border(1.dp, tint.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(tint, CircleShape),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (ready) "运行中" else "已暂停",
                        style = SightCraftType.badge,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 区块标题 / 权限行 / 分隔线
// ---------------------------------------------------------------------------------------------

@Composable
private fun PermSectionTitle(title: String, hint: String, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(text = title, style = SightCraftType.sectionTitle, color = colors.ink)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(
            text = hint,
            style = SightCraftType.captionSm.copy(fontWeight = FontWeight.W500, letterSpacing = 0.2.sp),
            color = colors.muted,
            maxLines = 1,
        )
    }
}

@Composable
private fun RowDivider() {
    val colors = SightCraftTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.line),
    )
}

@Composable
private fun PermRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(colors.surface2, RoundedCornerShape(11.dp))
                .border(1.dp, colors.line, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            ScIcon(icon = icon, contentDescription = null, tint = colors.ink2, size = 18.dp)
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = SightCraftType.sectionTitle.copy(fontWeight = FontWeight(650)),
                    color = colors.ink,
                    maxLines = 1,
                )
                if (badge != null) {
                    Spacer(Modifier.width(6.dp))
                    ScBadge(text = badge, tone = ScBadgeTone.Brand)
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = SightCraftType.captionSm,
                color = colors.muted,
            )
        }
        Spacer(Modifier.width(6.dp))
        ScSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CheckRow(
    key: String,
    value: String,
    tone: Color,
    modifier: Modifier = Modifier,
    dot: Color = tone,
    mono: Boolean = true,
) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = key,
            style = SightCraftType.label.copy(fontWeight = FontWeight.W500),
            color = colors.ink2,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(dot, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = value,
            style = if (mono) {
                SightCraftType.monoCaption.copy(fontWeight = FontWeight.W600, letterSpacing = 0.11.sp)
            } else {
                SightCraftType.captionSm.copy(fontWeight = FontWeight.W500)
            },
            color = tone,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 隐私说明
// ---------------------------------------------------------------------------------------------

@Composable
private fun PrivacyCard(modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    ScCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(34.dp)
                    .background(colors.brandSoft, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ScIcon(
                    icon = SightCraftIcons.Lock,
                    contentDescription = null,
                    tint = colors.accent,
                    size = 18.dp,
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "本地优先，只服务你的手感",
                    style = SightCraftType.label.copy(fontWeight = FontWeight.W700, letterSpacing = 0.26.sp),
                    color = colors.ink,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "准星工坊只读取悬浮层与前台服务状态，不读取游戏画面与文字内容，不收集账号、聊天或设备识别信息。" +
                        "所有预设与训练记录仅保存在本机，可随时在「我的 → 设置」中清除。",
                    style = SightCraftType.captionSm.copy(lineHeight = 18.7.sp, letterSpacing = 0.11.sp),
                    color = colors.muted,
                )
            }
        }
    }
}
