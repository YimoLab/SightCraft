package com.sightcraft.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType

/** 底部主导航 5 个 Tab（design/components/tabbar.html）。 */
enum class ScTab(val label: String, @DrawableRes val icon: Int) {
    Home("首页", SightCraftIcons.Home),
    Presets("准星库", SightCraftIcons.Reticle),
    Training("训练", SightCraftIcons.Activity),
    Tools("工具", SightCraftIcons.Adjustments),
    Profile("我的", SightCraftIcons.User),
}

/**
 * 底部导航栏（M0-03）：5 个等宽 Tab；图标底座 48×30dp 圆角 11dp（`.tab__pico`），
 * 选中时品牌浅底 + 品牌描边 + 品牌色图标 / 文案，未选中为灰蓝（`#8292A8`）；顶部 1dp 分隔线 + 向上淡出的背景。
 * 自带 `navigationBarsPadding()` 适配手势条。
 */
@Composable
fun ScTabBar(
    active: ScTab,
    modifier: Modifier = Modifier,
    onSelect: (ScTab) -> Unit = {},
) {
    val colors = SightCraftTheme.colors
    val idle = if (colors.isDark) Color(0xFF8292A8) else colors.muted
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.bg.copy(alpha = 0.86f),
                        colors.bg.copy(alpha = 0.98f),
                        colors.bg,
                    ),
                ),
            )
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.line),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            ScTab.entries.forEach { tab ->
                val selected = tab == active
                val picoShape = RoundedCornerShape(11.dp)
                val picoModifier = if (selected) {
                    Modifier
                        .background(colors.brandSoft, picoShape)
                        .border(1.dp, Color(0x2EFF6A1F), picoShape) // rgba(255,106,31,.18)
                } else {
                    Modifier
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Tab) { onSelect(tab) }
                        .semantics { this.selected = selected },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 30.dp)
                            .then(picoModifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        ScIcon(
                            icon = tab.icon,
                            contentDescription = null,
                            tint = if (selected) colors.accent else idle,
                            size = 22.dp,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        style = SightCraftType.tab,
                        color = if (selected) colors.accent else idle,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
