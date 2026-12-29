package com.sightcraft.app.home

import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.overlay.toBallConfig
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.model.Preset
import com.sightcraft.core.overlay.BallConfig
import com.sightcraft.core.overlay.NotificationAccess
import kotlinx.coroutines.launch

/**
 * 首页状态容器（W3 起接入真实悬浮准星；W5 起快捷预设来自数据层 `PresetRepository`，M3-02）：
 *
 * - 运行态以服务真实状态为准（`status.running && status.visible && status.reticleVisible`），不盲信持久化的 `OverlayState.enabled`；
 *   小窗菜单「显示准星」关闭准星时（服务与小窗仍在）首页视为「已关闭」，再次开启会重新显示准星；
 * - Hero 开关：开启前校验「显示在其他应用上层」权限（缺失时跳系统授权页并提示），开启 / 关闭同时持久化
 *   `OverlayState.enabled` 与 `activePresetId`；启动时带上持久化的偏移比例与小窗配置（M2-01）；
 * - 快捷预设：首装 3 套推荐 + 用户自定义（不含官方 12 套模板）；数据层首装写入完成前以 [RecommendedHomePresets] 占位；
 *   选中即持久化 `activePresetId`，服务运行中时实时 `update` 到悬浮准星（M1-04）；
 * - 位置调整 / 小窗拖动提交（M1-05 / M2-01）与冷启动 `enabled` 对账：W5 起由 [AppContainer] 进程级协程统一处理，
 *   覆盖所有页面与后台，本页只读取状态；
 * - 通知栏入口恢复提示（W6 / M2-03）：每次回到前台检查系统通知权限与「准星运行中」渠道，
 *   不可用时首页显示横幅「去开启」，点击跳到系统本应用通知设置；服务本身照常运行（Android 13+ 拒绝通知的降级）；
 * - 底部 5 Tab（W6 / M5-07）：点击 Tab 经 [onSelectTab] 交给 MainActivity 切路由（准星库 / 训练 / 工具 / 我的当前为占位页），
 *   「快捷预设 · 管理」「精选模板 · 全部 12 套」也进入准星库 Tab；
 * - 服务失败原因（`status.lastError`，如悬浮窗权限被回收）以 Toast 提示；首页一键恢复横幅在 M4-04 落地。
 */
@Composable
fun HomeRoute(
    container: AppContainer,
    modifier: Modifier = Modifier,
    onOpenCode: () -> Unit = {},
    onOpenEditor: () -> Unit = {},
    onSelectTab: (ScTab) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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

    // M2-03：通知栏入口可用性（每次回到前台刷新，覆盖从系统设置页返回后的状态变化）
    var notificationAccess by remember { mutableStateOf(controller.notificationAccess()) }
    LifecycleResumeEffect(controller) {
        notificationAccess = controller.notificationAccess()
        onPauseOrDispose { }
    }
    val notificationNotice = when (notificationAccess) {
        NotificationAccess.ENABLED -> null
        NotificationAccess.APP_BLOCKED -> HomeNotice(
            title = "通知栏控制未开启",
            detail = "系统通知权限未开启，点此前往设置开启",
        )
        NotificationAccess.CHANNEL_BLOCKED -> HomeNotice(
            title = "通知渠道「准星运行中」已关闭",
            detail = "服务仍会正常运行，点此前往设置重新开启通知",
        )
    }

    // 位置调整 / 小窗拖动提交落盘（M1-05 / M2-01）与冷启动 enabled 对账：W5 起由 AppContainer 进程级协程统一处理

    val overlayState = persisted?.overlay
    val presets: List<HomePreset> = if (storedPresets.isEmpty()) {
        RecommendedHomePresets
    } else {
        storedPresets.filter { !it.isBuiltin }.take(3).map { it.toHomePreset() }
            .ifEmpty { RecommendedHomePresets }
    }
    val selectedIndex = presets.indexOfFirst { it.id == overlayState?.activePresetId }.let { if (it >= 0) it else 0 }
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
        ),
        modifier = modifier,
        notificationNotice = notificationNotice,
        onOpenNotificationSettings = {
            runCatching {
                context.startActivity(
                    controller.notificationSettingsIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        },
        onToggleRunning = { enable ->
            val preset = presets[selectedIndex]
            if (enable) {
                if (!controller.canDrawOverlays()) {
                    Toast.makeText(
                        context,
                        "需要允许「显示在其他应用上层」才能开启准星",
                        Toast.LENGTH_LONG,
                    ).show()
                    runCatching {
                        context.startActivity(
                            controller.overlayPermissionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                } else {
                    controller.start(
                        content = preset.content,
                        offsetXRatio = overlayState?.offsetXRatio ?: 0f,
                        offsetYRatio = overlayState?.offsetYRatio ?: 0f,
                        ball = persisted?.toBallConfig() ?: BallConfig(),
                    )
                    scope.launch {
                        repository.updateOverlay { it.copy(enabled = true, activePresetId = preset.id) }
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
        onSelectTab = onSelectTab,
        onOpenCode = onOpenCode,
        onOpenEditor = onOpenEditor,
        onOpenPresets = { onSelectTab(ScTab.Presets) },
    )
}
