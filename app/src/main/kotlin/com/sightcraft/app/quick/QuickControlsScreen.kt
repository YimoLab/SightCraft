package com.sightcraft.app.quick

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.home.ReticleFitCanvas
import com.sightcraft.app.presets.PresetActions
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScSlider
import com.sightcraft.core.designsystem.component.ScStatusDot
import com.sightcraft.core.designsystem.component.ScSwitch
import com.sightcraft.core.designsystem.component.ScTopBar
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.AppSettings
import com.sightcraft.core.model.BallSize
import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.OverlayState
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleLimits
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.overlay.OverlayContent
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val PREVIEW_HEIGHT = 146.dp
private val WORLD_RETICLE_BOX = 62.dp

/**
 * 快捷控制页（M5-06，W8 起步；design/quick-controls.html）：从「我的 → 快捷控制」或「设置 → 快捷控制」进入。
 *
 * - 实时预览：黄昏场景 + 网格 + 游戏画面上的当前准星（受「显示准星」与透明度影响）+ 可拖动的悬浮小窗模拟
 *   （三档尺寸 48/60/72dp、锁定后橙边 + 锁标、小窗中绘制当前预设缩略；未锁定时可在预览内直接拖动，仅影响预览）；
 * - 状态条：`OVERLAY · ON / RETICLE ONLY / STANDBY / OFF`，与真实悬浮服务状态一致（[OverlayController.status]）；
 * - 开关列表：悬浮小窗（`OverlayState.ballVisible` + 实时 `setBallVisible`）、显示准星（运行中 `setReticleVisible`；
 *   未运行时「显示准星」即通过 [PresetActions.applyAndEnable] 启动悬浮层，缺权限时引导授权）、
 *   固定小窗位置（`AppSettings.ballLocked` + `setBallLocked`）、置顶显示（恒开，悬浮窗始终位于最上层）；
 * - 外观调节：准星透明度滑杆（20–100%，拖动实时更新悬浮准星，松手保存到当前自定义预设；官方模板只读、
 *   可复制后调整）、小窗尺寸三档（小 / 中 / 大 → `AppSettings.ballSize` + `setBallSize`）；
 * - 底部操作栏：「隐藏悬浮窗 / 显示悬浮窗」（两者都关时显示，恢复小窗与准星；未运行时启动悬浮层）+「完成」（回首页）。
 */
