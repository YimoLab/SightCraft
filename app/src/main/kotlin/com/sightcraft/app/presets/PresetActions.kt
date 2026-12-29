package com.sightcraft.app.presets

import com.sightcraft.app.overlay.toBallConfig
import com.sightcraft.app.overlay.toOverlayContent
import com.sightcraft.core.data.StateRepository
import com.sightcraft.core.model.Preset
import com.sightcraft.core.overlay.OverlayController
import kotlinx.coroutines.flow.first

/**
 * 预设应用动作（FR-03-03，M3-01 / W4）：把「记录当前预设」「实时更新悬浮准星」「启动 / 更新服务」串起来。
 * 预设数据本身的增删改查在 `:core:data` 的 `PresetRepository`。
 */
class PresetActions(
    private val stateRepository: StateRepository,
    private val controller: OverlayController,
) {

    enum class ApplyOutcome {
        /** 服务运行中：已记录当前预设并实时更新悬浮准星。 */
        UPDATED_LIVE,

        /** 服务未运行：仅记录当前预设（开启时生效）。 */
        SELECTED_ONLY,

        /** 「应用并开启」：服务原本未运行，已启动并应用。 */
        STARTED,

        /** 「应用并开启」：缺少「显示在其他应用上层」权限，未启动服务，仅记录当前预设。 */
        NEEDS_OVERLAY_PERMISSION,
    }

    /**
     * 应用预设（FR-03-03「应用」）：记录 activePresetId；服务运行中时实时更新悬浮准星
     * （同进程直接调用，满足 ≤200ms 目标）。
     */
    suspend fun apply(preset: Preset): ApplyOutcome {
        stateRepository.updateOverlay { it.copy(activePresetId = preset.id) }
        return if (controller.update(preset.toOverlayContent())) {
            // 服务运行中：若准星此前被小窗菜单隐藏（服务与小窗仍在），应用预设时一并重新显示
            if (!controller.status.value.reticleVisible) {
                controller.setReticleVisible(true)
                stateRepository.updateOverlay { it.copy(enabled = true) }
            }
            ApplyOutcome.UPDATED_LIVE
        } else {
            ApplyOutcome.SELECTED_ONLY
        }
    }

    /**
     * 应用并开启（FR-03-03「应用并开启」）：已授权时若服务未启动则先启动（带上持久化的偏移与小窗配置），
     * 运行中则实时更新；缺少悬浮窗权限时不启动服务，仅记录 activePresetId。
     */
    suspend fun applyAndEnable(preset: Preset): ApplyOutcome {
        val content = preset.toOverlayContent()
        if (!controller.canDrawOverlays()) {
            stateRepository.updateOverlay { it.copy(activePresetId = preset.id) }
            return ApplyOutcome.NEEDS_OVERLAY_PERMISSION
        }
        val running = controller.status.value.running
        if (running) {
            controller.update(content)
            if (!controller.status.value.reticleVisible) controller.setReticleVisible(true)
        } else {
            val state = stateRepository.state.first()
            controller.start(
                content = content,
                offsetXRatio = state.overlay.offsetXRatio,
                offsetYRatio = state.overlay.offsetYRatio,
                ball = state.toBallConfig(),
            )
        }
        stateRepository.updateOverlay { it.copy(enabled = true, activePresetId = preset.id) }
        return if (running) ApplyOutcome.UPDATED_LIVE else ApplyOutcome.STARTED
    }
}
