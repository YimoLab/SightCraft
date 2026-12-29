package com.sightcraft.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType

/**
 * 二级页面顶栏（app.css `.topbar`）：高 54dp，可选返回按钮（44dp 图标按钮）、标题 17sp W700、右侧动作区。
 * [centered] 为 true 时标题居中（详情 / 弹层页常见布局）。
 */
@Composable
fun ScTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    centered: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = SightCraftTheme.colors
    if (centered) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 10.dp),
        ) {
            if (onBack != null) {
                ScIconButton(
                    icon = SightCraftIcons.ChevronLeft,
                    contentDescription = "返回",
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart),
                    variant = ScIconButtonVariant.Plain,
                    iconSize = 26.dp,
                )
            }
            Text(
                text = title,
                style = SightCraftType.topBarTitle,
                color = colors.ink,
                modifier = Modifier.align(Alignment.Center),
                maxLines = 1,
            )
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                ScIconButton(
                    icon = SightCraftIcons.ChevronLeft,
                    contentDescription = "返回",
                    onClick = onBack,
                    variant = ScIconButtonVariant.Plain,
                    iconSize = 26.dp,
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = title,
                style = SightCraftType.topBarTitle,
                color = colors.ink,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}