@Composable
fun QuickControlsRoute(
    container: AppContainer,
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = SightCraftTheme.colors
    val repository = container.stateRepository
    val presetRepository = container.presetRepository
    val controller = container.overlayController

    var persisted by remember { mutableStateOf<PersistedState?>(null) }
    LaunchedEffect(repository) {
        repository.state.collect { persisted = it }
    }
    var storedPresets by remember { mutableStateOf<List<Preset>>(emptyList()) }
    LaunchedEffect(container) {
        presetRepository.presets.collect { storedPresets = it }
    }
    val overlayStatus by controller.status.collectAsStateWithLifecycle()

    val settings = persisted?.settings ?: AppSettings()
    val overlay = persisted?.overlay ?: OverlayState()
    val activePreset: Preset? = remember(storedPresets, overlay.activePresetId) {
        storedPresets.firstOrNull { it.id == overlay.activePresetId }
            ?: storedPresets.firstOrNull { it.id == BuiltinTemplates.defaultRecommendedId }
            ?: storedPresets.firstOrNull()
    }
    // 预览兜底（首装模板写入前）：红点圈默认参数
    val previewShape = activePreset?.shape ?: ReticleShape.DOT_RING
    val previewParams = activePreset?.params ?: ReticleParams()
    val activeEditable = activePreset != null && !activePreset.isBuiltin

    val running = overlayStatus.running
    val retOn = running && overlayStatus.reticleVisible
    val winOn = overlay.ballVisible
    val locked = settings.ballLocked
    val hidden = running && !overlayStatus.reticleVisible && !winOn
    val allOff = !retOn && !winOn

    // 透明度：拖动期间用本地值，松手落盘；切换预设时重置
    var alphaOverride by remember(activePreset?.id) { mutableStateOf<Int?>(null) }
    val effectiveAlpha = (alphaOverride ?: previewParams.alpha)
        .coerceIn(ReticleLimits.ALPHA.first, ReticleLimits.ALPHA.last)
    val previewParamsWithAlpha = previewParams.copy(alpha = effectiveAlpha)

    val statusTitle: String
    val statusCode: String
    val statusOn: Boolean
    when {
        hidden -> {
            statusTitle = "悬浮层已隐藏 · 可在通知栏恢复"
            statusCode = "OVERLAY · OFF"
            statusOn = false
        }
        running && !winOn -> {
            statusTitle = "仅显示准星 · 悬浮小窗已关闭"
            statusCode = "OVERLAY · RETICLE ONLY"
            statusOn = true
        }
        running -> {
            statusTitle = "悬浮层正在运行 · ${if (locked) "固定位置" else "可自由拖动"}"
            statusCode = "OVERLAY · ON"
            statusOn = true
        }
        !winOn -> {
            statusTitle = "小窗与准星均已关闭"
            statusCode = "OVERLAY · STANDBY"
            statusOn = false
        }
        else -> {
            statusTitle = "悬浮层未运行 · 打开「显示准星」启动"
            statusCode = "OVERLAY · OFF"
            statusOn = false
        }
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun openOverlayPermission() {
        runCatching {
            context.startActivity(controller.overlayPermissionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    suspend fun applyAndEnableNow() {
        val preset = activePreset
        if (preset == null) {
            toast("暂无可用预设，请先在准星库创建")
            return
        }
        when (container.presetActions.applyAndEnable(preset)) {
            PresetActions.ApplyOutcome.STARTED,
            PresetActions.ApplyOutcome.UPDATED_LIVE,
            -> toast("已开启「${preset.name}」")

            PresetActions.ApplyOutcome.NEEDS_OVERLAY_PERMISSION -> {
                toast("需要允许「显示在其他应用上层」才能开启准星")
                openOverlayPermission()
            }
            else -> Unit
        }
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        ScTopBar(
            title = "快捷控制",
            onBack = onBack,
            centered = true,
            modifier = Modifier.statusBarsPadding(),
            actions = {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDone)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "完成",
                        style = SightCraftType.label.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.accent,
                        maxLines = 1,
                    )
                }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SightCraftSpacing.pad),
        ) {
            QuickPreview(
                shape = previewShape,
                params = previewParamsWithAlpha,
                ballSize = settings.ballSize,
                retOn = retOn,
                winOn = winOn,
                locked = locked,
                hidden = hidden,
            )
            Spacer(Modifier.height(9.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScStatusDot(
                    on = statusOn,
                    color = if (statusOn) colors.ok else colors.subtle,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = statusTitle,
                    style = SightCraftType.label.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.26.sp,
                    ),
                    color = colors.ink2,
                    maxLines = 2, // 1.3 倍字号下长状态文案折行而不截断（M5-05）
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusCode,
                    style = SightCraftType.monoSmall.copy(fontSize = 10.sp, letterSpacing = 0.8.sp),
                    color = colors.muted,
                    maxLines = 1,
                )
            }

            // 功能开关
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                ) {
                    QcSwitchRow(
                        icon = SightCraftIcons.DeviceMobile,
                        title = "悬浮小窗",
                        subtitle = "在屏幕最上层显示可拖动的控制圆点",
                        checked = winOn,
                        onCheckedChange = { visible ->
                            scope.launch {
                                repository.updateOverlay { it.copy(ballVisible = visible) }
                                if (running) controller.setBallVisible(visible)
                            }
                        },
                    )
                    QcSwitchRow(
                        icon = SightCraftIcons.Share,
                        title = "显示准星",
                        subtitle = "绘制当前预设「${activePreset?.name ?: "红点圈"}」",
                        checked = retOn,
                        divider = true,
                        onCheckedChange = { visible ->
                            if (visible) {
                                if (running) {
                                    controller.setReticleVisible(true)
                                    scope.launch { repository.updateOverlay { it.copy(enabled = true) } }
                                } else {
                                    scope.launch { applyAndEnableNow() }
                                }
                            } else {
                                if (running) controller.setReticleVisible(false)
                                scope.launch { repository.updateOverlay { it.copy(enabled = false) } }
                            }
                        },
                    )
                    QcSwitchRow(
                        icon = SightCraftIcons.Lock,
                        title = "固定小窗位置",
                        subtitle = "锁定后不可拖动，防手误移动",
                        checked = locked,
                        divider = true,
                        onCheckedChange = { lock ->
                            scope.launch {
                                repository.updateSettings { it.copy(ballLocked = lock) }
                                if (running) controller.setBallLocked(lock)
                            }
                        },
                    )
                    QcSwitchRow(
                        icon = SightCraftIcons.ShieldCheck,
                        title = "置顶显示",
                        subtitle = "始终位于游戏、视频与系统弹窗之上",
                        checked = true,
                        divider = true,
                        onCheckedChange = { toast("悬浮层始终位于最上层，无法关闭") },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            // 外观调节：透明度 + 小窗尺寸
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp)
                        .padding(top = 10.dp, bottom = 11.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "准星透明度",
                            style = SightCraftType.label.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight(650),
                                letterSpacing = 0.26.sp,
                            ),
                            color = colors.ink2,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = effectiveAlpha.toString(),
                            style = SightCraftType.monoSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.accent,
                        )
                        Text(
                            text = "%",
                            style = SightCraftType.captionSm.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.muted,
                            modifier = Modifier.padding(start = 2.dp),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    ScSlider(
                        value = effectiveAlpha.toFloat(),
                        onValueChange = { raw ->
                            if (activeEditable) {
                                val next = raw.roundToInt()
                                    .coerceIn(ReticleLimits.ALPHA.first, ReticleLimits.ALPHA.last)
                                alphaOverride = next
                                if (running) {
                                    controller.update(OverlayContent(previewShape, previewParams.copy(alpha = next)))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        valueRange = ReticleLimits.ALPHA.first.toFloat()..ReticleLimits.ALPHA.last.toFloat(),
                        steps = ReticleLimits.ALPHA.last - ReticleLimits.ALPHA.first - 1,
                        enabled = activeEditable,
                        onValueChangeFinished = {
                            val target = alphaOverride
                            val preset = activePreset
                            if (preset != null && !preset.isBuiltin && target != null && target != preset.params.alpha) {
                                scope.launch {
                                    presetRepository.update(
                                        preset.id,
                                        preset.name,
                                        preset.shape,
                                        preset.params.copy(alpha = target),
                                    )
                                }
                            }
                        },
                    )
                    if (!activeEditable) {
                        Text(
                            text = "官方模板只读 · 复制为我的预设后可调透明度",
                            style = SightCraftType.captionSm,
                            color = colors.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 10.dp)
                            .height(1.dp)
                            .background(colors.line),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "小窗尺寸",
                            style = SightCraftType.label.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight(650),
                                letterSpacing = 0.26.sp,
                            ),
                            color = colors.ink2,
                            modifier = Modifier.weight(1f),
                        )
                        SizeSegment(
                            selected = settings.ballSize,
                            onSelect = { size ->
                                scope.launch {
                                    repository.updateSettings { it.copy(ballSize = size) }
                                    if (running) controller.setBallSize(size)
                                }
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ScIcon(
                    icon = SightCraftIcons.InfoCircle,
                    contentDescription = null,
                    tint = colors.muted,
                    size = 14.dp,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "下拉通知栏可添加「准星快捷开关」，任意界面一键显隐。关闭固定后，可在预览中直接拖动悬浮小窗。",
                    style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 18.sp),
                    color = colors.muted,
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        // 底部操作栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(top = 10.dp, bottom = 12.dp)
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScButton(
                text = if (allOff) "显示悬浮窗" else "隐藏悬浮窗",
                onClick = {
                    if (allOff) {
                        // 恢复小窗 + 准星；悬浮层未运行时一并启动
                        if (running) {
                            controller.setReticleVisible(true)
                            controller.setBallVisible(true)
                            scope.launch {
                                repository.updateOverlay { it.copy(enabled = true, ballVisible = true) }
                            }
                        } else {
                            scope.launch {
                                repository.updateOverlay { it.copy(ballVisible = true) }
                                applyAndEnableNow()
                            }
                        }
                    } else {
                        if (running) {
                            controller.setReticleVisible(false)
                            controller.setBallVisible(false)
                        }
                        scope.launch {
                            repository.updateOverlay { it.copy(enabled = false, ballVisible = false) }
                        }
                    }
                },
                modifier = Modifier.width(150.dp),
                variant = if (allOff) ScButtonVariant.Tint else ScButtonVariant.Ghost,
            )
            ScButton(
                text = "完成",
                onClick = onDone,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 实时预览
// ---------------------------------------------------------------------------------------------

@Composable
private fun QuickPreview(
    shape: ReticleShape,
    params: ReticleParams,
    ballSize: BallSize,
    retOn: Boolean,
    winOn: Boolean,
    locked: Boolean,
    hidden: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val density = LocalDensity.current
    val shape20 = RoundedCornerShape(20.dp)
    // 悬浮小窗在预览内的位置（像素，相对预览左上角）；null = 默认右上角
    var ballPos by remember { mutableStateOf<IntOffset?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(PREVIEW_HEIGHT)
            .clip(shape20)
            .background(Color(0xFF070B13))
            .border(1.dp, colors.line, shape20),
    ) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight
        val ballPx = with(density) { ballSize.sizeDp.dp.roundToPx() }
        val marginPx = with(density) { 6.dp.roundToPx() }
        val defaultX = (widthPx - ballPx - with(density) { 18.dp.roundToPx() }).coerceAtLeast(marginPx)
        val defaultY = with(density) { 16.dp.roundToPx() }
        val maxX = (widthPx - ballPx - marginPx).coerceAtLeast(marginPx)
        val maxY = (heightPx - ballPx - marginPx).coerceAtLeast(marginPx)
        val rawPos = ballPos ?: IntOffset(defaultX, defaultY)
        val pos = IntOffset(rawPos.x.coerceIn(marginPx, maxX), rawPos.y.coerceIn(marginPx, maxY))

        // 1) 黄昏游戏场景
        SunsetWorld(modifier = Modifier.matchParentSize())
        // 2) 24dp 网格（白 5% × 50% 不透明度）
        Canvas(modifier = Modifier.matchParentSize()) {
            val step = 24.dp.toPx()
            val lineColor = Color.White.copy(alpha = 0.05f * 0.5f)
            val stroke = 1.dp.toPx()
            var x = 0f
            while (x <= size.width) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), stroke)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), stroke)
                y += step
            }
        }
        // 3) LIVE 角标
        val tagShape = RoundedCornerShape(7.dp)
        Text(
            text = "LIVE · 实时预览",
            style = SightCraftType.monoSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = colors.ink2,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 11.dp)
                .background(Color(0xB8080E18), tagShape)
                .border(1.dp, colors.line, tagShape)
                .padding(horizontal = 7.dp, vertical = 3.dp),
        )
        // 4) 游戏画面上的准星（居中 50% / 55%）
        if (!hidden && retOn) {
            val boxPx = with(density) { WORLD_RETICLE_BOX.roundToPx() }
            val retX = ((widthPx - boxPx) / 2f).roundToInt()
            val retY = (heightPx * 0.55f - boxPx / 2f).roundToInt()
            ReticleFitCanvas(
                shape = shape,
                params = params,
                outerDiameter = 42.dp,
                maxZoom = 4f,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(retX, retY) }
                    .size(WORLD_RETICLE_BOX),
            )
        }
        // 5) 可拖动悬浮小窗模拟（未锁定时可在预览内拖动）
        if (!hidden && winOn) {
            val corner = RoundedCornerShape(ballSize.cornerRadiusDp.dp)
            val dragModifier = if (locked) {
                Modifier
            } else {
                Modifier.pointerInput(ballPx, marginPx, maxX, maxY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val base = ballPos
                            ?.let { IntOffset(it.x.coerceIn(marginPx, maxX), it.y.coerceIn(marginPx, maxY)) }
                            ?: IntOffset(defaultX, defaultY)
                        ballPos = IntOffset(
                            (base.x + dragAmount.x.roundToInt()).coerceIn(marginPx, maxX),
                            (base.y + dragAmount.y.roundToInt()).coerceIn(marginPx, maxY),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .offset { pos }
                    .size(ballSize.sizeDp.dp)
                    .clip(corner)
                    .background(Color(0xE60D1421))
                    .border(1.dp, if (locked) Color(0x80FF7A33) else Color(0x33FFFFFF), corner)
                    .then(dragModifier)
                    .semantics {
                        contentDescription = if (locked) "悬浮小窗预览（已固定）" else "悬浮小窗预览（可拖动）"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (ballSize != BallSize.SMALL) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .size(3.dp)
                                        .background(Color(0x5CFFFFFF), CircleShape),
                                )
                            }
                        }
                    }
                    val iconDp = ballSize.iconSizeDp.dp
                    ReticleFitCanvas(
                        shape = shape,
                        params = params,
                        outerDiameter = iconDp * 0.62f,
                        maxZoom = 3f,
                        modifier = Modifier.size(iconDp),
                    )
                }
                if (locked) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 5.dp, y = 5.dp)
                            .size(20.dp)
                            .background(colors.accent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        ScIcon(
                            icon = SightCraftIcons.Lock,
                            contentDescription = null,
                            tint = colors.inkOnBrand,
                            size = 11.dp,
                        )
                    }
                }
            }
        }
    }
}

