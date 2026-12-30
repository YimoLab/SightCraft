package com.sightcraft.app.library

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sightcraft.app.home.ReticleFitCanvas
import com.sightcraft.app.home.reticleCanvasBackdrop
import com.sightcraft.app.presets.toScPlatform
import com.sightcraft.core.designsystem.component.ScBadge
import com.sightcraft.core.designsystem.component.ScBadgeTone
import com.sightcraft.core.designsystem.component.ScBottomSheet
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonSize
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScPlatformTag
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.BuiltinTemplate
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleLimits
import com.sightcraft.core.model.label

/**
 * 准星库（M5-02，W8）的底部弹层集合：
 * - [PresetActionsSheet]：长按「我的预设」卡片弹出的操作菜单（应用 / 应用并开启 / 编辑 / 重命名 / 复制 / 调整顺序 / 删除）；
 * - [RenamePresetSheet]：重命名（1–16 字，超出截断，非法名称行内报错）；
 * - [DeletePresetSheet]：删除二级确认（危险按钮，文案说明是否正在使用）；
 * - [ReorderPresetsSheet]：调整「我的预设」顺序（上移 / 下移箭头，每次移动即落盘）；
 * - [TemplateDetailSheet]：官方模板详情（实时预览、参数摘要、应用 / 应用并开启 / 保存到我的预设 / 复制并编辑）。
 */

