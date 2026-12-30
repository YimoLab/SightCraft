package com.sightcraft.app.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sightcraft.core.designsystem.component.ScBadge
import com.sightcraft.core.designsystem.component.ScBadgeTone
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScIconButton
import com.sightcraft.core.designsystem.component.ScIconButtonVariant
import com.sightcraft.core.designsystem.component.ScPlatform
import com.sightcraft.core.designsystem.component.ScPlatformTag
import com.sightcraft.core.designsystem.component.ScSectionHeader
import com.sightcraft.core.designsystem.component.ScStatusDot
import com.sightcraft.core.designsystem.component.ScSwitch
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.designsystem.component.ScTabBar
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.ReticleParams

/** 首页 UI 状态（由 [HomeRoute] 注入；预览与截图用默认值）。 */
data class HomeUiState(
    val running: Boolean = true,
    val selectedPresetIndex: Int = 0,
    val activeTab: ScTab = ScTab.Home,
    val presets: List<HomePreset> = RecommendedHomePresets,
)

/** 首页顶部提示横幅类型：通知栏入口不可用（W6 / M2-03）、悬浮窗权限被回收 / 服务已停止（W7 / M4-03）。 */
enum class HomeNoticeKind { NotificationAccess, OverlayPermission, ServiceStopped }

/** 首页顶部提示横幅内容（标题 + 说明 + 右侧动作文案与图标）。 */
data class HomeNotice(
    val kind: HomeNoticeKind,
    val title: String,
    val detail: String,
    val actionText: String,
    @DrawableRes val icon: Int,
)

/**
 * 首页内容（M0-03 原型，W2 → W3 接入真实悬浮准星控制）：按 `design/home.html` 的视觉稿用 Compose 复刻。
 *
 * - 结构：顶部品牌栏 →（可选）通知栏恢复提示横幅 → 当前准星 Hero（光学测试台 + 读数）→ 快捷预设 3 格 → 精选模板 2 卡 → 底部 5 Tab；
 * - 快捷预设三格由真实渲染器几何绘制（[ReticleCanvas] ← [com.sightcraft.core.overlay.CrosshairRenderer]），
 *   Hero 测试台与精选模板画稿是设计稿中的示意插画（[HomeArtwork] 按原 SVG 坐标复刻）；
 * - 交互由 [HomeRoute] 驱动：Hero 开关启停悬浮准星服务，点击快捷预设切换当前预设并实时作用于悬浮准星；
 *   本组件只做无状态渲染，便于预览与测试。
 */
@Composable
fun HomeContent(
    state: HomeUiState,
    modifier: Modifier = Modifier,
    notices: List<HomeNotice> = emptyList(),
    onNoticeClick: (HomeNotice) -> Unit = {},
    onToggleRunning: (Boolean) -> Unit = {},
    onSelectPreset: (Int) -> Unit = {},
    onSelectTab: (ScTab) -> Unit = {},
    onOpenCode: () -> Unit = {},
    onOpenEditor: () -> Unit = {},
    onOpenPresets: () -> Unit = {},
) {
    val colors = SightCraftTheme.colors
    val preset = state.presets.getOrNull(state.selectedPresetIndex)
        ?: state.presets.firstOrNull()
        ?: RecommendedHomePresets.first()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .drawBehind {
                // 页面顶部暖光：radial-gradient(120% 46% at 50% -8%, rgba(255,106,31,.09), transparent 62%)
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
            HomeHeader(onOpenCode = onOpenCode, modifier = Modifier.statusBarsPadding())
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SightCraftSpacing.pad)
                    .padding(top = 2.dp, bottom = 20.dp),
            ) {
                notices.forEach { notice ->
                    HomeNoticeBanner(notice = notice, onClick = { onNoticeClick(notice) })
                    Spacer(Modifier.height(10.dp))
                }
                HeroCard(
                    preset = preset,
                    running = state.running,
                    onRunningChange = onToggleRunning,
                    onEdit = onOpenEditor,
                )
                Spacer(Modifier.height(14.dp))
                QuickPresetsSection(
                    presets = state.presets,
                    selected = state.selectedPresetIndex,
                    onSelect = onSelectPreset,
                    onManage = onOpenPresets,
                )
                Spacer(Modifier.height(14.dp))
                FeaturedTemplatesSection(onAll = onOpenPresets)
            }
            ScTabBar(active = state.activeTab, onSelect = onSelectTab)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 顶部品牌栏
// ---------------------------------------------------------------------------------------------