/** 预览用黄昏场景（design/quick-controls.html `#qcSky`，viewBox 350×174，等比铺满裁切）。 */
@Composable
private fun SunsetWorld(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val vw = 350f
        val vh = 174f
        val scale = maxOf(size.width / vw, size.height / vh)
        val dx = (size.width - vw * scale) / 2f
        val dy = (size.height - vh * scale) / 2f
        withTransform({
            translate(dx, dy)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFF17213A),
                        0.55f to Color(0xFF46304E),
                        0.86f to Color(0xFFA85546),
                        1f to Color(0xFFD98B58),
                    ),
                    startY = 0f,
                    endY = vh,
                ),
                topLeft = Offset.Zero,
                size = Size(vw, vh),
            )
            drawCircle(color = Color(0xE6FFD8A0), radius = 30f, center = Offset(262f, 92f))
            drawPath(
                path = ridgePath(
                    points = listOf(
                        0f to 100f, 46f to 82f, 92f to 98f, 150f to 74f, 208f to 100f,
                        262f to 86f, 312f to 102f, 350f to 88f,
                    ),
                    bottom = vh,
                ),
                color = Color(0xF03B2743),
            )
            drawPath(
                path = ridgePath(
                    points = listOf(
                        0f to 120f, 60f to 106f, 118f to 122f, 186f to 106f,
                        250f to 126f, 310f to 112f, 350f to 124f,
                    ),
                    bottom = vh,
                ),
                color = Color(0xFF1D172B),
            )
            drawPath(path = groundPath(vh), color = Color(0xFF0E0C17))
        }
        // 暗角：#0000 中心 50% → #04070E 72% 边缘
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(0.5f to Color.Transparent, 1f to Color(0xB804070E)),
                center = Offset(size.width / 2f, size.height / 2f),
                radius = 0.74f * hypot(size.width, size.height) / sqrt(2f),
            ),
        )
    }
}

