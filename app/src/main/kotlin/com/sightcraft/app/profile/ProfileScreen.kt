package com.sightcraft.app.profile

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sightcraft.app.AppContainer
import com.sightcraft.core.designsystem.component.ScBadge
import com.sightcraft.core.designsystem.component.ScBadgeTone
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScIconButton
import com.sightcraft.core.designsystem.component.ScIconButtonVariant
import com.sightcraft.core.designsystem.component.ScPlatform
import com.sightcraft.core.designsystem.component.ScPlatformTag
import com.sightcraft.core.designsystem.component.ScStatusDot
import com.sightcraft.core.designsystem.component.ScSwitch
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.designsystem.component.ScTabBar
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.Preset

/**
 * 「我的」页（W7 / M5-04 起步，W8 起补齐入口，design/profile.html）：
 *
 * - 本地玩家卡：离线模式、「免费版」徽标；统计中「我的准星」取 `PresetRepository` 里非官方模板的数量（首装 3 套推荐），
 *   累计训练 / 专注时长在 V1 训练模块上线前恒为 0；
 * - SightCraft Pro 横幅：V2 会员能力，点击提示后续开放；
 * - 偏好与工具：右上角齿轮 → 设置页（[onOpenSettings]）；游戏库（V1）、深色模式（浅色主题后续版本提供，当前恒为深色）、
 *   快捷控制（→ [onOpenQuickControls]）、权限与保活自检（→ [onOpenPermission]，状态随「显示在其他应用上层」授权变化：
 *   正常 / 待处理）、准星码导入导出（→ [onOpenCode]）；
 * - 更多：模板广场（V1）；
 * - 底部 5 Tab（当前高亮「我的」）。
 */
@Composable
fun ProfileRoute(
    container: AppContainer,
    onOpenPermission: () -> Unit,
    onOpenCode: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickControls: () -> Unit,
    onSelectTab: (ScTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = SightCraftTheme.colors
    val controller = container.overlayController

    var presets by remember { mutableStateOf<List<Preset>>(emptyList()) }
    LaunchedEffect(container) {
        container.presetRepository.presets.collect { presets = it }
    }
    var overlayGranted by remember { mutableStateOf(controller.canDrawOverlays()) }
    LifecycleResumeEffect(controller) {
        overlayGranted = controller.canDrawOverlays()
        onPauseOrDispose { }
    }
    val myPresetCount = presets.count { !it.isBuiltin }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "我的",
                    style = SightCraftType.heroName.copy(
                        fontSize = 25.sp,
                        lineHeight = 30.sp,
                        letterSpacing = (-0.25).sp,
                    ),
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                ScIconButton(
                    icon = SightCraftIcons.Settings,
                    contentDescription = "设置",
                    onClick = onOpenSettings,
                    variant = ScIconButtonVariant.Glass,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SightCraftSpacing.pad)
                    .padding(bottom = 16.dp),
            ) {
                PlayerCard(myPresetCount = myPresetCount)
                Spacer(Modifier.height(10.dp))
                ProBanner(onClick = { toast("SightCraft Pro 将在 V2 版本开放") })

                GroupLabel("偏好与工具")
                ScCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ProfileListRow(
                            icon = SightCraftIcons.DeviceMobile,
                            title = "游戏库",
                            subtitle = "手游 9 款 · 端游 6 款",
                            onClick = { toast("游戏库将在 V1 版本提供") },
                        ) {
                            ScPlatformTag(platform = ScPlatform.Both)
                            Spacer(Modifier.width(4.dp))
                            ProfileChevron()
                        }
                        ProfileListRow(
                            icon = SightCraftIcons.Palette,
                            title = "深色模式",
                            subtitle = "墨蓝暗场，夜间不刺眼",
                            onClick = null,
                            divider = true,
                        ) {
                            ScSwitch(
                                checked = true,
                                onCheckedChange = { toast("浅色主题将在后续版本提供") },
                                small = true,
                            )
                        }
                        ProfileListRow(
                            icon = SightCraftIcons.Adjustments,
                            title = "快捷控制",
                            subtitle = "悬浮球 · 通知栏 · 触感反馈",
                            onClick = onOpenQuickControls,
                            divider = true,
                        ) {
                            ProfileChevron()
                        }
                        ProfileListRow(
                            icon = SightCraftIcons.ShieldCheck,
                            title = "权限与保活自检",
                            subtitle = "悬浮窗 · 电池优化 · 后台运行",
                            onClick = onOpenPermission,
                            divider = true,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ScStatusDot(
                                    on = overlayGranted,
                                    color = if (overlayGranted) colors.ok else colors.warn,
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = if (overlayGranted) "正常" else "待处理",
                                    style = SightCraftType.captionSm.copy(fontWeight = FontWeight.W600),
                                    color = if (overlayGranted) colors.ok else colors.warn,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            ProfileChevron()
                        }
                        ProfileListRow(
                            icon = SightCraftIcons.QrCode,
                            title = "准星码导入导出",
                            subtitle = "用 CrossCode 分享你的调校",
                            onClick = onOpenCode,
                            divider = true,
                        ) {
                            ProfileChevron()
                        }
                    }
                }

                GroupLabel("更多")
                ScCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ProfileListRow(
                            icon = SightCraftIcons.Star,
                            title = "模板广场",
                            subtitle = "看看大家在用什么准星",
                            onClick = { toast("模板广场将在 V1 版本开放") },
                        ) {
                            ScBadge(text = "本周热门", tone = ScBadgeTone.Brand)
                            Spacer(Modifier.width(4.dp))
                            ProfileChevron()
                        }
                    }
                }

                Text(
                    text = "SIGHT CRAFT 1.0.0 · 所有数据仅存本机",
                    style = SightCraftType.captionSm.copy(letterSpacing = 0.44.sp),
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 2.dp),
                )
            }
            ScTabBar(active = ScTab.Profile, onSelect = onSelectTab)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 本地玩家卡
