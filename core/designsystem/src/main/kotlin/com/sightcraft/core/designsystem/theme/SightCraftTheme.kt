package com.sightcraft.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * SightCraft 设计系统主题（M0-03）。
 *
 * - 默认深色（PRD 7.3「深色科技风为默认」）；`darkTheme = false` 时使用 tokens.css 的浅色覆盖。
 * - 令牌通过 [SightCraftTheme.colors] 读取；Material3 组件（BottomSheet / Slider 等）通过映射后的
 *   `MaterialTheme.colorScheme` 自动取到品牌色。
 * - 应用层把 `AppSettings.themeMode`（SYSTEM / LIGHT / DARK）折算成 [darkTheme] 传入。
 */
@Composable
fun SightCraftTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkSightCraftColors else LightSightCraftColors
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.accentInk,
            primaryContainer = colors.brandSoft,
            onPrimaryContainer = colors.accent,
            secondary = colors.optic,
            onSecondary = colors.bgDeep,
            tertiary = colors.info,
            onTertiary = colors.bgDeep,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surface2,
            onSurfaceVariant = colors.ink2,
            surfaceContainerLowest = colors.bgDeep,
            surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surface2,
            surfaceContainerHighest = colors.surface3,
            outline = colors.lineStrong,
            outlineVariant = colors.line,
            error = colors.danger,
            onError = Color.White,
            scrim = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.accentInk,
            primaryContainer = colors.brandSoft,
            onPrimaryContainer = colors.accent,
            secondary = colors.optic,
            onSecondary = Color.White,
            tertiary = colors.info,
            onTertiary = Color.White,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surface2,
            onSurfaceVariant = colors.ink2,
            surfaceContainerLowest = colors.surface,
            surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surface2,
            surfaceContainerHighest = colors.surface3,
            outline = colors.lineStrong,
            outlineVariant = colors.line,
            error = colors.danger,
            onError = Color.White,
            scrim = Color.Black,
        )
    }
    CompositionLocalProvider(LocalSightCraftColors provides colors) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}

/** 设计系统入口对象：`SightCraftTheme.colors.xxx` 读取当前主题令牌。 */
object SightCraftTheme {
    val colors: SightCraftColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSightCraftColors.current

    /** 按系统深浅色选择（供 `ThemeMode.SYSTEM` 使用）。 */
    @Composable
    @ReadOnlyComposable
    fun isSystemDark(): Boolean = isSystemInDarkTheme()
}
