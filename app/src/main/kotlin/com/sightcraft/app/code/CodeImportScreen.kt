package com.sightcraft.app.code

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.analytics.Analytics
import com.sightcraft.app.home.ReticleCanvas
import com.sightcraft.app.presets.PresetActions
import com.sightcraft.core.data.PresetError
import com.sightcraft.core.data.PresetResult
import com.sightcraft.core.data.codec.CrossCode
import com.sightcraft.core.designsystem.component.ScBottomSheet
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonSize
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScChip
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.label
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 导入输入上限（design/code.html 计数器 `0 / 1024`）。 */
private const val MAX_INPUT = 1024

/**
 * 导入准星码（M3-05，PRD FR-03-04 / FR-03-07，design/code.html 导入面板）。
 *
 * - 三种来源：粘贴（含剪贴板一键粘贴）、扫码（运行时按需申请 CAMERA，D2）、相册识别（系统 Photo Picker，免存储 / 媒体权限）；
 * - 解析统一走 [CrossCode.decode]：成功先进入预览确认，不直接落库；失败给出明确原因（截断 / 校验失败 / 非准星码 / 版本过新 / 参数越界）；
 * - 保存不覆盖现有预设：新建自定义预设；免费 3 套上限已满时，明确列出已有预设由用户点选「覆盖此预设」（[com.sightcraft.core.data.PresetRepository.update]）；
 * - 高版本码（v > 1）忽略未知字段解析，并在预览中提示「部分新样式可能不生效」；
 * - 埋点 `crosscode_import`：method = paste / scan / album，result = ok / fail（[Analytics] 仅内存 + 日志，D8 未拍板）。
 *
 * [header] 槽位用于把「导出分享 / 导入准星码」分段 Tab 放进同一滚动区域（与导出页保持一致）。
 */