// ---------------------------------------------------------------------------------------------

@Composable
private fun PlayerCard(myPresetCount: Int, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    ScCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerAvatar()
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "本地玩家",
                        style = SightCraftType.h2.copy(letterSpacing = 0.19.sp),
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = "离线模式 · 数据只保存在这台设备",
                        style = SightCraftType.caption,
                        color = colors.muted,
                        maxLines = 2, // 1.3 倍字号下折行而不截断（M5-05）
                    )
                }
                Spacer(Modifier.width(8.dp))
                ScBadge(text = "免费版", tone = ScBadgeTone.Neutral)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.line),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                StatCell(number = myPresetCount.toString(), unit = "套", label = "我的准星")
                StatCell(number = "0", unit = "局", label = "累计训练", showLeftDivider = true)
                StatCell(number = "0", unit = "分钟", label = "专注时长", showLeftDivider = true)
            }
        }
    }
}

@Composable
private fun PlayerAvatar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFFFF9A5C),
                            0.46f to Color(0xFFFF6A1F),
                            1f to Color(0xFFB93A0B),
                        ),
                        center = Offset(size.width * 0.32f, size.height * 0.26f),
                        radius = size.width * 0.85f,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val s = size.width / 36f
            val c = Offset(18f * s, 18f * s)
            val ink = Color(0xFF1A0C04)
            drawCircle(color = ink, radius = 9f * s, center = c, style = Stroke(2.6f * s, cap = StrokeCap.Round))
            drawCircle(color = ink, radius = 2.8f * s, center = c)
            val w = 2.6f * s
            drawLine(ink, Offset(18f * s, 3.5f * s), Offset(18f * s, 8.5f * s), w, StrokeCap.Round)
            drawLine(ink, Offset(18f * s, 27.5f * s), Offset(18f * s, 32.5f * s), w, StrokeCap.Round)
            drawLine(ink, Offset(3.5f * s, 18f * s), Offset(8.5f * s, 18f * s), w, StrokeCap.Round)
            drawLine(ink, Offset(27.5f * s, 18f * s), Offset(32.5f * s, 18f * s), w, StrokeCap.Round)
        }
    }
}

