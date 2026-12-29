package com.sightcraft.app.code

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sightcraft.app.AppContainer
import com.sightcraft.app.analytics.Analytics
import com.sightcraft.app.share.ShareCardRenderer
import com.sightcraft.app.share.ShareCardStore
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.data.codec.CrossCode
import com.sightcraft.core.data.codec.QrCodeEncoder
import com.sightcraft.core.designsystem.component.ScBottomSheet
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonSize
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScTopBar
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.label
import com.sightcraft.core.overlay.CrosshairRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 准星码页（M3-04，design/code.html）：「导出分享」Tab 已落地——票券式准星码卡片（二维码 + CrossCode）、
 * 复制准星码、分享卡片（M3-07）；「导入准星码」Tab 为 M3-05（W6）占位。
 *
 * - 导出对象 = 当前生效预设（`OverlayState.activePresetId`，缺失时取第一套 / 首装推荐），准星码用 [CrossCode.encode] 现场生成；
 * - 二维码由 [QrCodeEncoder]（ZXing Core）离线生成，不联网、不申请权限；
 * - 埋点 `preset_export`：method = qr / copy / share，result = ok / fail（[Analytics] 仅内存 + 日志，D8 未拍板）。
 */
@Composable
fun CodeExportRoute(container: AppContainer, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = SightCraftTheme.colors

    var persisted by remember { mutableStateOf<PersistedState?>(null) }
    LaunchedEffect(container) {
        container.stateRepository.state.collect { persisted = it }
    }
    var storedPresets by remember { mutableStateOf<List<Preset>>(emptyList()) }
    LaunchedEffect(container) {
        container.presetRepository.presets.collect { storedPresets = it }
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    val activeId = persisted?.overlay?.activePresetId
    val myPresets = remember(storedPresets) { storedPresets.filter { !it.isBuiltin } }
    val preset: Preset = remember(storedPresets, activeId) {
        storedPresets.firstOrNull { it.id == activeId }
            ?: storedPresets.firstOrNull()
            ?: fallbackPreset()
    }
    val subtitle = remember(preset.id, preset.name) { presetSubtitle(preset) }
    val presetIndex = myPresets.indexOfFirst { it.id == preset.id }.let { if (it >= 0) it else 0 }
    val badge = remember(presetIndex) { CodeTicketFormat.presetBadge(presetIndex) }

    val code = remember(preset) {
        runCatching { CrossCode.encode(preset.name, preset.shape, preset.params) }.getOrDefault("")
    }
    val serial = remember(code) { CodeTicketFormat.serialNumber(code) }
    val qrBitmap = remember(code) {
        QrCodeEncoder.encode(code, sizePx = 512)?.let { matrix ->
            Bitmap.createBitmap(matrix.pixels, matrix.size, matrix.size, Bitmap.Config.ARGB_8888)
        }
    }

    // 埋点：二维码已展示（method = qr）
    LaunchedEffect(code, qrBitmap != null) {
        if (code.isNotEmpty()) {
            Analytics.record(
                Analytics.EVENT_PRESET_EXPORT,
                mapOf(
                    Analytics.PARAM_METHOD to Analytics.METHOD_QR,
                    Analytics.PARAM_RESULT to if (qrBitmap != null) Analytics.RESULT_OK else Analytics.RESULT_FAIL,
                ),
            )
        }
    }

    // 复制状态：按钮文案 1.6 秒内显示「已复制」（design/code.html）
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_600)
            copied = false
        }
    }

    // 分享卡片：点击后在后台线程生成 1080×1350 位图并写入分享缓存，再弹预览
    var sharePreview by remember { mutableStateOf<ShareCardPreview?>(null) }
    var generating by remember { mutableStateOf(false) }
    val appContext = context.applicationContext

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        ScTopBar(
            title = "准星码",
            onBack = onBack,
            modifier = Modifier.statusBarsPadding(),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(top = 4.dp, bottom = 16.dp),
        ) {
            SegmentedTabs(selected = tab, onSelect = { tab = it })
            Spacer(Modifier.height(14.dp))
            if (tab == 0) {
                TicketCard(
                    preset = preset,
                    subtitle = subtitle,
                    badge = badge,
                    serial = serial,
                    qrBitmap = qrBitmap,
                )
                Spacer(Modifier.height(14.dp))
                CodeBlock(code = code)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Top) {
                    ScIcon(
                        icon = SightCraftIcons.ShieldCheck,
                        contentDescription = null,
                        tint = colors.ok,
                        size = 18.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "准星码只包含准星参数，不含账号与设备信息。好友扫码或粘贴 CrossCode 即可复刻。",
                        style = SightCraftType.caption,
                        color = colors.muted,
                    )
                }
            } else {
                ImportPlaceholder()
            }
        }
        if (tab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SightCraftSpacing.pad)
                    .padding(top = 10.dp, bottom = 12.dp)
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScButton(
                    text = if (copied) "已复制" else "复制准星码",
                    onClick = {
                        val ok = runCatching {
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(ClipData.newPlainText("CrossCode", code))
                        }.isSuccess && code.isNotEmpty()
                        copied = ok
                        Analytics.record(
                            Analytics.EVENT_PRESET_EXPORT,
                            mapOf(
                                Analytics.PARAM_METHOD to Analytics.METHOD_COPY,
                                Analytics.PARAM_RESULT to if (ok) Analytics.RESULT_OK else Analytics.RESULT_FAIL,
                            ),
                        )
                        if (!ok) Toast.makeText(context, "复制失败，请重试", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Ghost,
                    leadingIcon = {
                        ScIcon(
                            icon = if (copied) SightCraftIcons.Check else SightCraftIcons.Copy,
                            contentDescription = null,
                            tint = colors.ink,
                            size = 18.dp,
                        )
                    },
                )
                ScButton(
                    text = if (generating) "生成中…" else "分享卡片",
                    onClick = {
                        if (generating) return@ScButton
                        generating = true
                        scope.launch {
                            val result = runCatching {
                                withContext(Dispatchers.IO) {
                                    val bitmap = ShareCardRenderer.render(
                                        ShareCardRenderer.Input(
                                            presetName = preset.name,
                                            shape = preset.shape,
                                            params = preset.params,
                                            subtitle = subtitle,
                                            code = code,
                                            serial = serial,
                                            badge = badge,
                                        ),
                                    )
                                    val fileName = ShareCardStore.fileName(preset.name)
                                    val file = ShareCardStore.writeShareFile(appContext, bitmap, fileName)
                                    ShareCardPreview(bitmap = bitmap, file = file, fileName = fileName)
                                }
                            }
                            generating = false
                            result.onSuccess { preview ->
                                sharePreview = preview
                                Analytics.record(
                                    Analytics.EVENT_PRESET_EXPORT,
                                    mapOf(
                                        Analytics.PARAM_METHOD to Analytics.METHOD_SHARE,
                                        Analytics.PARAM_RESULT to Analytics.RESULT_OK,
                                    ),
                                )
                            }.onFailure { error ->
                                Analytics.record(
                                    Analytics.EVENT_PRESET_EXPORT,
                                    mapOf(
                                        Analytics.PARAM_METHOD to Analytics.METHOD_SHARE,
                                        Analytics.PARAM_RESULT to Analytics.RESULT_FAIL,
                                    ),
                                )
                                Toast.makeText(
                                    context,
                                    "分享卡片生成失败：${error.message ?: "未知错误"}",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Primary,
                    enabled = code.isNotEmpty(),
                    leadingIcon = {
                        ScIcon(
                            icon = SightCraftIcons.Share,
                            contentDescription = null,
                            tint = colors.accentInk,
                            size = 18.dp,
                        )
                    },
                )
            }
        }
    }

    sharePreview?.let { preview ->
        ShareCardSheet(
            preview = preview,
            onDismiss = { sharePreview = null },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 数据辅助
// ---------------------------------------------------------------------------------------------

private data class ShareCardPreview(
    val bitmap: Bitmap,
    val file: java.io.File,
    val fileName: String,
)

private fun fallbackPreset(): Preset {
    val template = BuiltinTemplates.recommended.first()
    return Preset(id = template.id, name = template.name, shape = template.shape, params = template.params)
}

private fun presetSubtitle(preset: Preset): String {
    val template = BuiltinTemplates.find(preset.id) ?: BuiltinTemplates.findByName(preset.name)
    return template?.description ?: "${preset.shape.label} · 自定义预设"
}

// ---------------------------------------------------------------------------------------------
// 分段 Tab（导出分享 / 导入准星码）
// ---------------------------------------------------------------------------------------------

@Composable
private fun SegmentedTabs(selected: Int, onSelect: (Int) -> Unit) {
    val colors = SightCraftTheme.colors
    val outerShape = RoundedCornerShape(14.dp)
    val innerShape = RoundedCornerShape(11.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .background(colors.surface, outerShape)
            .border(1.dp, colors.line, outerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("导出分享", "导入准星码").forEachIndexed { index, label ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(innerShape)
                    .background(if (active) colors.brandSoft else Color.Transparent)
                    .border(1.dp, if (active) colors.brandLine else Color.Transparent, innerShape)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = SightCraftType.labelSm,
                    color = if (active) colors.accent else colors.muted,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 票券式准星码卡片（design/code.html）
// ---------------------------------------------------------------------------------------------

@Composable
private fun TicketCard(
    preset: Preset,
    subtitle: String,
    badge: String,
    serial: String,
    qrBitmap: Bitmap?,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    0f to Color(0xFF18243A),
                    0.55f to Color(0xFF101928),
                    1f to Color(0xFF0C131F),
                ),
            )
            .border(1.dp, Color(0x99FF7A33), shape),
    ) {
        // 右上橙色柔光（ticket::before radial-gradient）
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to Color(0x33FF7A33),
                                0.55f to Color(0x0DFF7A33),
                                1f to Color.Transparent,
                            ),
                            center = Offset(size.width, 0f),
                            radius = size.width * 1.1f,
                        ),
                    )
                },
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                Brush.verticalGradient(listOf(Color(0xFFFF7E3A), Color(0xFFF65F17))),
                                RoundedCornerShape(8.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        ScIcon(
                            icon = SightCraftIcons.Reticle,
                            contentDescription = null,
                            tint = colors.accentInk,
                            size = 15.dp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "SIGHTCRAFT PASS",
                        style = SightCraftType.monoCaption.copy(
                            fontSize = 11.sp,
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.ink2,
                    )
                }
                Box(
                    modifier = Modifier
                        .background(Color(0x2EFF7A33), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = badge,
                        style = SightCraftType.badge,
                        color = colors.accent,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            // 二维码白底
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .background(Color.White, RoundedCornerShape(24.dp))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "准星码二维码",
                            modifier = Modifier.size(188.dp),
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.Low,
                        )
                    } else {
                        ScIcon(
                            icon = SightCraftIcons.QrCode,
                            contentDescription = null,
                            tint = Color(0xFF93A3B8),
                            size = 64.dp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = preset.name,
                style = SightCraftType.h2.copy(fontSize = 21.sp, lineHeight = 27.sp),
                color = colors.ink,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            Color(CrosshairRenderer.colorArgb(preset.params.color, ReticleParams.DEFAULT_COLOR)),
                        ),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = subtitle,
                    style = SightCraftType.caption,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DimChip("${preset.params.size}dp")
                Spacer(Modifier.width(6.dp))
                DimChip("粗 ${preset.params.thickness}")
                Spacer(Modifier.width(6.dp))
                DimChip("描边 ${preset.params.outline}")
            }
            Spacer(Modifier.height(14.dp))
            TicketDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "准星工坊 · 你的准星，你做主。",
                    style = SightCraftType.captionSm,
                    color = colors.muted,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = serial,
                    style = SightCraftType.monoSmall.copy(fontSize = 11.sp),
                    color = colors.muted,
                )
            }
        }
    }
}