@Composable
fun CodeImportTab(
    container: AppContainer,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appContext = context.applicationContext
    val controller = container.overlayController
    val presetRepository = container.presetRepository
    val presetActions = container.presetActions

    var input by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var success by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<CrossCode.Decoded?>(null) }
    var showScanner by remember { mutableStateOf(false) }

    fun parseAndPreview(raw: String, method: String) {
        val text = raw.trim().take(MAX_INPUT)
        if (text.isNotEmpty()) input = text
        when (val result = CrossCode.decode(text)) {
            is CrossCode.Result.Success -> {
                error = null
                success = null
                preview = result.code
                Analytics.record(
                    Analytics.EVENT_CROSSCODE_IMPORT,
                    mapOf(
                        Analytics.PARAM_METHOD to method,
                        Analytics.PARAM_RESULT to Analytics.RESULT_OK,
                    ),
                )
            }
            is CrossCode.Result.Failure -> {
                preview = null
                success = null
                error = result.message
                Analytics.record(
                    Analytics.EVENT_CROSSCODE_IMPORT,
                    mapOf(
                        Analytics.PARAM_METHOD to method,
                        Analytics.PARAM_RESULT to Analytics.RESULT_FAIL,
                    ),
                )
            }
        }
    }

    fun failImport(message: String, method: String) {
        preview = null
        success = null
        error = message
        Analytics.record(
            Analytics.EVENT_CROSSCODE_IMPORT,
            mapOf(
                Analytics.PARAM_METHOD to method,
                Analytics.PARAM_RESULT to Analytics.RESULT_FAIL,
            ),
        )
    }

    // 相册识别：系统 Photo Picker（免存储 / 媒体权限，仅授权所选图片的临时读取）
    val albumPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val text = withContext(Dispatchers.IO) { ImportImageDecoder.decodeQr(appContext, uri) }
                busy = false
                if (text.isNullOrBlank()) {
                    failImport("未在图片中识别到二维码，请换一张更清晰的准星码截图", Analytics.METHOD_ALBUM)
                } else {
                    parseAndPreview(text, Analytics.METHOD_ALBUM)
                }
            }
        }
    }

    var scannerDenied by remember { mutableStateOf(false) }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scannerDenied = false
            showScanner = true
        } else {
            if (scannerDenied) {
                // 第二次拒绝后系统不再弹窗：引导去应用设置，同时保留粘贴 / 相册两条路
                error = "未获得相机权限：仍可使用粘贴或相册识别导入准星码；如需扫码，请在系统设置中开启相机权限"
            } else {
                error = "未获得相机权限：仍可使用粘贴或相册识别导入准星码"
            }
            scannerDenied = true
            success = null
            Analytics.record(
                Analytics.EVENT_CROSSCODE_IMPORT,
                mapOf(
                    Analytics.PARAM_METHOD to Analytics.METHOD_SCAN,
                    Analytics.PARAM_RESULT to Analytics.RESULT_FAIL,
                ),
            )
        }
    }

    fun requestScan() {
        when {
            context.checkSelfPermission(Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED ->
                showScanner = true
            else -> cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    fun onSaved(result: ImportSaveResult) {
        preview = null
        input = ""
        error = null
        val preset = result.preset
        success = when (result.applied) {
            null -> "已保存「${preset.name}」到我的预设"
            PresetActions.ApplyOutcome.UPDATED_LIVE -> "已保存并启用「${preset.name}」：悬浮准星已实时更新"
            PresetActions.ApplyOutcome.STARTED -> "已保存并启用「${preset.name}」：悬浮准星已开启"
            PresetActions.ApplyOutcome.SELECTED_ONLY -> "已保存并选中「${preset.name}」"
            PresetActions.ApplyOutcome.NEEDS_OVERLAY_PERMISSION ->
                "已保存「${preset.name}」，但尚未授予「显示在其他应用上层」权限，准星未开启"
        }
        if (result.applied == PresetActions.ApplyOutcome.NEEDS_OVERLAY_PERMISSION) {
            runCatching {
                context.startActivity(controller.overlayPermissionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(top = 4.dp, bottom = 16.dp),
        ) {
            header()
            Spacer(Modifier.height(14.dp))
            PasteCard(
                input = input,
                onInputChange = {
                    input = it.take(MAX_INPUT)
                    error = null
                    success = null
                },
                onPaste = {
                    val text = readClipboardText(context)
                    if (text.isNullOrBlank()) {
                        preview = null
                        success = null
                        error = "剪贴板里没有可粘贴的文本"
                    } else {
                        parseAndPreview(text, Analytics.METHOD_PASTE)
                    }
                },
            )
            error?.let { message ->
                Spacer(Modifier.height(12.dp))
                ImportBanner(
                    icon = SightCraftIcons.InfoCircle,
                    iconTint = colors.danger,
                    background = colors.dangerSoft,
                    text = message,
                    textColor = colors.ink,
                )
            }
            success?.let { message ->
                Spacer(Modifier.height(12.dp))
                ImportBanner(
                    icon = SightCraftIcons.CircleCheck,
                    iconTint = colors.ok,
                    background = colors.okSoft,
                    text = message,
                    textColor = colors.ink,
                )
            }
            Spacer(Modifier.height(14.dp))
            ImportSteps()
            Spacer(Modifier.height(10.dp))
            ScanCard(onClick = { requestScan() })
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(top = 10.dp, bottom = 12.dp)
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScButton(
                text = if (busy) "识别中…" else "相册识别",
                onClick = {
                    if (!busy) {
                        albumPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }
                },
                modifier = Modifier.widthIn(min = 128.dp),
                variant = ScButtonVariant.Ghost,
                enabled = !busy,
                leadingIcon = {
                    ScIcon(
                        icon = SightCraftIcons.Scan,
                        contentDescription = null,
                        tint = colors.ink,
                        size = 18.dp,
                    )
                },
            )
            ScButton(
                text = "解析并预览",
                onClick = { parseAndPreview(input, Analytics.METHOD_PASTE) },
                modifier = Modifier.weight(1f),
                variant = ScButtonVariant.Primary,
                enabled = input.isNotBlank() && !busy,
            )
        }
    }

    preview?.let { decoded ->
        ImportPreviewSheet(
            decoded = decoded,
            presetRepository = presetRepository,
            presetActions = presetActions,
            onDismiss = { preview = null },
            onSaved = { onSaved(it) },
        )
    }

    if (showScanner) {
        QrScannerDialog(
            onDismiss = { showScanner = false },
            onScanned = { text ->
                showScanner = false
                parseAndPreview(text, Analytics.METHOD_SCAN)
            },
            onScanError = { message ->
                showScanner = false
                failImport(message, Analytics.METHOD_SCAN)
            },
        )
    }
}

private fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

// ---------------------------------------------------------------------------------------------
// 粘贴卡片（design/code.html `.imp-card`）
// ---------------------------------------------------------------------------------------------

@Composable
private fun PasteCard(
    input: String,
    onInputChange: (String) -> Unit,
    onPaste: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val areaShape = RoundedCornerShape(13.dp)
    ScCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "粘贴准星码",
                    style = SightCraftType.label.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = colors.ink,
                )
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onPaste)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScIcon(
                        icon = SightCraftIcons.Copy,
                        contentDescription = null,
                        tint = colors.accent,
                        size = 15.dp,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "粘贴",
                        style = SightCraftType.labelSm.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.accent,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            BasicTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(Color(0xFF0B1220), areaShape)
                    .border(1.dp, if (focused) colors.brandLine else colors.line, areaShape)
                    .padding(12.dp),
                textStyle = SightCraftType.monoCaption.copy(
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                    color = colors.ink,
                ),
                cursorBrush = SolidColor(colors.accent),
                interactionSource = interaction,
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (input.isEmpty()) {
                            Text(
                                text = "SC1.eyJ2IjoxLCJuIjoi...\n\n在这里粘贴好友分享的 CrossCode",
                                style = SightCraftType.monoCaption.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 18.sp,
                                    color = Color(0xFF72839A),
                                ),
                            )
                        }
                        innerTextField()
                    }
                },
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "${input.length} / $MAX_INPUT",
                style = SightCraftType.monoSmall.copy(fontSize = 10.sp),
                color = colors.muted,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 三步说明（design/code.html `.imp-steps`）
// ---------------------------------------------------------------------------------------------

@Composable
private fun ImportSteps() {
    val colors = SightCraftTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        StepRow(
            number = "01",
            text = annotatedStep(
                strongColor = colors.ink,
                baseColor = colors.ink2,
                parts = listOf("在好友的", "分享卡片" to true, "或「准星码」页复制以 ", "SC1." to true, " 开头的整段文本。"),
            ),
        )
        StepRow(
            number = "02",
            text = annotatedStep(
                strongColor = colors.ink,
                baseColor = colors.ink2,
                parts = listOf("粘贴后自动校验", "版本与参数范围" to true, "，超出范围的字段会被标记。"),
            ),
        )
        StepRow(
            number = "03",
            text = annotatedStep(
                strongColor = colors.ink,
                baseColor = colors.ink2,
                parts = listOf("解析结果会先进入", "预览" to true, "，确认无误后再保存或启用。"),
            ),
        )
    }
}