@Composable
private fun HomeHeader(onOpenCode: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .padding(horizontal = SightCraftSpacing.pad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(text = "准星工坊", style = SightCraftType.brandName, color = colors.ink)
                Text(
                    text = "SIGHTCRAFT",
                    style = SightCraftType.brandSub,
                    color = colors.muted,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        ScIconButton(
            icon = SightCraftIcons.QrCode,
            contentDescription = "准星码（导出 / 导入）",
            onClick = onOpenCode,
            variant = ScIconButtonVariant.Glass,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Hero：当前准星
// ---------------------------------------------------------------------------------------------

@Composable
private fun HeroCard(
    preset: HomePreset,
    running: Boolean,
    onRunningChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    ScCard(modifier = modifier.fillMaxWidth()) {
        // .hero::before 红色柔光（260×260，中心 50% / 46%，rgba(255,59,48,.13) → 透明 66%）
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to Color(0x21FF3B30),
                                0.66f to Color(0x00FF3B30),
                                1f to Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, size.height * 0.46f),
                            radius = 130.dp.toPx(),
                        ),
                    )
                },
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScStatusDot(on = running)
                        Spacer(Modifier.width(4.dp)) // 光晕 3dp + 间距 4dp = 设计稿 7dp 间距
                        Text(
                            text = if (running) "当前准星 · 运行中" else "当前准星 · 已关闭",
                            style = SightCraftType.caption.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.24.sp,
                            ),
                            color = colors.muted,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(text = preset.name, style = SightCraftType.heroName, color = colors.ink)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = preset.description,
                        style = SightCraftType.caption,
                        color = colors.muted,
                    )
                }
                Column(
                    modifier = Modifier.offset(y = (-4).dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ScSwitch(checked = running, onCheckedChange = onRunningChange)
                    Text(
                        text = if (running) "已开启" else "已关闭",
                        style = SightCraftType.caption.copy(
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = colors.accent,
                    )
                }
            }
            HeroStage(running = running, onEdit = onEdit)
            HeroReadout(params = preset.params)
        }
    }
}

@Composable
private fun HeroStage(running: Boolean, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(158.dp)
            .padding(horizontal = 16.dp), // .hero 内边距 18 − stage 负外边距 2
    ) {
        HeroStageCorners(modifier = Modifier.matchParentSize())
        HeroStageIllustration(modifier = Modifier.align(Alignment.Center).size(212.dp, 158.dp))
        HeroLivePill(
            running = running,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp),
        )
        HeroEditPill(
            onClick = onEdit,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp),
        )
    }
}

@Composable
private fun HeroLivePill(running: Boolean, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .alpha(if (running) 1f else 0.35f)
            .height(44.dp)
            .background(Color(0xD1121A28), shape) // rgba(18,26,40,.82)
            .border(1.dp, colors.lineStrong, shape)
            .clip(shape)
            .clickable {}
            .padding(start = 11.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .drawBehind {
                    drawCircle(colors.optic.copy(alpha = 0.16f), radius = 6.dp.toPx())
                    drawCircle(colors.optic, radius = 3.dp.toPx())
                },
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "和平精英 · 手游",
            style = SightCraftType.captionSm.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = colors.ink2,
            maxLines = 1,
        )
        Spacer(Modifier.width(6.dp))
        ScIcon(
            icon = SightCraftIcons.ChevronRight,
            contentDescription = null,
            tint = colors.muted,
            size = 14.dp,
        )
    }
}

@Composable
private fun HeroEditPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(44.dp)
            .background(Color(0xD1121A28), shape)
            .border(1.dp, colors.lineStrong, shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(start = 11.dp, end = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScIcon(
            icon = SightCraftIcons.Pencil,
            contentDescription = null,
            tint = colors.ink2,
            size = 14.dp,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "编辑",
            style = SightCraftType.captionSm.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = colors.ink2,
            maxLines = 1,
        )
    }
}

@Composable
private fun HeroReadout(params: ReticleParams, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.line),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            ReadoutCell(key = "大小", value = params.size, modifier = Modifier.weight(1f))
            ReadoutCell(key = "粗细", value = params.thickness, modifier = Modifier.weight(1f), divider = true)
            ReadoutCell(key = "描边", value = params.outline, modifier = Modifier.weight(1f), divider = true)
        }
    }
}

