package com.sightcraft.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.theme.SightCraftTheme

/**
 * 线性图标（`icons.svg` → Vector，24dp 网格）。
 * 尺寸对应 app.css：默认 22dp（`.icon`），`16dp` 小号（`.icon--sm`）、`13dp` 超小（`.icon--xs`）、`26dp` 大号（`.icon--lg`）。
 */
@Composable
fun ScIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = SightCraftTheme.colors.ink,
    size: Dp = 22.dp,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        tint = tint,
    )
}
