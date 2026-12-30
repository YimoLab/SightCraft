package com.sightcraft.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.theme.SightCraftMotion
import com.sightcraft.core.designsystem.theme.SightCraftTheme

/**
 * 开关（app.css `.switch`）：轨道 52×32，滑块 22；[small] 为 46×28 / 19（`.switch--sm`）。
 * 关闭：`--surface-3` 轨道 + `--line-strong` 描边 + 浅灰滑块；开启：品牌色轨道 + 深色滑块（#1B0C04）。
 * 触控热区：视觉容器 56×44 / 小号 50×44，经 `minimumInteractiveComponentSize()` 扩至 ≥48dp 高（M5-05）；语义角色为 Switch。
 */
@Composable
fun ScSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = SightCraftTheme.colors
    val trackWidth = if (small) 46.dp else 52.dp
    val trackHeight = if (small) 28.dp else 32.dp
    val knobSize = if (small) 19.dp else 22.dp
    val inset = if (small) 3.5.dp else 5.dp
    val spec = tween<androidx.compose.ui.unit.Dp>(SightCraftMotion.DUR_BASE_MS, easing = SightCraftMotion.Ease)
    val specColor = tween<Color>(SightCraftMotion.DUR_BASE_MS, easing = SightCraftMotion.Ease)

    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.surface3,
        animationSpec = specColor,
        label = "switchTrack",
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) Color(0x33FFFFFF) else colors.lineStrong,
        animationSpec = specColor,
        label = "switchBorder",
    )
    val knobColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF1B0C04) else Color(0xFFDCE5F0),
        animationSpec = specColor,
        label = "switchKnob",
    )
    val knobOffset by animateDpAsState(
        targetValue = if (checked) trackWidth - knobSize - inset else inset,
        animationSpec = spec,
        label = "switchOffset",
    )

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .minimumInteractiveComponentSize()
            .size(width = if (small) 50.dp else 56.dp, height = 44.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = trackWidth, height = trackHeight)
                .background(trackColor, CircleShape)
                .border(1.dp, trackBorder, CircleShape),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(knobOffset.roundToPx(), 0) }
                    .size(knobSize)
                    .background(knobColor, CircleShape),
            )
        }
    }
}