private fun ridgePath(points: List<Pair<Float, Float>>, bottom: Float): Path = Path().apply {
    points.forEachIndexed { index, (x, y) ->
        if (index == 0) moveTo(x, y) else lineTo(x, y)
    }
    lineTo(points.last().first, bottom)
    lineTo(points.first().first, bottom)
    close()
}

private fun groundPath(bottom: Float): Path = Path().apply {
    moveTo(0f, bottom)
    lineTo(0f, 150f)
    lineTo(64f, 136f)
    lineTo(130f, 154f)
    lineTo(196f, 138f)
    lineTo(262f, 156f)
    lineTo(318f, 142f)
    lineTo(350f, 154f)
    lineTo(350f, bottom)
    close()
}

// ---------------------------------------------------------------------------------------------
// 开关列表行 / 尺寸分段
// ---------------------------------------------------------------------------------------------

@Composable
private fun QcSwitchRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    divider: Boolean = false,
) {
    val colors = SightCraftTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (divider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.line),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 51.dp)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(colors.surface2, RoundedCornerShape(10.dp))
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ScIcon(icon = icon, contentDescription = null, tint = colors.ink2, size = 17.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = SightCraftType.label.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight(650),
                        lineHeight = 21.sp,
                    ),
                    color = colors.ink,
                    maxLines = 1,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 16.sp),
                    color = colors.muted,
                    maxLines = 2,
                )
            }
            ScSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                small = true,
            )
        }
    }
}

@Composable
private fun SizeSegment(
    selected: BallSize,
    onSelect: (BallSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val outer = RoundedCornerShape(13.dp)
    Row(
        modifier = modifier
            .background(Color(0xFF0B1220), outer)
            .border(1.dp, colors.line, outer)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SizeOption(label = "小", active = selected == BallSize.SMALL) { onSelect(BallSize.SMALL) }
        SizeOption(label = "中", active = selected == BallSize.MEDIUM) { onSelect(BallSize.MEDIUM) }
        SizeOption(label = "大", active = selected == BallSize.LARGE) { onSelect(BallSize.LARGE) }
    }
}

@Composable
private fun SizeOption(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .widthIn(min = 44.dp)
            .clip(shape)
            .background(if (active) colors.surface3 else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .semantics { selected = active }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = SightCraftType.label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = if (active) colors.ink else colors.muted,
            maxLines = 1,
        )
    }
}
