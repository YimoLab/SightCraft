package com.sightcraft.app.presets

import androidx.compose.ui.graphics.Color
import com.sightcraft.core.designsystem.component.ScPlatform
import com.sightcraft.core.designsystem.theme.SightCraftColors
import com.sightcraft.core.model.TemplatePlatform
import com.sightcraft.core.model.TemplateFilter
import java.util.Locale

/** 模板平台元数据 → 设计系统平台标签（手游 / 端游 / 双端）。 */
fun TemplatePlatform.toScPlatform(): ScPlatform = when (this) {
    TemplatePlatform.MOBILE -> ScPlatform.Mobile
    TemplatePlatform.PC -> ScPlatform.Pc
    TemplatePlatform.BOTH -> ScPlatform.Both
}

/** 模板卡片副行里平台文字的颜色（与 ScPlatformTag 同色系：手游青 / 端游琥珀 / 双端中性）。 */
fun TemplatePlatform.metaTextColor(colors: SightCraftColors): Color = when (this) {
    TemplatePlatform.MOBILE -> colors.platformMobile
    TemplatePlatform.PC -> colors.platformPc
    TemplatePlatform.BOTH -> colors.muted
}

/** 筛选条角标右侧的等宽计数文案：全部 → `ALL 12`；其余 → `手游 8` / `高对比 2`。 */
fun TemplateFilter.countLabel(count: Int): String =
    if (this == TemplateFilter.ALL) "ALL $count" else "${label.uppercase(Locale.ROOT)} $count"