private fun annotatedStep(
    strongColor: Color,
    baseColor: Color,
    parts: List<Any>,
): AnnotatedString = buildAnnotatedString {
    for (part in parts) {
        when (part) {
            is Pair<*, *> -> withStyle(SpanStyle(color = strongColor, fontWeight = FontWeight.SemiBold)) {
                append(part.first as String)
            }
            is String -> withStyle(SpanStyle(color = baseColor)) { append(part) }
        }
    }
}

@Composable
private fun StepRow(number: String, text: AnnotatedString) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(colors.surface2, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = SightCraftType.monoSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = colors.accent,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = SightCraftType.caption,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 扫码入口（design/code.html `.imp-sample`，虚线描边）
// ---------------------------------------------------------------------------------------------

@Composable
private fun ScanCard(onClick: () -> Unit) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .drawBehind {
                drawRoundRect(
                    color = colors.lineStrong,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                    ),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                )
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScIcon(
            icon = SightCraftIcons.QrCode,
            contentDescription = null,
            tint = colors.accent,
            size = 20.dp,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "也可以直接扫码",
                style = SightCraftType.caption.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = colors.ink2,
            )
            Text(
                text = "对准好友的准星码，自动识别并填入",
                style = SightCraftType.caption,
                color = colors.muted,
            )
        }
        ScIcon(
            icon = SightCraftIcons.ChevronRight,
            contentDescription = null,
            tint = colors.muted,
            size = 18.dp,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 结果提示条（失败原因 / 保存成功）
// ---------------------------------------------------------------------------------------------

@Composable
private fun ImportBanner(
    icon: Int,
    iconTint: Color,
    background: Color,
    text: String,
    textColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ScIcon(
            icon = icon,
            contentDescription = null,
            tint = iconTint,
            size = 18.dp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = SightCraftType.caption.copy(fontWeight = FontWeight.Medium),
            color = textColor,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 预览确认弹层（M3-05）：解析结果 → 确认 → 仅保存 / 保存并启用；上限已满时明确选择覆盖对象
// ---------------------------------------------------------------------------------------------

private data class ImportSaveResult(
    val preset: Preset,
    val applied: PresetActions.ApplyOutcome?,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportPreviewSheet(
    decoded: CrossCode.Decoded,
    presetRepository: com.sightcraft.core.data.PresetRepository,
    presetActions: PresetActions,
    onDismiss: () -> Unit,
    onSaved: (ImportSaveResult) -> Unit,
) {
    val colors = SightCraftTheme.colors
    val scope = rememberCoroutineScope()
    val storedPresets by presetRepository.presets.collectAsStateWithLifecycle(initialValue = emptyList())
    val myPresets = remember(storedPresets) { storedPresets.filter { !it.isBuiltin } }

    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var overwriteMode by remember { mutableStateOf(false) }
    var pendingEnable by remember { mutableStateOf(false) }

    fun applyOutcome(preset: Preset, enable: Boolean) {
        scope.launch {
            saving = true
            val outcome = if (enable) presetActions.applyAndEnable(preset) else null
            saving = false
            onSaved(ImportSaveResult(preset, outcome))
        }
    }

    fun saveNew(enable: Boolean) {
        if (saving) return
        message = null
        scope.launch {
            saving = true
            when (val result = presetRepository.create(decoded.name, decoded.shape, decoded.params)) {
                is PresetResult.Success -> {
                    // 新建成功：按用户选择决定是否同时启用（applyAndEnable 自带运行中/未运行/缺权限分支）
                    saving = false
                    applyOutcome(result.value, enable)
                }
                is PresetResult.Failure -> {
                    saving = false
                    if (result.error == PresetError.LIMIT_REACHED) {
                        pendingEnable = enable
                        overwriteMode = true
                        message = null
                    } else {
                        message = result.error.message
                    }
                }
            }
        }
    }

    fun overwrite(target: Preset) {
        if (saving) return
        message = null
        scope.launch {
            saving = true
            when (val result = presetRepository.update(target.id, decoded.name, decoded.shape, decoded.params)) {
                is PresetResult.Success -> {
                    saving = false
                    applyOutcome(result.value, pendingEnable)
                }
                is PresetResult.Failure -> {
                    saving = false
                    message = result.error.message
                }
            }
        }
    }

    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            Text(text = "解析成功 · 预览确认", style = SightCraftType.h2, color = colors.ink)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "确认无误后再保存或启用；不会自动覆盖现有预设。",
                style = SightCraftType.captionSm,
                color = colors.muted,
            )
            Spacer(Modifier.height(12.dp))

            // 准星预览
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ReticleCanvas(
                    shape = decoded.shape,
                    params = decoded.params,
                    modifier = Modifier.size(124.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = decoded.name,
                style = SightCraftType.h2.copy(fontSize = 20.sp, lineHeight = 26.sp),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val p = decoded.params
                ScChip(text = decoded.shape.label)
                ScChip(text = "大小 ${p.size}dp")
                ScChip(text = "粗细 ${p.thickness}dp")
                ScChip(text = "描边 ${p.outline}dp")
                ScChip(text = "间隙 ${p.gap}dp")
                ScChip(text = "不透明度 ${p.alpha}%")
                ScChip(
                    text = "颜色 ${p.color}",
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    Color(
                                        com.sightcraft.core.overlay.CrosshairRenderer.colorArgb(
                                            p.color,
                                            com.sightcraft.core.model.ReticleParams.DEFAULT_COLOR,
                                        ),
                                    ),
                                ),
                        )
                    },
                )
            }

            if (decoded.newerVersion) {
                Spacer(Modifier.height(10.dp))
                ImportBanner(
                    icon = SightCraftIcons.InfoCircle,
                    iconTint = colors.warn,
                    background = colors.warnSoft,
                    text = "该准星码版本较新（v${decoded.version}），已忽略未知字段；部分新样式可能不生效。",
                    textColor = colors.ink,
                )
            }
            if (decoded.position != CrossCode.Position()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "准星码中的位置偏移不会导入：悬浮准星位置仍以你当前设置为准。",
                    style = SightCraftType.captionSm,
                    color = colors.muted,
                )
            }

            message?.let { text ->
                Spacer(Modifier.height(10.dp))
                ImportBanner(
                    icon = SightCraftIcons.InfoCircle,
                    iconTint = colors.danger,
                    background = colors.dangerSoft,
                    text = text,
                    textColor = colors.ink,
                )
            }

            Spacer(Modifier.height(14.dp))
            if (!overwriteMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ScButton(
                        text = if (saving) "保存中…" else "仅保存",
                        onClick = { saveNew(enable = false) },
                        modifier = Modifier.weight(1f),
                        variant = ScButtonVariant.Ghost,
                        enabled = !saving,
                    )
                    ScButton(
                        text = if (saving) "保存中…" else "保存并启用",
                        onClick = { saveNew(enable = true) },
                        modifier = Modifier.weight(1f),
                        variant = ScButtonVariant.Primary,
                        enabled = !saving,
                    )
                }
            } else {
                ImportBanner(
                    icon = SightCraftIcons.InfoCircle,
                    iconTint = colors.warn,
                    background = colors.warnSoft,
                    text = "自定义预设已达 ${myPresets.size} 套上限。请选择一套要覆盖的预设（原内容将被替换），或取消后先删除不需要的预设。",
                    textColor = colors.ink,
                )
                Spacer(Modifier.height(10.dp))
                myPresets.forEach { target ->
                    ScCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        onClick = { if (!saving) overwrite(target) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surface2),
                                contentAlignment = Alignment.Center,
                            ) {
                                ReticleCanvas(
                                    shape = target.shape,
                                    params = target.params.copy(size = target.params.size.coerceAtMost(24)),
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = target.name,
                                    style = SightCraftType.label.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${target.shape.label} · 大小 ${target.params.size}dp",
                                    style = SightCraftType.captionSm,
                                    color = colors.muted,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (saving) "…" else "覆盖此预设",
                                style = SightCraftType.labelSm,
                                color = colors.accent,
                            )
                        }
                    }
                }
                ScButton(
                    text = "取消",
                    onClick = {
                        if (!saving) {
                            overwriteMode = false
                            message = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    variant = ScButtonVariant.Quiet,
                    size = ScButtonSize.Sm,
                    enabled = !saving,
                )
            }
        }
    }
}