/** 弹层里的操作行：图标盒 + 标题 +（可选）说明。 */
@Composable
private fun SheetActionRow(
    @DrawableRes icon: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tint: Color? = null,
) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(if (tint != null) colors.dangerSoft else colors.surface2, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            ScIcon(icon = icon, contentDescription = null, tint = tint ?: colors.ink2, size = 17.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = SightCraftType.label.copy(fontWeight = FontWeight.W600),
                color = tint ?: colors.ink,
                maxLines = 1,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = SightCraftType.captionSm,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 我的预设 · 长按操作菜单
// ---------------------------------------------------------------------------------------------

@Composable
internal fun PresetActionsSheet(
    preset: Preset,
    active: Boolean,
    canReorder: Boolean,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
    onApplyAndEnable: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onReorder: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .reticleCanvasBackdrop(gridStep = 11.dp, gridAlpha = 0.03f),
                    contentAlignment = Alignment.Center,
                ) {
                    ReticleFitCanvas(
                        shape = preset.shape,
                        params = preset.params,
                        outerDiameter = 30.dp,
                        maxZoom = 3f,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = preset.name,
                            style = SightCraftType.h2,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (active) ScBadge(text = "使用中", tone = ScBadgeTone.Brand)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${preset.shape.label} · ${preset.params.size} dp",
                        style = SightCraftType.captionSm,
                        color = colors.muted,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            SheetActionRow(
                icon = SightCraftIcons.Check,
                title = "应用",
                subtitle = "立即切换当前准星",
                onClick = onApply,
            )
            SheetActionRow(
                icon = SightCraftIcons.PlayerPlay,
                title = "应用并开启",
                subtitle = "切换并启动悬浮准星",
                onClick = onApplyAndEnable,
            )
            SheetActionRow(
                icon = SightCraftIcons.Adjustments,
                title = "编辑",
                subtitle = "应用后进入编辑页",
                onClick = onEdit,
            )
            SheetActionRow(
                icon = SightCraftIcons.Pencil,
                title = "重命名",
                onClick = onRename,
            )
            SheetActionRow(
                icon = SightCraftIcons.Copy,
                title = "复制",
                subtitle = "得到一套新的自定义预设（计入免费 3 套上限）",
                onClick = onDuplicate,
            )
            if (canReorder) {
                SheetActionRow(
                    icon = SightCraftIcons.ArrowUp,
                    title = "调整顺序",
                    subtitle = "调整「我的预设」与首页快捷预设的顺序",
                    onClick = onReorder,
                )
            }
            SheetActionRow(
                icon = SightCraftIcons.X,
                title = "删除",
                subtitle = "永久删除，需二次确认",
                tint = colors.danger,
                onClick = onDelete,
            )
            Spacer(Modifier.height(10.dp))
            ScButton(
                text = "取消",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                variant = ScButtonVariant.Ghost,
                size = ScButtonSize.Sm,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 重命名
// ---------------------------------------------------------------------------------------------

@Composable
internal fun RenamePresetSheet(
    preset: Preset,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = SightCraftTheme.colors
    var name by remember(preset.id) { mutableStateOf(preset.name) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val count = name.codePointCount(0, name.length)
    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            Text(text = "重命名", style = SightCraftType.h2, color = colors.ink)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "名称 ${ReticleLimits.NAME_MAX_LENGTH} 个字符以内，仅保存在本机。",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(12.dp))
            val shape = RoundedCornerShape(12.dp)
            BasicTextField(
                value = name,
                onValueChange = { raw ->
                    // 限制 16 个 code point（不拆代理对）
                    if (raw.codePointCount(0, raw.length) <= ReticleLimits.NAME_MAX_LENGTH) {
                        name = raw
                    } else {
                        name = raw.substring(0, raw.offsetByCodePoints(0, ReticleLimits.NAME_MAX_LENGTH))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Color(0xFF0B1220), shape)
                    .border(
                        1.dp,
                        when {
                            error != null -> colors.danger
                            focused -> colors.brandLine
                            else -> colors.line
                        },
                        shape,
                    )
                    .padding(horizontal = 12.dp),
                singleLine = true,
                textStyle = SightCraftType.label.copy(fontSize = 15.sp, color = colors.ink),
                cursorBrush = SolidColor(colors.accent),
                interactionSource = interaction,
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (name.isEmpty()) {
                            Text(
                                text = "输入预设名称",
                                style = SightCraftType.label.copy(fontSize = 15.sp),
                                color = colors.subtle,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = error ?: "",
                    style = SightCraftType.captionSm,
                    color = colors.danger,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$count / ${ReticleLimits.NAME_MAX_LENGTH}",
                    style = SightCraftType.monoSmall.copy(fontSize = 10.sp),
                    color = colors.muted,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Ghost,
                    size = ScButtonSize.Sm,
                )
                ScButton(
                    text = "保存",
                    onClick = { onConfirm(name) },
                    modifier = Modifier.weight(1f),
                    size = ScButtonSize.Sm,
                    enabled = name.isNotBlank(),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 删除二级确认
// ---------------------------------------------------------------------------------------------

@Composable
internal fun DeletePresetSheet(
    name: String,
    isActive: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            Text(text = "删除预设？", style = SightCraftType.h2, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "「$name」将被永久删除，无法恢复。" +
                    if (isActive) "当前正在使用它，删除后会自动切换到其他预设。" else "",
                style = SightCraftType.label,
                color = colors.ink2,
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Ghost,
                    size = ScButtonSize.Sm,
                )
                ScButton(
                    text = "确认删除",
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Danger,
                    size = ScButtonSize.Sm,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 调整顺序（我的预设）
// ---------------------------------------------------------------------------------------------

@Composable
internal fun ReorderPresetsSheet(
    presets: List<Preset>,
    onDismiss: () -> Unit,
    onMove: (List<String>) -> Unit,
) {
    val colors = SightCraftTheme.colors
    // 弹层打开期间维护本地顺序（移动即回调落盘，仓库成功后父子列表一致）
    var order by remember { mutableStateOf(presets.map { it.id }) }
    val byId = presets.associateBy { it.id }
    val items = order.mapNotNull { byId[it] }

    fun move(from: Int, to: Int) {
        if (from !in items.indices || to !in items.indices) return
        val next = order.toMutableList()
        val moved = next.removeAt(from)
        next.add(to, moved)
        order = next
        onMove(next)
    }

    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            Text(text = "调整顺序", style = SightCraftType.h2, color = colors.ink)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "调整「我的预设」与首页快捷预设的展示顺序，改动立即保存。",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(12.dp))
            items.forEachIndexed { index, preset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${index + 1}",
                        style = SightCraftType.monoSmall.copy(fontSize = 11.sp),
                        color = colors.muted,
                        modifier = Modifier.width(14.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .reticleCanvasBackdrop(gridStep = 10.dp, gridAlpha = 0.03f),
                        contentAlignment = Alignment.Center,
                    ) {
                        ReticleFitCanvas(
                            shape = preset.shape,
                            params = preset.params,
                            outerDiameter = 22.dp,
                            maxZoom = 3f,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.name,
                            style = SightCraftType.label.copy(fontWeight = FontWeight.W600),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${preset.shape.label} · ${preset.params.size} dp",
                            style = SightCraftType.captionSm,
                            color = colors.muted,
                            maxLines = 1,
                        )
                    }
                    ReorderArrow(
                        up = true,
                        enabled = index > 0,
                        description = "上移「${preset.name}」",
                        onClick = { move(index, index - 1) },
                    )
                    ReorderArrow(
                        up = false,
                        enabled = index < items.lastIndex,
                        description = "下移「${preset.name}」",
                        onClick = { move(index, index + 1) },
                    )
                }
                if (index < items.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp)
                            .height(1.dp)
                            .background(colors.line),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            ScButton(
                text = "完成",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                size = ScButtonSize.Sm,
            )
        }
    }
}

@Composable
private fun ReorderArrow(
    up: Boolean,
    enabled: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) colors.surface2 else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        ScIcon(
            icon = SightCraftIcons.ArrowUp,
            contentDescription = null,
            modifier = Modifier.rotate(if (up) 0f else 180f),
            tint = if (enabled) colors.ink2 else colors.subtle.copy(alpha = 0.35f),
            size = 18.dp,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 官方模板详情
// ---------------------------------------------------------------------------------------------

@Composable
internal fun TemplateDetailSheet(
    template: BuiltinTemplate,
    active: Boolean,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
    onApplyAndEnable: () -> Unit,
    onSaveToMine: () -> Unit,
    onCopyAndEdit: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            val canvasShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(canvasShape)
                    .reticleCanvasBackdrop(gridStep = 22.dp, gridAlpha = 0.045f)
                    .border(1.dp, colors.line, canvasShape),
            ) {
                ReticleFitCanvas(
                    shape = template.shape,
                    params = template.params,
                    outerDiameter = 72.dp,
                    maxZoom = 3.2f,
                    modifier = Modifier.align(Alignment.Center).size(120.dp, 120.dp),
                )
                ScBadge(
                    text = if (template.pro) "可试用" else "免费",
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    tone = ScBadgeTone.Neutral,
                )
                if (template.pro) {
                    ScBadge(
                        text = "PRO",
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                        tone = ScBadgeTone.Warn,
                    )
                }
                if (active) {
                    ScBadge(
                        text = "使用中",
                        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                        tone = ScBadgeTone.Brand,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = template.name,
                    style = SightCraftType.h2,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                ScPlatformTag(platform = template.platform.toScPlatform())
                Text(text = template.category, style = SightCraftType.captionSm, color = colors.muted)
            }
            Spacer(Modifier.height(4.dp))
            Text(text = template.description, style = SightCraftType.caption, color = colors.muted)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface2, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailParam("大小", "${template.params.size} dp")
                DetailParam("粗细", "${template.params.thickness}")
                DetailParam("描边", "${template.params.outline}")
                DetailParam("留空", "${template.params.gap}%")
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScButton(
                    text = "应用",
                    onClick = onApply,
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Ghost,
                    size = ScButtonSize.Sm,
                )
                ScButton(
                    text = "应用并开启",
                    onClick = onApplyAndEnable,
                    modifier = Modifier.weight(1f),
                    size = ScButtonSize.Sm,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScButton(
                    text = "保存到我的预设",
                    onClick = onSaveToMine,
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Tint,
                    size = ScButtonSize.Sm,
                )
                ScButton(
                    text = "复制并编辑",
                    onClick = onCopyAndEdit,
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Ghost,
                    size = ScButtonSize.Sm,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "官方模板保持只读：应用不会改动模板本身；「保存到我的预设」会复制一套可编辑的自定义预设（计入免费 3 套上限）。",
                style = SightCraftType.captionSm,
                color = colors.muted,
            )
        }
    }
}

@Composable
private fun RowScope.DetailParam(label: String, value: String) {
    val colors = SightCraftTheme.colors
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = label,
            style = SightCraftType.captionSm.copy(fontSize = 10.sp, lineHeight = 13.sp),
            color = colors.muted,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = SightCraftType.monoSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = colors.ink,
            maxLines = 1,
        )
    }
}
