package com.sightcraft.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType

/**
 * 区块标题行（home.html `.section-head`）：左侧 15sp W700 标题，右侧可选品牌色文字链 + 13dp 右箭头（`.section-link`）。
 * 可点击的文字链经 `minimumInteractiveComponentSize()` 扩至 ≥48dp 触控热区（M5-05），整行随之由 34dp 增至 48dp。
 */
@Composable
fun ScSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = SightCraftType.sectionTitle,
            color = colors.ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        if (actionText != null) {
            Row(
                modifier = Modifier
                    .then(if (onActionClick != null) Modifier.minimumInteractiveComponentSize() else Modifier)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = onActionClick != null) { onActionClick?.invoke() }
                    .padding(start = 8.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = actionText, style = SightCraftType.sectionLink, color = colors.accent, maxLines = 1)
                ScIcon(
                    icon = SightCraftIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.accent,
                    size = 13.dp,
                )
            }
        }
    }
}
