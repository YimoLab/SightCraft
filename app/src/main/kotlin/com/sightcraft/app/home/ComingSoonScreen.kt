package com.sightcraft.app.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.designsystem.component.ScTabBar
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType

/** 「即将上线」占位页的一条功能预告。 */
data class ComingSoonFeature(
    @DrawableRes val icon: Int,
    val title: String,
    val detail: String,
    val tag: String,
)

/** 底部 Tab 占位页内容（M5-07，D7）。 */
data class ComingSoonSpec(
    val tab: ScTab,
    val title: String,
    val subtitle: String,
    val stage: String,
    val intro: String,
    val features: List<ComingSoonFeature>,
    val footnote: String,
)

/**
 * 底部 5 Tab 中尚未交付的页面占位（M5-07，D7，PRD 4.3）：
 * - 训练 / 工具：MVP 阶段显示「即将上线」占位（含功能预告与 V1 上线说明，按 design/training.html 与 converter.html 内容整理），V1 替换为正式页；
 * - 准星库 / 我的：MVP 功能但在后续迭代（W7–W8）交付，W6 先占位并提示当前可用的替代入口。
 *
 * 页面结构与设计稿一致：顶部大标题 + 副标题 → 可滚动内容 → 底部 5 Tab（当前 Tab 高亮）。
 */
@Composable
fun ComingSoonScreen(
    spec: ComingSoonSpec,
    modifier: Modifier = Modifier,
    onSelectTab: (ScTab) -> Unit = {},
) {
    val colors = SightCraftTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .drawBehind {
                // 与首页一致的顶部暖光
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0x17FF6A1F),
                            0.62f to Color(0x00FF6A1F),
                            1f to Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, -size.height * 0.08f),
                        radius = size.width * 1.25f,
                    ),
                )
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = SightCraftSpacing.pad)
                    .padding(top = 14.dp, bottom = 12.dp),
            ) {
                Text(text = spec.title, style = SightCraftType.h1, color = colors.ink)
                Spacer(Modifier.height(4.dp))
                Text(text = spec.subtitle, style = SightCraftType.label, color = colors.muted)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SightCraftSpacing.pad)
                    .padding(bottom = 20.dp),
            ) {
                StageCard(spec = spec)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "功能预告",
                    style = SightCraftType.sectionTitle,
                    color = colors.ink,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                ScCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        spec.features.forEachIndexed { index, feature ->
                            FeatureRow(feature = feature, showDivider = index != spec.features.lastIndex)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    ScIcon(
                        icon = SightCraftIcons.InfoCircle,
                        contentDescription = null,
                        tint = colors.muted,
                        size = 16.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(text = spec.footnote, style = SightCraftType.captionSm, color = colors.muted)
                }
                Spacer(Modifier.height(16.dp))
            }
            ScTabBar(active = spec.tab, onSelect = onSelectTab)
        }
    }
}

@Composable
private fun StageCard(spec: ComingSoonSpec, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    ScCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.brandSoft)
                    .border(1.dp, colors.brandLine, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ScIcon(
                    icon = spec.tab.icon,
                    contentDescription = null,
                    tint = colors.accent,
                    size = 34.dp,
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .background(colors.brandSoft, RoundedCornerShape(999.dp))
                    .border(1.dp, colors.brandLine, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = spec.stage,
                    style = SightCraftType.badge.copy(fontSize = 11.sp, letterSpacing = 0.4.sp),
                    color = colors.accent,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${spec.title}即将上线",
                style = SightCraftType.h2,
                color = colors.ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = spec.intro,
                style = SightCraftType.caption,
                color = colors.muted,
            )
        }
    }
}

@Composable
private fun FeatureRow(feature: ComingSoonFeature, showDivider: Boolean) {
    val colors = SightCraftTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(colors.surface2, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ScIcon(
                    icon = feature.icon,
                    contentDescription = null,
                    tint = colors.accent,
                    size = 19.dp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = feature.title, style = SightCraftType.label, color = colors.ink)
                Spacer(Modifier.height(2.dp))
                Text(text = feature.detail, style = SightCraftType.captionSm, color = colors.muted)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = feature.tag,
                style = SightCraftType.monoSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.subtle,
            )
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(1.dp)
                    .background(colors.line),
            )
        }
    }
}

/** 5 个 Tab 的占位页配置（首页不占位；训练 / 工具按 D7 显示 V1 上线说明，准星库 / 我的为后续迭代占位）。 */
object ComingSoonPages {

    private const val V1_STAGE = "即将上线 · V1 版本"
    private const val NEXT_STAGE = "即将上线 · 后续版本"