@Composable
private fun DimChip(text: String) {
    val colors = SightCraftTheme.colors
    Box(
        modifier = Modifier
            .background(Color(0x14FFFFFF), RoundedCornerShape(999.dp))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, style = SightCraftType.labelSm.copy(fontSize = 11.sp), color = colors.ink2)
    }
}

/** 票券虚线分隔 + 两侧半圆缺口（缺口用页面底色，父容器已按 22dp 圆角裁剪）。 */
@Composable
private fun TicketDivider() {
    val colors = SightCraftTheme.colors
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp),
    ) {
        val cy = size.height / 2f
        val dash = 6.dp.toPx()
        val gap = 5.dp.toPx()
        val stroke = 1.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(
                color = Color(0x33FFFFFF),
                start = Offset(x, cy),
                end = Offset(minOf(x + dash, size.width), cy),
                strokeWidth = stroke,
            )
            x += dash + gap
        }
        val notch = 9.dp.toPx()
        drawCircle(color = colors.bg, radius = notch, center = Offset(0f, cy))
        drawCircle(color = colors.bg, radius = notch, center = Offset(size.width, cy))
    }
}

// ---------------------------------------------------------------------------------------------
// CrossCode 文本框
// ---------------------------------------------------------------------------------------------

@Composable
private fun CodeBlock(code: String) {
    val colors = SightCraftTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "CrossCode", style = SightCraftType.labelSm, color = colors.ink2)
            Spacer(Modifier.weight(1f))
            Text(
                text = "SC1 · ${CodeTicketFormat.characterCount(code)} 字符",
                style = SightCraftType.monoCaption,
                color = colors.muted,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface, RoundedCornerShape(14.dp))
                .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = code,
                style = SightCraftType.monoCaption.copy(fontSize = 11.sp, lineHeight = 17.sp),
                color = colors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 导入占位（M3-05 / W6）
