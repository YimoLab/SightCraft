package com.sightcraft.app.overlay

import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.model.Preset
import com.sightcraft.core.overlay.BallConfig
import com.sightcraft.core.overlay.OverlayContent

/** 持久化状态 → 悬浮小窗运行时配置（M2-01）：可见性 / 位置取 `OverlayState`，尺寸 / 锁定取 `AppSettings`。 */
fun PersistedState.toBallConfig(): BallConfig = BallConfig(
    visible = overlay.ballVisible,
    size = settings.ballSize,
    locked = settings.ballLocked,
    xRatio = overlay.ballX,
    yRatio = overlay.ballY,
)

/** 预设 → 悬浮准星绘制内容（形状 + 参数）。 */
fun Preset.toOverlayContent(): OverlayContent = OverlayContent(shape, params)