@Composable
private fun ReadoutCell(
    key: String,
    value: Int,
    modifier: Modifier = Modifier,
    divider: Boolean = false,
) {
    val colors = SightCraftTheme.colors
    Column(
        modifier = modifier
            .drawBehind {
                if (divider) {
                    drawLine(
                        color = colors.line,
                        start = Offset(0f, 14.dp.toPx()),
                        end = Offset(0f, size.height - 14.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
            .padding(top = 11.dp, bottom = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = key, style = SightCraftType.readoutKey, color = colors.muted)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = value.toString(), style = SightCraftType.readoutValue, color = colors.ink)
            Spacer(Modifier.width(2.dp))
            Text(
                text = "dp",
                style = SightCraftType.readoutUnit,
                color = colors.muted,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 顶部恢复提示横幅（W6 / M2-03、W7 / M4-03）
// ---------------------------------------------------------------------------------------------

/**
 * 首页顶部恢复提示横幅：
 * - 通知栏入口不可用（Android 13+ 拒绝通知权限或渠道被关闭，W6 / M2-03）：服务本身照常运行，横幅说明原因并提供前往系统通知设置的入口；
 * - 悬浮窗权限被回收 / 准星服务已停止（W7 / M4-03，PRD FR-05-02）：横幅提供重新授权或「一键恢复」（重新应用当前预设并启动服务）。
 */
@Composable
private fun HomeNoticeBanner(notice: HomeNotice, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.warnSoft, shape)
            .border(1.dp, colors.warn.copy(alpha = 0.35f), shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(colors.warn.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            ScIcon(
                icon = notice.icon,
                contentDescription = null,
                tint = colors.warn,
                size = 18.dp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = notice.title,
                style = SightCraftType.label,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = notice.detail,
                style = SightCraftType.captionSm,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = notice.actionText, style = SightCraftType.sectionLink, color = colors.accent, maxLines = 1)
            ScIcon(
                icon = SightCraftIcons.ChevronRight,
                contentDescription = null,
                tint = colors.accent,
                size = 14.dp,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 快捷预设
// ---------------------------------------------------------------------------------------------

/**
 * 快捷预设（三格）：数据来自数据层 `PresetRepository` 的「我的预设」（M3-02 首装 3 套推荐），
 * 图标由 [ReticleCanvas] 用真实渲染器几何按真实参数绘制——图标即悬浮准星的实际样式。
 */
@Composable
private fun QuickPresetsSection(
    presets: List<HomePreset>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onManage: () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ScSectionHeader(title = "快捷预设", actionText = "管理", onActionClick = onManage)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            presets.forEachIndexed { index, preset ->
                QuickPresetTile(
                    preset = preset,
                    active = index == selected,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuickPresetTile(
    preset: HomePreset,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val shadowModifier = if (active) {
        Modifier.shadow(
            elevation = 10.dp,
            shape = shape,
            clip = false,
            ambientColor = Color(0x80FF6A1F),
            spotColor = Color(0x80FF6A1F),
        )
    } else {
        Modifier
    }
    val activeWash = if (active) {
        Modifier.background(
            Brush.verticalGradient(listOf(Color(0x29FF6A1F), Color(0x0DFF6A1F))),
            shape,
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .height(82.dp)
            .then(shadowModifier)
            .clip(shape)
            .background(colors.surface, shape)
            .then(activeWash)
            .border(1.dp, if (active) colors.brandLine else colors.line, shape)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            ReticleCanvas(
                shape = preset.shape,
                params = preset.params,
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = preset.name,
                style = SightCraftType.label.copy(lineHeight = 18.sp),
                color = if (active) colors.ink else colors.ink2,
                maxLines = 1,
            )
        }
        if (active) {
            // .q-tile__flag：6dp 品牌色圆点 + 3dp 光晕
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(12.dp)
                    .drawBehind {
                        drawCircle(colors.accent.copy(alpha = 0.16f), radius = 6.dp.toPx())
                        drawCircle(colors.accent, radius = 3.dp.toPx())
                    },
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 精选模板
// ---------------------------------------------------------------------------------------------

@Composable
private fun FeaturedTemplatesSection(modifier: Modifier = Modifier, onAll: () -> Unit = {}) {
    Column(modifier = modifier.fillMaxWidth()) {
        ScSectionHeader(title = "精选模板", actionText = "全部 12 套", onActionClick = onAll)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FeaturedCard(
                name = "极光双环",
                by = "@北城 · 6.2k 使用",
                badge = "编辑精选",
                badgeTone = ScBadgeTone.Brand,
                platform = ScPlatform.Mobile,
                art = { modifier -> FeatAuroraArt(modifier = modifier) },
                modifier = Modifier.weight(1f),
            )
            FeaturedCard(
                name = "夜航四角",
                by = "@Kite · 3.8k 使用",
                badge = "PRO",
                badgeTone = ScBadgeTone.Warn,
                platform = ScPlatform.Pc,
                art = { modifier -> FeatCornerArt(modifier = modifier) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FeaturedCard(
    name: String,
    by: String,
    badge: String,
    badgeTone: ScBadgeTone,
    platform: ScPlatform,
    art: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface, shape)
            .border(1.dp, colors.line, shape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .featCanvasBackdrop(),
        ) {
            art(Modifier.align(Alignment.Center).size(72.dp, 56.dp))
            ScBadge(
                text = badge,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                tone = badgeTone,
            )
            ScPlatformTag(
                platform = platform,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.line),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 11.dp, end = 11.dp, top = 9.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = SightCraftType.label.copy(fontWeight = FontWeight(650), lineHeight = 17.sp),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = by,
                    style = SightCraftType.captionSm.copy(fontSize = 10.sp, lineHeight = 14.sp),
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(colors.surface2, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ScIcon(
                    icon = SightCraftIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.muted,
                    size = 14.dp,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A101A, widthDp = 390, heightDp = 844)
@Composable
private fun HomeContentPreview() {
    SightCraftTheme {
        HomeContent(HomeUiState())
    }
}
