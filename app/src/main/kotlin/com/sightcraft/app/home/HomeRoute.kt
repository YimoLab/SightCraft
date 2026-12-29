package com.sightcraft.app.home

import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.overlay.PersistOverlayCommits
import com.sightcraft.app.overlay.toBallConfig
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.overlay.BallConfig
import kotlinx.coroutines.launch

/**
 * 首页状态容器（W3 起接入真实悬浮准星，见 [com.sightcraft.core.overlay.OverlayController]）：
 *
 * - 运行态以服务真实状态为准（`status.running && status.visible`），不盲信持久化的 `OverlayState.enabled`；
 * - Hero 开关：开启前校验「显示在其他应用上层」权限（缺失时跳系统授权页并提示），开启 / 关闭同时持久化
 *   `OverlayState.enabled` 与 `activePresetId`；启动时带上持久化的偏移比例与小窗配置（M2-01）；
 * - 快捷预设：选中即持久化 `activePresetId`，服务运行中时实时 `update` 到悬浮准星（M1-04）；
 * - 位置调整 / 小窗拖动提交（M1-05 / M2-01）：服务推送提交序号 `offsetCommitSeq` / `ballCommitSeq` 时，
 *   把量化后的偏移 / 小窗位置比例写回 `OverlayState`；
 * - 服务失败原因（`status.lastError`，如悬浮窗权限被回收）以 Toast 提示；首页一键恢复横幅在 M4-04 落地。
 */
@Composable
fun HomeRoute(container: AppContainer, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = container.stateRepository
    val controller = container.overlayController

    var persisted by remember { mutableStateOf<PersistedState?>(null) }
    LaunchedEffect(repository) {
        repository.state.collect { persisted = it }
    }
    val overlayStatus by controller.status.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(ScTab.Home) }

    // 位置调整 / 小窗拖动提交落盘（M1-05 / M2-01）
    PersistOverlayCommits(repository, overlayStatus)

    // 冷启动对账：服务与 App 同进程，进程重启时服务必未运行；把上次残留的 enabled=true 归位，
    // 避免持久化状态与真实开关不一致（异常退出的「一键恢复」在 M4-04 落地）。
    var reconciled by remember { mutableStateOf(false) }
    LaunchedEffect(persisted) {
        val current = persisted ?: return@LaunchedEffect
        if (reconciled) return@LaunchedEffect
        reconciled = true
        if (current.overlay.enabled && !controller.status.value.running) {
            repository.updateOverlay { it.copy(enabled = false) }
        }
    }

    val overlayState = persisted?.overlay
    val selectedIndex = QuickPresets.indexOfId(overlayState?.activePresetId)
    val running = overlayStatus.running && overlayStatus.visible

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
            activeTab = activeTab,
        ),
        modifier = modifier,
        onToggleRunning = { enable ->
            val preset = QuickPresets.items[selectedIndex]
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
            val preset = QuickPresets.items[index]
            if (running) controller.update(preset.content)
            scope.launch {
                repository.updateOverlay { it.copy(activePresetId = preset.id) }
            }
        },
        onSelectTab = { activeTab = it },
    )
}