// ---------------------------------------------------------------------------------------------

@Composable
private fun ImportPlaceholder() {
    val colors = SightCraftTheme.colors
    ScCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "导入准星码", style = SightCraftType.h3, color = colors.ink)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "粘贴文本、扫码、相册识别与解析预览将在 M3-05（W6）提供；届时解析结果会先进入预览确认，" +
                    "校验失败给出明确原因且不覆盖现有预设。",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface2, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 14.dp),
            ) {
                Text(
                    text = "SC1.…（示例：在「导出分享」页复制任意准星码即可看到完整格式）",
                    style = SightCraftType.monoCaption,
                    color = colors.subtle,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 分享卡片预览弹层（M3-07）
// ---------------------------------------------------------------------------------------------

@Composable
private fun ShareCardSheet(preview: ShareCardPreview, onDismiss: () -> Unit) {
    val colors = SightCraftTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appContext = context.applicationContext
    var saving by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf<String?>(null) }

    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            Text(text = "分享卡片", style = SightCraftType.h2, color = colors.ink)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "1080 × 1350 PNG · 离线生成",
                style = SightCraftType.captionSm,
                color = colors.muted,
            )
            Spacer(Modifier.height(12.dp))
            Image(
                bitmap = preview.bitmap.asImageBitmap(),
                contentDescription = "分享卡片预览",
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(0.76f)
                    .aspectRatio(ShareCardRenderer.WIDTH.toFloat() / ShareCardRenderer.HEIGHT.toFloat())
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Fit,
            )
            saveMessage?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(text = message, style = SightCraftType.caption, color = colors.ok)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScButton(
                    text = if (saving) "保存中…" else "保存图片",
                    onClick = {
                        if (saving) return@ScButton
                        saving = true
                        saveMessage = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                ShareCardStore.saveToGallery(appContext, preview.bitmap, preview.fileName)
                            }
                            saving = false
                            saveMessage = when (result) {
                                is ShareCardStore.SaveResult.Saved -> "已保存到${result.location}"
                                is ShareCardStore.SaveResult.Failed -> result.message
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Ghost,
                    size = ScButtonSize.Sm,
                    enabled = !saving,
                    leadingIcon = {
                        ScIcon(
                            icon = SightCraftIcons.Download,
                            contentDescription = null,
                            tint = colors.ink,
                            size = 17.dp,
                        )
                    },
                )
                ScButton(
                    text = "系统分享",
                    onClick = {
                        val ok = runCatching {
                            context.startActivity(ShareCardStore.shareIntent(context, preview.file))
                        }.isSuccess
                        if (!ok) {
                            Toast.makeText(context, "没有可用的分享应用", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Primary,
                    size = ScButtonSize.Sm,
                    leadingIcon = {
                        ScIcon(
                            icon = SightCraftIcons.Share,
                            contentDescription = null,
                            tint = colors.accentInk,
                            size = 17.dp,
                        )
                    },
                )
            }
        }
    }
}
