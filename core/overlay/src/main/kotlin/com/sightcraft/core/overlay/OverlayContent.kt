package com.sightcraft.core.overlay

import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape

/**
 * 悬浮准星当前绘制内容：形状 + 全部可调参数（M1-02 / M1-04）。
 *
 * 纯数据、不可变：服务每次收到新内容时复算几何（[CrosshairRenderer.computeGeometry]），
 * 仅当窗口边长 dp 变化时才 [android.view.WindowManager.updateViewLayout]，否则只 [android.view.View.invalidate]。
 */
data class OverlayContent(
    val shape: ReticleShape,
    val params: ReticleParams,
)