    fun specFor(tab: ScTab): ComingSoonSpec = when (tab) {
        ScTab.Training -> ComingSoonSpec(
            tab = ScTab.Training,
            title = "训练",
            subtitle = "每天 10 分钟，练在有反馈的地方。",
            stage = V1_STAGE,
            intro = "反应训练大厅、实时结算与 30 天数据报告将在 V1 版本上线；MVP 阶段先专注把准星调好。",
            features = listOf(
                ComingSoonFeature(SightCraftIcons.Activity, "反应点靶", "看到即点，练最快出手", "60 秒"),
                ComingSoonFeature(SightCraftIcons.Reticle, "跟枪追踪", "稳住准星，持续跟住移动目标", "中速"),
                ComingSoonFeature(SightCraftIcons.Search, "微调点选", "小目标连点，练最后几毫米", "60 秒"),
                ComingSoonFeature(SightCraftIcons.Clock, "节奏点按", "卡准节拍，在收缩前命中", "中速"),
                ComingSoonFeature(SightCraftIcons.ChartLine, "数据报告", "近 30 天趋势与各玩法最佳成绩", "V1"),
            ),
            footnote = "训练功能随 V1 版本上线，届时本页替换为训练大厅（design/training.html）。当前版本可先在首页调好准星并在游戏内练习。",
        )

        ScTab.Tools -> ComingSoonSpec(
            tab = ScTab.Tools,
            title = "工具",
            subtitle = "换设备，不换手感。",
            stage = V1_STAGE,
            intro = "灵敏度换算器与游戏库将在 V1 版本上线；本工具只做数学换算与参考，不修改游戏设置、不读取已安装应用。",
            features = listOf(
                ComingSoonFeature(SightCraftIcons.Adjustments, "灵敏度换算", "手游陀螺仪 / 端游 eDPI 双模式，给出 ±5% 容差区间", "V1"),
                ComingSoonFeature(SightCraftIcons.DeviceMobile, "游戏库", "手游 9 款 / 端游 6 款社区经验配置（非官方，仅供参考）", "V1"),
                ComingSoonFeature(SightCraftIcons.ChartBar, "计算过程与对照表", "每个结果附计算过程、多机型 / 多 DPI 对照", "V1"),
                ComingSoonFeature(SightCraftIcons.Share, "分享图与方案", "生成带水印的结果图，保存到我的方案", "V1"),
            ),
            footnote = "工具页随 V1 版本上线，届时本页替换为灵敏度换算器（design/converter.html）。",
        )

        ScTab.Presets -> ComingSoonSpec(
            tab = ScTab.Presets,
            title = "准星库",
            subtitle = "手游、端游的准星，都收在这里。",
            stage = NEXT_STAGE,
            intro = "预设管理与官方模板浏览正在开发中；当前可先用首页快捷预设、小窗菜单和准星码导入 / 导出。",
            features = listOf(
                ComingSoonFeature(SightCraftIcons.Reticle, "我的预设 / 官方模板", "12 套官方模板按平台与玩法筛选", "MVP"),
                ComingSoonFeature(SightCraftIcons.Plus, "新建 / 复制 / 删除", "免费 3 套自定义预设，Pro 不限", "MVP"),
                ComingSoonFeature(SightCraftIcons.Upload, "拖动排序", "长按拖动，按使用习惯排列", "MVP"),
                ComingSoonFeature(SightCraftIcons.Check, "一键应用", "应用 / 应用并开启，实时同步悬浮准星", "MVP"),
            ),
            footnote = "本页为占位页：准星库（M5-02）在 W8 交付后替换。当前可从首页「快捷预设 · 管理」或准星码页导入 / 导出预设。",
        )

        ScTab.Profile -> ComingSoonSpec(
            tab = ScTab.Profile,
            title = "我的",
            subtitle = "离线模式 · 数据只保存在这台设备。",
            stage = NEXT_STAGE,
            intro = "本地玩家卡、偏好与工具、通知 / 振动设置、权限与保活自检正在开发中。",
            features = listOf(
                ComingSoonFeature(SightCraftIcons.User, "本地玩家卡", "我的准星数与训练统计（V1 接真实数据）", "MVP"),
                ComingSoonFeature(SightCraftIcons.Bell, "通知 / 振动", "常驻通知开关与操作反馈振动（设置可关）", "MVP"),
                ComingSoonFeature(SightCraftIcons.ShieldCheck, "权限与保活自检", "悬浮窗 / 电池优化 / 通知权限与后台自检", "MVP"),
                ComingSoonFeature(SightCraftIcons.Settings, "外观与清除数据", "深浅色主题、隐私政策与关于、清除本地数据", "MVP"),
            ),
            footnote = "本页为占位页：我的 / 设置（M5-04）在 W7–W8 交付后替换。",
        )

        ScTab.Home -> ComingSoonSpec(
            tab = ScTab.Home,
            title = "首页",
            subtitle = "",
            stage = "",
            intro = "",
            features = emptyList(),
            footnote = "",
        )
    }
}
