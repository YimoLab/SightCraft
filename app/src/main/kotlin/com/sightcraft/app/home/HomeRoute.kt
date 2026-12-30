package com.sightcraft.app.home

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.overlay.toBallConfig
import com.sightcraft.app.presets.PresetActions
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.designsystem.component.ScBottomSheet
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.Preset
import com.sightcraft.core.overlay.BallConfig
import com.sightcraft.core.overlay.NotificationAccess
import com.sightcraft.core.overlay.OverlayRecovery
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 首页状态容器（W3 起接入真实悬浮准星；W5 起快捷预设来自数据层 `PresetRepository`，W8 / M5-01 起为正式首页）：
 *
 * - 运行态以服务真实状态为准（`status.running && status.visible && status.reticleVisible`），不盲信持久化的 `OverlayState.enabled`；
 *   小窗菜单「显示准星」关闭准星时（服务与小窗仍在）首页视为「已关闭」，再次开启会重新显示准星；
 * - Hero 开关：开启前校验「显示在其他应用上层」权限（缺失时跳系统授权页并提示），开启 / 关闭同时持久化
 *   `OverlayState.enabled` 与 `activePresetId`；启动时带上持久化的偏移比例与小窗配置（M2-01）；
 * - 当前准星（[HomeUiState.activePreset]）：按 `activePresetId` 取任意预设（自定义预设或官方模板），
 *   直接应用官方模板时 Hero 同样展示该模板的名称 / 说明 / 参数；
 * - 快捷预设：仅「我的预设」（`isBuiltin = false`，最多 3 格）；选中即持久化 `activePresetId`，服务运行中时实时 `update` 到悬浮准星（M1-04）；
 *   不足 3 格时「新建预设」占位格与「管理」进入准星库「我的预设」，精选模板 /「全部 12 套」进入准星库「官方模板」；
 * - 位置调整 / 小窗拖动提交（M1-05 / M2-01）：W5 起由 [AppContainer] 进程级协程统一处理，本页只读取状态；
 * - 顶部恢复横幅（每次回到前台自动自检，PRD FR-05-02，W7 / M4-03）：
 *   1. 悬浮窗权限被回收（`enabled == true` 或服务仍记着在跑，但 `Settings.canDrawOverlays` 为 false）→「悬浮窗权限已关闭 · 去授权」；
 *   2. 准星服务已停止（`enabled == true` 但服务未运行，如被系统清理 / 强制停止后重开）→「准星服务已停止 · 一键恢复」
 *      （重新应用当前预设并启动服务）；M4-04 起附带异常退出原因码（`原因码 E-xxx · 原因`，无记录按 E-202 推断）；
 *   3. 通知栏入口不可用（W6 / M2-03）→「去开启」跳到本应用通知设置；
 * - 首次开启悬浮层后弹出一次小窗使用提示（`AppSettings.ballCoachSeen`，PRD FR-05-01）：「拖动悬浮小窗可移动，点击可快速开关」；
 * - 底部 5 Tab（W6 / M5-07）：点击 Tab 经 [onSelectTab] 交给 MainActivity 切路由；
 * - 服务失败原因（`status.lastError`，如悬浮窗权限被回收）以 Toast 提示。
 */
