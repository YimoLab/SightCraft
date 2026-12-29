package com.sightcraft.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 设计令牌 → Compose 颜色（M0-03）。
 *
 * 唯一来源：`design/tokens.css`（D3：颜色 / 圆角 / 语义色以 tokens.css 为准）。
 * 命名与 CSS 变量一一对应：`--brand` → [brand]，`--surface-2` → [surface2]，`--r-red` → [reticleRed]，
 * 平台标签色来自 `design/README.md` 与 `design/app.css` 的 `.plat--*`。
 */
@Immutable
data class SightCraftColors(
    // Brand
    val brand: Color,
    val brandStrong: Color,
    val brandInk: Color,
    val brandSoft: Color,
    val brandLine: Color,
    val accent: Color,
    val accentInk: Color,
    // Surfaces（深色为默认）
    val bg: Color,
    val bgDeep: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val line: Color,
    val lineStrong: Color,
    // Ink
    val ink: Color,
    val ink2: Color,
    val muted: Color,
    val subtle: Color,
    val inkOnBrand: Color,
    // Signals
    val ok: Color,
    val okSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val optic: Color,
    // Reticle swatches（8 预设色，顺序同 ReticleLimits.PRESET_COLORS）
    val reticleRed: Color,
    val reticleAmber: Color,
    val reticleYellow: Color,
    val reticleGreen: Color,
    val reticleCyan: Color,
    val reticleBlue: Color,
    val reticleViolet: Color,
    val reticleWhite: Color,
    // Platform tags（手游 / 端游）
    val platformMobile: Color,
    val platformMobileSoft: Color,
    val platformMobileLine: Color,
    val platformPc: Color,
    val platformPcSoft: Color,
    val platformPcLine: Color,
    /** 深色主题为 true，浅色主题为 false。 */
    val isDark: Boolean,
) {
    /** 8 个预设准星色，顺序与编辑器色板 / `ReticleLimits.PRESET_COLORS` 一致。 */
    val reticleSwatches: List<Color>
        get() = listOf(
            reticleRed,
            reticleAmber,
            reticleYellow,
            reticleGreen,
            reticleCyan,
            reticleBlue,
            reticleViolet,
            reticleWhite,
        )
}

/** 深色主题（默认）：tokens.css `:root`。 */
val DarkSightCraftColors = SightCraftColors(
    brand = Color(0xFFFF6A1F),
    brandStrong = Color(0xFFF24E0F),
    brandInk = Color(0xFF1A0C04),
    brandSoft = Color(0x21FF6A1F), // rgba(255,106,31,.13)
    brandLine = Color(0x61FF6A1F), // rgba(255,106,31,.38)
    accent = Color(0xFFFF7A33),
    accentInk = Color(0xFF190B03),
    bg = Color(0xFF0A101A),
    bgDeep = Color(0xFF060A11),
    surface = Color(0xFF121A28),
    surface2 = Color(0xFF1A2435),
    surface3 = Color(0xFF222E42),
    line = Color(0x14FFFFFF), // rgba(255,255,255,.08)
    lineStrong = Color(0x24FFFFFF), // rgba(255,255,255,.14)
    ink = Color(0xFFF1F5F9),
    ink2 = Color(0xFFC6D0DD),
    muted = Color(0xFF93A3B8),
    subtle = Color(0xFF7C8DA4),
    inkOnBrand = Color(0xFF190B03),
    ok = Color(0xFF3DDC84),
    okSoft = Color(0x1F3DDC84), // rgba(61,220,132,.12)
    warn = Color(0xFFF5A524),
    warnSoft = Color(0x21F5A524), // rgba(245,165,36,.13)
    danger = Color(0xFFFF5D5D),
    dangerSoft = Color(0x1FFF5D5D), // rgba(255,93,93,.12)
    info = Color(0xFF4DA8FF),
    infoSoft = Color(0x1F4DA8FF), // rgba(77,168,255,.12)
    optic = Color(0xFF35D0E0),
    reticleRed = Color(0xFFFF3B30),
    reticleAmber = Color(0xFFFF8A00),
    reticleYellow = Color(0xFFFFD60A),
    reticleGreen = Color(0xFF32D74B),
    reticleCyan = Color(0xFF00E5FF),
    reticleBlue = Color(0xFF0A84FF),
    reticleViolet = Color(0xFFBF5AF2),
    reticleWhite = Color(0xFFFFFFFF),
    platformMobile = Color(0xFF62E0EE),
    platformMobileSoft = Color(0x1F35D0E0), // rgba(53,208,224,.12)
    platformMobileLine = Color(0x4D35D0E0), // rgba(53,208,224,.30)
    platformPc = Color(0xFFF5B54A),
    platformPcSoft = Color(0x1FF5A524), // rgba(245,165,36,.12)
    platformPcLine = Color(0x47F5A524), // rgba(245,165,36,.28)
    isDark = true,
)

/** 浅色主题：tokens.css `html[data-theme="light"]` 的覆盖项，其余沿用深色值。 */
val LightSightCraftColors = DarkSightCraftColors.copy(
    bg = Color(0xFFF6F7F9),
    bgDeep = Color(0xFFEEF1F5),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF1F4F8),
    surface3 = Color(0xFFE6EBF2),
    line = Color(0x140F172A), // rgba(15,23,42,.08)
    lineStrong = Color(0x240F172A), // rgba(15,23,42,.14)
    ink = Color(0xFF0F172A),
    ink2 = Color(0xFF334155),
    muted = Color(0xFF5B6B82),
    subtle = Color(0xFF64748B),
    accent = Color(0xFFD9430E),
    isDark = false,
)

val LocalSightCraftColors = staticCompositionLocalOf { DarkSightCraftColors }
