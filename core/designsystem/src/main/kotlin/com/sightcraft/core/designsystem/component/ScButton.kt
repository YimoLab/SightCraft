package com.sightcraft.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.theme.SightCraftRadius
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType

/**
 * 按钮样式（app.css `.btn--primary / --ghost / --tint / --quiet`）。
 * [Danger] 为 M5-02 / M5-04 新增：删除预设、清除本地数据等不可撤销操作的确认按钮（危险色底 + 深色字）。
 */
enum class ScButtonVariant { Primary, Ghost, Tint, Quiet, Danger }

/** 按钮尺寸（`.btn` 52dp / `.btn--sm` 40dp / `.btn--xs` 32dp）。 */
enum class ScButtonSize { Md, Sm, Xs }

/**
 * 主按钮 / 次按钮（M0-03）。
 *
 * - Primary：品牌橙纵向渐变（#FF7E3A → #FF6A1F → #F65F17），深色墨字，圆角 14dp；
 * - Ghost：表面色 + 描边；Tint：品牌浅底 + 品牌描边；Quiet：透明底。
 * - 禁用时整体 45% 透明度且不可点击（同 `.btn:disabled`）。
 * - 触控热区（PRD 6.4，M5-05）：视觉尺寸不变（52 / 40 / 32dp），经 `minimumInteractiveComponentSize()` 把可点击区域扩至 ≥48dp。
 */
@Composable
fun ScButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ScButtonVariant = ScButtonVariant.Primary,
    size: ScButtonSize = ScButtonSize.Md,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(
        when (size) {
            ScButtonSize.Md -> SightCraftRadius.button
            ScButtonSize.Sm -> 11.dp
            ScButtonSize.Xs -> 9.dp
        },
    )
    val height: Dp = when (size) {
        ScButtonSize.Md -> 52.dp
        ScButtonSize.Sm -> 40.dp
        ScButtonSize.Xs -> 32.dp
    }
    val hPad: Dp = when (size) {
        ScButtonSize.Md -> 20.dp
        ScButtonSize.Sm -> 14.dp
        ScButtonSize.Xs -> 12.dp
    }
    val textStyle = when (size) {
        ScButtonSize.Md -> SightCraftType.button
        ScButtonSize.Sm -> SightCraftType.buttonSm
        ScButtonSize.Xs -> SightCraftType.buttonXs
    }
    val gap = if (size == ScButtonSize.Xs) 4.dp else 8.dp

    val background: Modifier = when (variant) {
        ScButtonVariant.Primary -> Modifier.background(
            Brush.verticalGradient(listOf(Color(0xFFFF7E3A), Color(0xFFFF6A1F), Color(0xFFF65F17))),
            shape,
        )
        ScButtonVariant.Ghost -> Modifier
            .background(colors.surface, shape)
            .border(1.dp, colors.lineStrong, shape)
        ScButtonVariant.Tint -> Modifier
            .background(colors.brandSoft, shape)
            .border(1.dp, colors.brandLine, shape)
        ScButtonVariant.Quiet -> Modifier
        ScButtonVariant.Danger -> Modifier.background(colors.danger, shape)
    }
    val contentColor = when (variant) {
        ScButtonVariant.Primary -> colors.accentInk
        ScButtonVariant.Ghost -> colors.ink
        ScButtonVariant.Tint -> colors.accent
        ScButtonVariant.Quiet -> colors.ink2
        ScButtonVariant.Danger -> colors.inkOnBrand
    }

    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .minimumInteractiveComponentSize()
            .then(background)
            .height(height)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = hPad),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(gap))
        }
        Text(text = text, style = textStyle, color = contentColor, maxLines = 1)
    }
}

/** 图标按钮样式（app.css `.icon-btn` / `--glass` / `--soft` / `--accent`）。 */
enum class ScIconButtonVariant { Glass, Soft, Accent, Plain }

/** 44dp 图标按钮（视觉 44dp、圆角 14dp；触控热区经 `minimumInteractiveComponentSize()` 扩至 ≥48dp，M5-05）。 */
@Composable
fun ScIconButton(
    @DrawableRes icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ScIconButtonVariant = ScIconButtonVariant.Glass,
    enabled: Boolean = true,
    iconSize: Dp = 22.dp,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(SightCraftRadius.button)
    val background: Modifier = when (variant) {
        ScIconButtonVariant.Glass -> Modifier
            .background(colors.surface, shape)
            .border(1.dp, colors.line, shape)
        ScIconButtonVariant.Soft -> Modifier
            .background(colors.surface2, shape)
            .border(1.dp, colors.line, shape)
        ScIconButtonVariant.Accent -> Modifier.background(colors.accent, shape)
        ScIconButtonVariant.Plain -> Modifier
    }
    val tint = when (variant) {
        ScIconButtonVariant.Accent -> colors.accentInk
        ScIconButtonVariant.Plain -> colors.ink
        else -> colors.ink
    }
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .then(background)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ScIcon(icon = icon, contentDescription = contentDescription, tint = tint, size = iconSize)
    }
}