@Composable
fun HomeRoute(
    container: AppContainer,
    modifier: Modifier = Modifier,
    onOpenCode: () -> Unit = {},
    onOpenEditor: (presetId: String) -> Unit = {},
    onOpenPresets: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onSelectTab: (ScTab) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = SightCraftTheme.colors
    val repository = container.stateRepository
    val controller = container.overlayController

    var persisted by remember { mutableStateOf<PersistedState?>(null) }
    LaunchedEffect(repository) {
        repository.state.collect { persisted = it }
    }
    var storedPresets by remember { mutableStateOf<List<Preset>>(emptyList()) }
    LaunchedEffect(container) {
        container.presetRepository.presets.collect { storedPresets = it }
    }
    val overlayStatus by controller.status.collectAsStateWithLifecycle()

    // W6 / M2-03 + W7 / M4-03：每次回到前台刷新系统权限与服务前提（覆盖从系统设置页返回后的状态变化）
    var notificationAccess by remember { mutableStateOf(controller.notificationAccess()) }
    var canDrawOverlays by remember { mutableStateOf(controller.canDrawOverlays()) }
    LifecycleResumeEffect(controller) {
        notificationAccess = controller.notificationAccess()
        canDrawOverlays = controller.canDrawOverlays()
        onPauseOrDispose { }
    }

    fun openNotificationSettings() {
        runCatching {
            context.startActivity(
                controller.notificationSettingsIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    fun openOverlayPermission() {
        runCatching {
            context.startActivity(
                controller.overlayPermissionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    val overlayState = persisted?.overlay
    val overlayEnabled = overlayState?.enabled == true

    val notices = buildList {
        if (!canDrawOverlays && (overlayEnabled || overlayStatus.running)) {
            add(
                HomeNotice(
                    kind = HomeNoticeKind.OverlayPermission,
                    title = "悬浮窗权限已关闭",
                    detail = "准星无法显示在其他应用上层，点此重新授权",
                    actionText = "去授权",
                    icon = SightCraftIcons.DeviceMobile,
                ),
            )
        }
        if (overlayEnabled && !overlayStatus.running) {
            // M4-04：附带异常退出原因码（无记录时按 E-202「服务被系统结束」推断）
            val exitReason = controller.lastExit()?.reason
            add(
                HomeNotice(
                    kind = HomeNoticeKind.ServiceStopped,
                    title = "准星服务已停止",
                    detail = OverlayRecovery.describe(exitReason),
                    actionText = "一键恢复",
                    icon = SightCraftIcons.Refresh,
                ),
            )
        }
        when (notificationAccess) {
            NotificationAccess.ENABLED -> Unit
            NotificationAccess.APP_BLOCKED -> add(
                HomeNotice(
                    kind = HomeNoticeKind.NotificationAccess,
                    title = "通知栏控制未开启",
                    detail = "系统通知权限未开启，点此前往设置开启",
                    actionText = "去开启",
                    icon = SightCraftIcons.Bell,
                ),
            )
            NotificationAccess.CHANNEL_BLOCKED -> add(
                HomeNotice(
                    kind = HomeNoticeKind.NotificationAccess,
                    title = "通知渠道「准星运行中」已关闭",
                    detail = "服务仍会正常运行，点此前往设置重新开启通知",
                    actionText = "去开启",
                    icon = SightCraftIcons.Bell,
                ),
            )
        }
    }

    // W7 / M4-01：首次开启悬浮层后的一次性小窗使用引导（只提示 1 次）
    var coachDismissed by remember { mutableStateOf(false) }
    val showCoach = !coachDismissed && overlayStatus.running && persisted?.settings?.ballCoachSeen == false
    val markCoachSeen: () -> Unit = {
        coachDismissed = true
        scope.launch { repository.updateSettings { it.copy(ballCoachSeen = true) } }
    }

    val presets: List<HomePreset> = if (storedPresets.isEmpty()) {
        // 数据层首装写入完成前的首帧占位（与首装 3 套推荐一致）
        RecommendedHomePresets
    } else {
        storedPresets.filter { !it.isBuiltin }.take(3).map { it.toHomePreset() }
    }
    val activeId = overlayState?.activePresetId
    val activePreset: HomePreset = remember(storedPresets, activeId) {
        storedPresets.firstOrNull { it.id == activeId }?.toHomePreset()
            ?: storedPresets.firstOrNull { it.id == BuiltinTemplates.defaultRecommendedId }?.toHomePreset()
            ?: storedPresets.firstOrNull { !it.isBuiltin }?.toHomePreset()
            ?: storedPresets.firstOrNull()?.toHomePreset()
            ?: RecommendedHomePresets.first()
    }
    val selectedIndex = presets.indexOfFirst { it.id == activePreset.id }
    val running = overlayStatus.running && overlayStatus.visible && overlayStatus.reticleVisible

    // 服务侧失败（如 addView 被拒）时提示用户；成功应用内容后 lastError 会被服务清空
    LaunchedEffect(overlayStatus.lastError) {
        overlayStatus.lastError?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    HomeContent(
        state = HomeUiState(
            running = running,
            selectedPresetIndex = selectedIndex,
            activeTab = ScTab.Home,
            presets = presets,
            activePreset = activePreset,
        ),
        modifier = modifier,
        notices = notices,
        onNoticeClick = { notice ->
            when (notice.kind) {
                HomeNoticeKind.NotificationAccess -> openNotificationSettings()
                HomeNoticeKind.OverlayPermission -> openOverlayPermission()
                HomeNoticeKind.ServiceStopped -> scope.launch {
                    // 一键恢复：重新应用当前预设（缺省红点圈）并启动悬浮层
                    if (!controller.canDrawOverlays()) {
                        canDrawOverlays = false
                        openOverlayPermission()
                        return@launch
                    }
                    val state = repository.state.first()
                    val preset = storedPresets.firstOrNull { it.id == state.overlay.activePresetId }
                        ?: storedPresets.firstOrNull { it.id == BuiltinTemplates.defaultRecommendedId }
                        ?: storedPresets.firstOrNull { !it.isBuiltin }
                        ?: storedPresets.firstOrNull()
                    if (preset == null) {
                        Toast.makeText(context, "暂无可用准星，请稍后重试", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    when (container.presetActions.applyAndEnable(preset)) {
                        PresetActions.ApplyOutcome.NEEDS_OVERLAY_PERMISSION -> {
                            canDrawOverlays = controller.canDrawOverlays()
                            openOverlayPermission()
                        }
                        else -> Unit
                    }
                }
            }
        },
        onToggleRunning = { enable ->
            if (enable) {
                if (!controller.canDrawOverlays()) {
                    canDrawOverlays = false
                    Toast.makeText(
                        context,
                        "需要允许「显示在其他应用上层」才能开启准星",
                        Toast.LENGTH_LONG,
                    ).show()
                    openOverlayPermission()
                } else {
                    controller.start(
                        content = activePreset.content,
                        offsetXRatio = overlayState?.offsetXRatio ?: 0f,
                        offsetYRatio = overlayState?.offsetYRatio ?: 0f,
                        ball = persisted?.toBallConfig() ?: BallConfig(),
                    )
                    scope.launch {
                        repository.updateOverlay { it.copy(enabled = true, activePresetId = activePreset.id) }
                    }
                }
            } else {
                controller.stop()
                scope.launch {
                    repository.updateOverlay { it.copy(enabled = false) }
                }
            }
        },
        onSelectPreset = { index ->
            val preset = presets.getOrNull(index) ?: return@HomeContent
            if (running) controller.update(preset.content)
            scope.launch {
                repository.updateOverlay { it.copy(activePresetId = preset.id) }
            }
        },
        onCreatePreset = onOpenPresets,
        onSelectTab = onSelectTab,
        onOpenCode = onOpenCode,
        onOpenEditor = { onOpenEditor(activePreset.id) },
        onOpenPresets = onOpenPresets,
        onOpenTemplates = onOpenTemplates,
        onOpenGameLibrary = {
            Toast.makeText(context, "游戏库将在 V1 版本提供", Toast.LENGTH_SHORT).show()
        },
    )

    if (showCoach) {
        ScBottomSheet(onDismissRequest = markCoachSeen, skipPartiallyExpanded = true) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SightCraftSpacing.pad)
                    .padding(bottom = 18.dp),
            ) {
                Text(text = "悬浮小窗使用提示", style = SightCraftType.h2, color = colors.ink)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "拖动悬浮小窗可移动，点击可快速开关",
                    style = SightCraftType.label,
                    color = colors.ink,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "长按悬浮小窗可打开快捷菜单（切换预设、位置调整、显示准星、隐藏小窗）。此提示只显示一次。",
                    style = SightCraftType.caption,
                    color = colors.muted,
                )
                Spacer(Modifier.height(16.dp))
                ScButton(
                    text = "知道了",
                    onClick = markCoachSeen,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