@Composable
private fun RowScope.StatCell(
    number: String,
    unit: String,
    label: String,
    showLeftDivider: Boolean = false,
) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = Modifier
            .weight(1f)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showLeftDivider) {
            Box(
                modifier = Modifier
                    .padding(vertical = 13.dp)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(colors.line),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 8.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = number,
                    style = SightCraftType.monoValue,
                    color = colors.ink,
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = unit,
                    style = SightCraftType.captionSm.copy(fontWeight = FontWeight.W500),
                    color = colors.muted,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = SightCraftType.captionSm.copy(fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.6.sp),
                color = colors.muted,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// SightCraft Pro 横幅
// ---------------------------------------------------------------------------------------------

@Composable
private fun ProBanner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF2A170C),
                            0.42f to Color(0xFF3A1B0C),
                            1f to Color(0xFF1A1D27),
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 1.15f, size.height * 0.9f),
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0x80FF7A33),
                            0.62f to Color(0x00FF7A33),
                            1f to Color.Transparent,
                        ),
                        center = Offset(size.width * 0.96f, size.height * 0.1f),
                        radius = size.width * 0.62f,
                    ),
                )
            }
            .border(1.dp, Color(0x5CFF8A4A), shape)
            .clickable(onClick = onClick),
    ) {
        ProDeco(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 26.dp)
                .size(150.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
                .padding(end = 64.dp),
        ) {
            Text(
                text = "SIGHTCRAFT PRO",
                style = SightCraftType.eyebrow.copy(fontSize = 10.sp, letterSpacing = 2.sp),
                color = Color(0xFFFFB48A),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "把准星，调到极致。",
                style = SightCraftType.h2.copy(fontWeight = FontWeight(750), letterSpacing = 0.38.sp),
                color = Color(0xFFFFF4EC),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "动态准星 · 全部模板 · 高级训练报告",
                style = SightCraftType.caption,
                color = Color(0xC2FFE2D0),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFFF7A33))
                    .padding(start = 14.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "了解 Pro",
                    style = SightCraftType.buttonXs.copy(fontWeight = FontWeight.W700, letterSpacing = 0.24.sp),
                    color = Color(0xFF1B0C04),
                    maxLines = 1,
                )
                Spacer(Modifier.width(2.dp))
                ScIcon(
                    icon = SightCraftIcons.ChevronRight,
                    contentDescription = null,
                    tint = Color(0xFF1B0C04),
                    size = 14.dp,
                )
            }
        }
    }
}

/** Pro 横幅右侧准星装饰（160×160 viewBox 等比缩放到 150dp）。 */
@Composable
private fun ProDeco(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.width / 160f
        val center = Offset(96f * s, 80f * s)
        drawCircle(
            color = Color(0x38FFB48A),
            radius = 64f * s,
            center = center,
            style = Stroke(
                width = 1f * s,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * s, 7f * s)),
            ),
        )
        drawCircle(color = Color(0x73FFAA78), radius = 44f * s, center = center, style = Stroke(width = 2f * s))
        drawCircle(color = Color(0xFFFFD2B5), radius = 24f * s, center = center, style = Stroke(width = 3.2f * s))
        drawCircle(color = Color(0xFFFFD2B5), radius = 8f * s, center = center)
        val line = Color(0x8CFFC8AA)
        val w = 1.4f * s
        drawLine(line, Offset(96f * s, 0f), Offset(96f * s, 38f * s), w, StrokeCap.Round)
        drawLine(line, Offset(96f * s, 122f * s), Offset(96f * s, 160f * s), w, StrokeCap.Round)
        drawLine(line, Offset(16f * s, 80f * s), Offset(54f * s, 80f * s), w, StrokeCap.Round)
        drawLine(line, Offset(138f * s, 80f * s), Offset(176f * s, 80f * s), w, StrokeCap.Round)
    }
}

// ---------------------------------------------------------------------------------------------
// 分组标题 / 列表行
// ---------------------------------------------------------------------------------------------

@Composable
private fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    Text(
        text = text,
        style = SightCraftType.caption.copy(fontWeight = FontWeight.W600, letterSpacing = 0.72.sp),
        color = colors.muted,
        modifier = modifier.padding(start = 4.dp, end = 4.dp, top = 9.dp, bottom = 6.dp),
    )
}

@Composable
private fun ProfileListRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    divider: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = SightCraftTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (divider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 57.dp)
                    .height(1.dp)
                    .background(colors.line),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = 50.dp)
                .padding(start = 13.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(colors.surface2, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ScIcon(icon = icon, contentDescription = null, tint = colors.ink2, size = 18.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = SightCraftType.label.copy(fontWeight = FontWeight.W600, letterSpacing = 0.14.sp),
                    color = colors.ink,
                    maxLines = 1,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = SightCraftType.captionSm,
                    color = colors.muted,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                content = trailing,
            )
        }
    }
}

@Composable
private fun ProfileChevron() {
    ScIcon(
        icon = SightCraftIcons.ChevronRight,
        contentDescription = null,
        tint = SightCraftTheme.colors.subtle,
        size = 17.dp,
    )
}
