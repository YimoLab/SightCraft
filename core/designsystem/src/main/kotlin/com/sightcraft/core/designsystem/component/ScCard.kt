package com.sightcraft.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.theme.SightCraftRadius
import com.sightcraft.core.designsystem.theme.SightCraftTheme

/**
 * 卡片（app.css `.card` / tokens `--surface` + `--line`）：
 * 表面色底 + 自上而下的极浅白色高光（0% 处 2.4% 白 → 46% 透明）+ 1dp 描边，圆角 18dp。
 * 可选 [onClick] 使整卡可点击（裁剪波纹到圆角内）。
 */
@Composable
fun ScCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(SightCraftRadius.card),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = SightCraftTheme.colors
    val sheen: Modifier = if (colors.isDark) {
        Modifier.background(
            Brush.verticalGradient(
                0f to Color(0x0AFFFFFF),
                0.46f to Color(0x00FFFFFF),
                1f to Color(0x00FFFFFF),
            ),
            shape,
        )
    } else {
        Modifier
    }
    val clickModifier: Modifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surface, shape)
            .then(sheen)
            .border(1.dp, colors.line, shape)
            .then(clickModifier),
        content = content,
    )
}
