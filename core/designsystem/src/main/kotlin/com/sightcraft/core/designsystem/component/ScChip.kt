package com.sightcraft.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType

/**
 * 筛选 / 标签胶囊（app.css `.chip`）：高 34dp、全圆角、13sp W600。
 * 选中态为品牌浅底 + 品牌描边 + 品牌色文字；未选中为表面色 + 细描边 + 次级文字。
 * 传入 [onClick] 时可点击（语义 `selected`）；可点击时触控热区经 `minimumInteractiveComponentSize()` 扩至 ≥48dp（M5-05）。
 */
@Composable
fun ScChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = SightCraftTheme.colors
    val background: Modifier = if (selected) {
        Modifier
            .background(colors.brandSoft, CircleShape)
            .border(1.dp, colors.brandLine, CircleShape)
    } else {
        Modifier
            .background(colors.surface, CircleShape)
            .border(1.dp, colors.line, CircleShape)
    }
    val clickModifier: Modifier = if (onClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .then(if (onClick != null) Modifier.minimumInteractiveComponentSize() else Modifier)
            .height(34.dp)
            .then(background)
            .then(clickModifier)
            .semantics { this.selected = selected }
            .padding(horizontal = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = SightCraftType.chip,
            color = if (selected) colors.accent else colors.ink2,
            maxLines = 1,
        )
    }
}
