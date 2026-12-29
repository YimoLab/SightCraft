package com.sightcraft.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType

/** 徽标色调（app.css `.badge--brand / --ok / --info / --warn / --danger`）。 */
enum class ScBadgeTone { Neutral, Brand, Ok, Info, Warn, Danger }

/**
 * 小徽标（app.css `.badge`）：高 22dp、圆角 7dp、10sp W700，如「编辑精选」「PRO」「NEW」。
 */
@Composable
fun ScBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: ScBadgeTone = ScBadgeTone.Neutral,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(7.dp)
    val background: Color
    val border: Color
    val content: Color
    when (tone) {
        ScBadgeTone.Neutral -> {
            background = colors.surface2
            border = colors.line
            content = colors.ink2
        }
        ScBadgeTone.Brand -> {
            background = colors.brandSoft
            border = Color(0x40FF6A1F) // rgba(255,106,31,.25)
            content = colors.accent
        }
        ScBadgeTone.Ok -> {
            background = colors.okSoft
            border = Color(0x383DDC84) // rgba(61,220,132,.22)
            content = colors.ok
        }
        ScBadgeTone.Info -> {
            background = colors.infoSoft
            border = Color(0x384DA8FF) // rgba(77,168,255,.22)
            content = colors.info
        }
        ScBadgeTone.Warn -> {
            background = Color(0x24F5A524) // rgba(245,165,36,.14)
            border = Color(0x47F5A524) // rgba(245,165,36,.28)
            content = colors.warn
        }
        ScBadgeTone.Danger -> {
            background = colors.dangerSoft
            border = Color(0x38FF5D5D) // rgba(255,93,93,.22)
            content = colors.danger
        }
    }
    Box(
        modifier = modifier
            .height(22.dp)
            .background(background, shape)
            .border(1.dp, border, shape)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = SightCraftType.badge, color = content, maxLines = 1)
    }
}

/** 平台标签类型：手游 / 端游 / 双端。 */
enum class ScPlatform(val label: String) {
    Mobile("手游"),
    Pc("端游"),
    Both("双端"),
}

/** 平台标签（app.css `.plat--mobile` 青色 / `.plat--pc` 琥珀色 / `.plat--both` 双端）。高 20dp、圆角 6dp。 */
@Composable
fun ScPlatformTag(
    platform: ScPlatform,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(6.dp)
    val background: Color = when (platform) {
        ScPlatform.Mobile -> colors.platformMobileSoft
        ScPlatform.Pc -> colors.platformPcSoft
        ScPlatform.Both -> colors.surface2
    }
    val border: Color = when (platform) {
        ScPlatform.Mobile -> colors.platformMobileLine
        ScPlatform.Pc -> colors.platformPcLine
        ScPlatform.Both -> colors.lineStrong
    }
    val content: Color = when (platform) {
        ScPlatform.Mobile -> colors.platformMobile
        ScPlatform.Pc -> colors.platformPc
        ScPlatform.Both -> colors.ink2
    }
    Box(
        modifier = modifier
            .height(20.dp)
            .background(background, shape)
            .border(1.dp, border, shape)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = platform.label, style = SightCraftType.badge, color = content, maxLines = 1)
    }
}

/**
 * 状态圆点（home.html `.live-dot` / `.status-dot`）：实心 7dp + 同色 14% 光晕环。
 * [on] 为 true 时用 `--ok` 绿色，否则用 [color] 或 `--subtle`。
 */
@Composable
fun ScStatusDot(
    on: Boolean,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    val colors = SightCraftTheme.colors
    val dot = color ?: if (on) colors.ok else colors.subtle
    Canvas(modifier = modifier.size(13.dp)) {
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = dot.copy(alpha = 0.14f), radius = size.minDimension / 2f, center = center)
        drawCircle(color = dot, radius = 3.5.dp.toPx(), center = center)
    }
}
