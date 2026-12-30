package com.sightcraft.app.editor

import android.content.Intent
import android.graphics.Matrix
import android.graphics.RadialGradient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.home.ReticleFitCanvas
import com.sightcraft.app.presets.PresetActions
import com.sightcraft.app.presets.toScPlatform
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.data.PresetResult
import com.sightcraft.core.designsystem.component.ScBottomSheet
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonSize
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScNumberField
import com.sightcraft.core.designsystem.component.ScPlatformTag
import com.sightcraft.core.designsystem.component.ScSlider
import com.sightcraft.core.designsystem.component.ScTopBar
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.PresetDraft
import com.sightcraft.core.model.ReticleLimits
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.model.TemplatePlatform
import com.sightcraft.core.model.label
import com.sightcraft.core.model.matchesSaved
import com.sightcraft.core.overlay.CrosshairRenderer
import com.sightcraft.core.overlay.OverlayContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** 预览画布边长（design/editor.html `#reticle` 188×188）。 */
private val PREVIEW_OUTER_DIAMETER = 188.dp

/** 预览最大放大倍数（design/editor.html「放大预览 2.2×」）：小参数放大 2.2 倍，超大参数缩小到画布内。 */
private const val PREVIEW_MAX_ZOOM = 2.2f

/** 草稿自动保存防抖（ms）：输入停顿后落盘（FR-03-05）。 */
private const val DRAFT_DEBOUNCE_MS = 500L

/** 形状横滑按钮尺寸（design/editor.html `.shape-btn` 62×64dp）与间距。 */
private val SHAPE_TILE_WIDTH = 62.dp
private val SHAPE_TILE_HEIGHT = 64.dp
private val SHAPE_TILE_GAP = 7.dp

/** 编辑器预览背景（PRD 5.1.3「四背景」：纯色 / 明场 / 暗场 / 杂景）。 */
enum class EditorScene(val label: String) {
    /** 暗场（design/editor.html 默认）：深蓝径向渐变 + 细网格。 */
    Dark("暗场"),

    /** 明场：暖色浅色渐变。 */
    Light("明场"),

    /** 杂景：多色光斑复杂场景。 */
    Busy("杂景"),

    /** 纯色：纯色平涂（PRD 四背景之一，设计稿未含，按需求补齐）。 */
    Solid("纯色"),
}

/** 编辑器 5 个数值参数（滑杆 + 数值输入）：标签、单位与取值范围来自 [ReticleLimits]。 */
private enum class EditorParam(val label: String, val suffix: String, val range: IntRange) {
    Size("大小", "dp", ReticleLimits.SIZE),
    Thickness("粗细", "dp", ReticleLimits.THICKNESS),
    Outline("描边", "dp", ReticleLimits.OUTLINE),
    Gap("中心留空", "%", ReticleLimits.GAP),
    Alpha("透明度", "%", ReticleLimits.ALPHA),
}

private fun ReticleParams.valueOf(param: EditorParam): Int = when (param) {
    EditorParam.Size -> size
    EditorParam.Thickness -> thickness
    EditorParam.Outline -> outline
    EditorParam.Gap -> gap
    EditorParam.Alpha -> alpha
}

private fun ReticleParams.withValue(param: EditorParam, value: Int): ReticleParams = when (param) {
    EditorParam.Size -> copy(size = value)
    EditorParam.Thickness -> copy(thickness = value)
    EditorParam.Outline -> copy(outline = value)
    EditorParam.Gap -> copy(gap = value)
    EditorParam.Alpha -> copy(alpha = value)
}

/** 名称输入上限：按 code point 截断到 [ReticleLimits.NAME_MAX_LENGTH]（不拆代理对）。 */
private fun limitNameLength(raw: String): String {
    if (raw.codePointCount(0, raw.length) <= ReticleLimits.NAME_MAX_LENGTH) return raw
    return raw.substring(0, raw.offsetByCodePoints(0, ReticleLimits.NAME_MAX_LENGTH))
}

/**
 * 编辑准星（M5-03，W9；design/editor.html → Compose；PRD 5.1.3 / FR-03-05）。
 *
 * 入口：首页「编辑」、准星库铅笔 / 长按「编辑」/「新建预设」/ 模板「复制并编辑」、小窗菜单「编辑当前准星」。
 * [presetId] 为目标预设 id；null 表示当前生效预设（小窗菜单直达）。目标不存在时按「当前生效 → 默认推荐 → 第一套」回退。
 *
 * 编辑器状态由 [EditorScreen] 持有：非空 [PresetDraft] 时只用于首次初始化（草稿恢复提示），之后由本页自己维护。
 */
@Composable
fun ReticleEditorRoute(
    container: AppContainer,
    presetId: String?,
    onBack: () -> Unit,
    onApplied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val repository = container.stateRepository
    var persisted by remember { mutableStateOf<PersistedState?>(null) }
    LaunchedEffect(repository) {
        repository.state.collect { persisted = it }
    }
    var presets by remember { mutableStateOf<List<Preset>>(emptyList()) }
    LaunchedEffect(container) {
        container.presetRepository.presets.collect { presets = it }
    }

    val state = persisted
    val target = remember(state, presets, presetId) {
        val activeId = state?.overlay?.activePresetId
        presets.firstOrNull { it.id == presetId }
            ?: presets.firstOrNull { it.id == activeId }
            ?: presets.firstOrNull { it.id == BuiltinTemplates.defaultRecommendedId }
            ?: presets.firstOrNull { !it.isBuiltin }
            ?: presets.firstOrNull()
    }
    if (state == null || target == null) {
        // 首帧（DataStore 读取 / 首装模板写入完成前）：页面底色占位
        Box(modifier = modifier.fillMaxSize().background(SightCraftTheme.colors.bg))
        return
    }
    key(target.id) {
        EditorScreen(
            container = container,
            initialPreset = target,
            initialDraft = state.draft,
            onBack = onBack,
            onApplied = onApplied,
            modifier = modifier,
        )
    }
}

/**
 * 编辑器本体：
 * - 顶部：居中顶栏（返回 / 编辑准星 / 重置），206dp 实时预览（四背景切换、2.2× 放大预览、柔光）；
 *   所有改动在服务运行时实时作用于悬浮准星（「试穿」），退出未应用时恢复为当前生效预设的内容；
 * - 名称行（≤16 字 + 平台标签）；形状横滑（7 种）；主色（8 预设色 + HEX 自定义弹层）；
 * - 参数卡：大小 / 粗细 / 描边 / 中心留空 / 透明度 —— 滑杆与数值输入（[ScNumberField]）双向同步；
 * - 位置调整入口（PRD 5.1.3，M1-05 已有能力：进入 / 退出位置调整 + 归中）；
 * - 草稿自动保存（FR-03-05）：与已保存值不同时 500ms 防抖写入 `DraftRepository`，回到已保存值时清除属于本预设的草稿；
 *   返回时立即落盘；再次进入若存在属于本预设且内容不同的草稿 → 提示「恢复上次未保存的修改」（恢复 / 丢弃）；
 * - 底部：「保存预设」（自定义 → `update`；官方模板只读 → 新建副本并切换编辑目标）与「应用并开启」
 *   （保存 + 设为当前 + 启动 / 实时更新，成功后回首页）。
 */
@Composable
private fun EditorScreen(
    container: AppContainer,
    initialPreset: Preset,
    initialDraft: PresetDraft?,
    onBack: () -> Unit,
    onApplied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = SightCraftTheme.colors
    val controller = container.overlayController
    val repository = container.stateRepository
    val presetRepository = container.presetRepository
    val draftRepository = container.draftRepository
    val overlayStatus by controller.status.collectAsStateWithLifecycle()

    // 编辑中的目标（官方模板保存为副本后切换为副本 id）与「已保存基线」（重置 / 草稿比较 / 自动清除草稿）
    var targetId by remember { mutableStateOf(initialPreset.id) }
    var baseline by remember { mutableStateOf(initialPreset) }
    var name by remember { mutableStateOf(initialPreset.name) }
    var shape by remember { mutableStateOf(initialPreset.shape) }
    var params by remember { mutableStateOf(initialPreset.params) }
    var sceneName by rememberSaveable { mutableStateOf(EditorScene.Dark.name) }
    val scene = EditorScene.entries.firstOrNull { it.name == sceneName } ?: EditorScene.Dark

    // 草稿恢复提示：进入时属于本预设且与已保存值不同的草稿
    val pendingInitialDraft = remember {
        initialDraft?.takeIf { it.presetId == initialPreset.id && !it.matchesSaved(initialPreset) }
    }
    var pendingDraft by remember { mutableStateOf(pendingInitialDraft) }
    // 内容与已保存值一致的陈旧草稿：进入时静默清除
    LaunchedEffect(Unit) {
        val draft = initialDraft
        if (draft != null && draft.presetId == initialPreset.id && draft.matchesSaved(initialPreset)) {
            draftRepository.clearIfOwnedBy(initialPreset.id)
        }
    }

    var hexSheetOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }

    val edited = name != baseline.name || shape != baseline.shape || params != baseline.params

    // 实时「试穿」（PRD 5.1.3）：服务运行时所有改动实时作用于悬浮准星
    LaunchedEffect(shape, params, overlayStatus.running) {
        if (overlayStatus.running) controller.update(OverlayContent(shape, params))
    }

    // 草稿自动保存（FR-03-05）：输入停顿后落盘；状态回到已保存值时只清除属于本目标的草稿
    LaunchedEffect(edited, name, shape, params, pendingDraft, targetId) {
        if (pendingDraft != null) return@LaunchedEffect
        if (edited) {
            delay(DRAFT_DEBOUNCE_MS)
            draftRepository.save(targetId, name, shape, params)
        } else {
            draftRepository.clearIfOwnedBy(targetId)
        }
    }

    fun toast(message: String, long: Boolean = false) {
        Toast.makeText(context, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }

    fun openOverlayPermission() {
        runCatching {
            context.startActivity(controller.overlayPermissionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /**
     * 退出编辑页（返回键 / 顶栏返回）：退出位置调整 → 立即落盘或清除草稿 → 运行中且未应用的「试穿」恢复为
     * 当前生效预设的真实内容 → [onBack]。保存 / 应用成功走 [onApplied] 或留在本页，不经过这里。
     */
    fun exitEditor() {
        if (saving || exiting) return
        exiting = true
        scope.launch {
            if (controller.status.value.positionAdjusting) controller.setPositionAdjustMode(false)
            if (pendingDraft == null) {
                if (edited) draftRepository.save(targetId, name, shape, params)
                else draftRepository.clearIfOwnedBy(targetId)
            }
            if (controller.status.value.running) {
                val state = repository.state.first()
                val active = presetRepository.presets.first().firstOrNull { it.id == state.overlay.activePresetId }
                if (active != null) controller.update(OverlayContent(active.shape, active.params))
            }
            onBack()
        }
    }

    fun resetToBaseline() {
        name = baseline.name
        shape = baseline.shape
        params = baseline.params
        toast("已重置为「${baseline.name}」的已保存值")
    }

    /**
     * 保存当前编辑内容（不应用）：自定义预设 → `update`；官方模板（只读）→ `create` 新建副本，
     * 并把编辑目标切换为副本（后续保存 / 应用都针对副本）。失败（名称非法 / 免费上限 / 数据已删除）Toast 提示并返回 null。
     */
    suspend fun saveCurrent(): Preset? {
        val trimmed = name.trim()
        val previousId = targetId
        val wasBuiltin = baseline.isBuiltin
        val result = if (wasBuiltin) {
            presetRepository.create(trimmed, shape, params)
        } else {
            presetRepository.update(previousId, trimmed, shape, params)
        }
        return when (result) {
            is PresetResult.Success -> {
                val saved = result.value
                targetId = saved.id
                baseline = saved
                name = saved.name
                pendingDraft = null
                draftRepository.clearIfOwnedBy(previousId)
                if (saved.id != previousId) draftRepository.clearIfOwnedBy(saved.id)
                saved
            }
            is PresetResult.Failure -> {
                toast(result.error.message, long = true)
                null
            }
        }
    }

    fun onSaveOnly() {
        if (saving) return
        saving = true
        scope.launch {
            val wasBuiltin = baseline.isBuiltin
            val saved = saveCurrent()
            saving = false
            if (saved != null) {
                if (wasBuiltin) {
                    toast("官方模板只读，已存为我的预设「${saved.name}」", long = true)
                } else {
                    toast("已保存「${saved.name}」")
                }
            }
        }
    }

    fun onApplyAndEnable() {
        if (saving) return
        saving = true
        scope.launch {
            // 官方模板未做修改时直接应用模板本身（与准星库模板详情一致，不占「我的预设」名额）；
            // 有修改 / 自定义预设 → 先保存（官方模板存为「我的预设」副本）。
            val saved = if (baseline.isBuiltin && !edited) baseline else saveCurrent()
            if (saved == null) {
                saving = false
                return@launch
            }
            if (controller.status.value.positionAdjusting) controller.setPositionAdjustMode(false)
            when (container.presetActions.applyAndEnable(saved)) {
                PresetActions.ApplyOutcome.STARTED,
                PresetActions.ApplyOutcome.UPDATED_LIVE,
                -> {
                    toast("已应用并开启「${saved.name}」")
                    saving = false
                    onApplied()
                }
                PresetActions.ApplyOutcome.NEEDS_OVERLAY_PERMISSION -> {
                    toast("需要允许「显示在其他应用上层」才能开启准星", long = true)
                    openOverlayPermission()
                    saving = false
                    onApplied()
                }
                else -> {
                    saving = false
                    onApplied()
                }
            }
        }
    }

    BackHandler { exitEditor() }

    val running = overlayStatus.running && overlayStatus.visible
    val adjusting = overlayStatus.positionAdjusting
    val platform: TemplatePlatform? = BuiltinTemplates.find(targetId)?.platform

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        ScTopBar(
            title = "编辑准星",
            onBack = { exitEditor() },
            centered = true,
            modifier = Modifier.statusBarsPadding(),
            actions = {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = { resetToBaseline() })
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "重置",
                        style = SightCraftType.label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.ink2,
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
                .padding(top = 2.dp, bottom = 24.dp),
        ) {
            PreviewStage(
                shape = shape,
                params = params,
                scene = scene,
                onSceneChange = { sceneName = it.name },
                modifier = Modifier.padding(horizontal = SightCraftSpacing.pad),
            )
            NameRow(
                name = name,
                onNameChange = { name = limitNameLength(it) },
                platform = platform,
                modifier = Modifier.padding(horizontal = SightCraftSpacing.pad),
            )
            if (baseline.isBuiltin && targetId == initialPreset.id) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SightCraftSpacing.pad)
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    ScIcon(
                        icon = SightCraftIcons.InfoCircle,
                        contentDescription = null,
                        tint = colors.muted,
                        size = 13.dp,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "官方模板只读 · 修改后「保存预设」或「应用并开启」会存为「我的预设」副本",
                        style = SightCraftType.captionSm,
                        color = colors.muted,
                    )
                }
            }
            Spacer(Modifier.height(13.dp))
            ShapeSection(shape = shape, onShapeChange = { shape = it })
            Spacer(Modifier.height(13.dp))
            ColorSection(
                color = params.color,
                onColorChange = { hex -> params = params.copy(color = hex) },
                onCustomClick = { hexSheetOpen = true },
            )
            Spacer(Modifier.height(14.dp))
            ParamsCard(
                params = params,
                onParamsChange = { params = it },
                modifier = Modifier.padding(horizontal = SightCraftSpacing.pad),
            )
            Spacer(Modifier.height(14.dp))
            PositionAdjustCard(
                running = running,
                adjusting = adjusting,
                onToggle = {
                    when {
                        !running -> toast("请先在首页开启准星，再调整位置")
                        adjusting -> controller.setPositionAdjustMode(false)
                        !controller.canDrawOverlays() -> {
                            toast("需要允许「显示在其他应用上层」", long = true)
                            openOverlayPermission()
                        }
                        else -> controller.setPositionAdjustMode(true)
                    }
                },
                onRecenter = {
                    if (running) {
                        controller.recenter()
                        toast("已归中")
                    } else {
                        toast("请先在首页开启准星")
                    }
                },
                modifier = Modifier.padding(horizontal = SightCraftSpacing.pad),
            )
        }
        EditorBottomBar(
            onSave = { onSaveOnly() },
            onApply = { onApplyAndEnable() },
            enabled = !saving && !exiting,
            modifier = Modifier.navigationBarsPadding(),
        )
    }

    if (hexSheetOpen) {
        CustomColorSheet(
            initialHex = params.color,
            onDismiss = { hexSheetOpen = false },
            onConfirm = { hex ->
                params = params.copy(color = hex)
                hexSheetOpen = false
            },
        )
    }

    val draftToRestore = pendingDraft
    if (draftToRestore != null) {
        DraftRestoreSheet(
            draft = draftToRestore,
            presetName = baseline.name,
            onRestore = {
                pendingDraft = null
                name = limitNameLength(draftToRestore.name)
                shape = draftToRestore.shape
                params = draftToRestore.params
                toast("已恢复上次未保存的修改")
            },
            onDiscard = {
                pendingDraft = null
                scope.launch { draftRepository.clearIfOwnedBy(targetId) }
            },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 顶部实时预览（206dp，四背景 + 2.2× 放大 + 柔光）
// ---------------------------------------------------------------------------------------------

@Composable
private fun PreviewStage(
    shape: ReticleShape,
    params: ReticleParams,
    scene: EditorScene,
    onSceneChange: (EditorScene) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val light = scene == EditorScene.Light
    val shapeR = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(206.dp)
            .clip(shapeR)
            .background(Color(0xFF04070C), shapeR)
            .editorStageBackground(scene)
            .border(1.dp, if (light) Color(0x1F000000) else Color(0x12FFFFFF), shapeR),
    ) {
        ReticlePreview(
            shape = shape,
            params = params,
            modifier = Modifier
                .align(Alignment.Center)
                .size(PREVIEW_OUTER_DIAMETER),
        )
        SceneSwitcher(
            scene = scene,
            onSelect = onSceneChange,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(colors.ok),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "放大预览 2.2×",
                style = SightCraftType.monoSmall.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
                color = if (light) Color(0xAD140E08) else Color(0x94FFFFFF),
                maxLines = 1,
            )
        }
    }
}

/** 准星实时预览：真实几何按 188dp 自适应缩放（最大放大 2.2×），背后叠一层模糊副本模拟设计稿的柔光。 */
@Composable
private fun ReticlePreview(shape: ReticleShape, params: ReticleParams, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // 柔光层：drop-shadow(0 0 9px color 40%) → 模糊副本 + 40% 不透明度（Android 12+ 生效）
        ReticleFitCanvas(
            shape = shape,
            params = params.copy(alpha = (params.alpha * 0.4f).roundToInt().coerceIn(0, 100)),
            outerDiameter = PREVIEW_OUTER_DIAMETER,
            maxZoom = PREVIEW_MAX_ZOOM,
            modifier = Modifier
                .matchParentSize()
                .blur(9.dp, BlurredEdgeTreatment.Unbounded),
        )
        ReticleFitCanvas(
            shape = shape,
            params = params,
            outerDiameter = PREVIEW_OUTER_DIAMETER,
            maxZoom = PREVIEW_MAX_ZOOM,
            modifier = Modifier.matchParentSize(),
        )
    }
}

@Composable
private fun SceneSwitcher(scene: EditorScene, onSelect: (EditorScene) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color(0xB8050910))
            .border(1.dp, Color(0x1AFFFFFF), shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        EditorScene.entries.forEach { option ->
            val active = option == scene
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(44.dp)
                    .widthIn(min = 44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (active) Color(0xFF2A3850) else Color.Transparent)
                    .clickable(role = Role.RadioButton, onClick = { onSelect(option) })
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option.label,
                    style = SightCraftType.caption.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = if (active) Color.White else Color(0xFFB4C2D4),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 预览背景（design/app.css `.stage` / `.stage--light` / `.stage--busy` 的 Compose 还原）：
 * 径向 / 线性渐变 + 28dp 细网格（径向 78% 蒙版淡出）；「纯色」为 PRD 要求的平涂背景。
 */
private fun Modifier.editorStageBackground(scene: EditorScene): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    when (scene) {
        EditorScene.Dark -> {
            drawRect(
                brush = EllipticalGradient(
                    center = Offset(w * 0.5f, h * 0.46f),
                    radiusX = w * 0.92f,
                    radiusY = h * 0.84f,
                    colors = listOf(Color(0xFF0F1A2B), Color(0xFF070C15), Color(0xFF04070C)),
                    stops = listOf(0f, 0.58f, 1f),
                ),
            )
            drawStageGrid(w, h, gridColor = Color.White, gridAlpha = 0.04f)
        }
        EditorScene.Light -> {
            drawRect(
                brush = cssLinearBrush(
                    angleDeg = 160f,
                    colors = listOf(Color(0xFFF1E7D6), Color(0xFFD9C8AE), Color(0xFFB8A386)),
                    stops = listOf(0f, 0.48f, 1f),
                    size = size,
                ),
            )
            drawStageGrid(w, h, gridColor = Color.Black, gridAlpha = 0.06f * 0.35f)
        }
        EditorScene.Busy -> {
            drawRect(
                brush = cssLinearBrush(
                    angleDeg = 150f,
                    colors = listOf(Color(0xFF2A2030), Color(0xFF14212F), Color(0xFF0C1820)),
                    stops = listOf(0f, 0.52f, 1f),
                    size = size,
                ),
            )
            drawRect(brush = blobBrush(Offset(w * 0.18f, h * 0.24f), w * 0.40f, h * 0.46f, Color(0x8CEC683A)))
            drawRect(brush = blobBrush(Offset(w * 0.84f, h * 0.30f), w * 0.46f, h * 0.52f, Color(0x803884D6)))
            drawRect(brush = blobBrush(Offset(w * 0.50f, h * 1.00f), w * 0.70f, h * 0.60f, Color(0x731EA078)))
            drawStageGrid(w, h, gridColor = Color.White, gridAlpha = 0.04f * 0.5f)
        }
        EditorScene.Solid -> {
            drawRect(color = Color(0xFF4B5563))
        }
    }
}

/** 28dp 细网格（1dp 线宽），径向 78% 蒙版：中心 22% 内满强度，96% 处淡出为透明。 */
private fun DrawScope.drawStageGrid(w: Float, h: Float, gridColor: Color, gridAlpha: Float) {
    val spacing = 28.dp.toPx()
    val lineColor = gridColor.copy(alpha = gridAlpha)
    val brush = EllipticalGradient(
        center = Offset(w * 0.5f, h * 0.5f),
        radiusX = w * 0.78f,
        radiusY = h * 0.78f,
        colors = listOf(lineColor, lineColor, lineColor.copy(alpha = 0f)),
        stops = listOf(0f, 0.22f, 0.96f),
    )
    val stroke = 1.dp.toPx()
    var x = 0f
    while (x <= w) {
        drawLine(brush = brush, start = Offset(x, 0f), end = Offset(x, h), strokeWidth = stroke)
        x += spacing
    }
    var y = 0f
    while (y <= h) {
        drawLine(brush = brush, start = Offset(0f, y), end = Offset(w, y), strokeWidth = stroke)
        y += spacing
    }
}

/** CSS `radial-gradient(rx ry at cx cy, color, transparent 70%)` 的色斑（杂景背景）。 */
private fun blobBrush(center: Offset, radiusX: Float, radiusY: Float, color: Color): Brush =
    EllipticalGradient(
        center = center,
        radiusX = radiusX,
        radiusY = radiusY,
        colors = listOf(color, color.copy(alpha = 0f)),
        stops = listOf(0f, 0.70f),
    )

/** CSS 角度线性渐变（0° = 向上，顺时针）：按方向向量取覆盖整个画布的最长轴。 */
private fun cssLinearBrush(angleDeg: Float, colors: List<Color>, stops: List<Float>, size: Size): Brush {
    val rad = Math.toRadians(angleDeg.toDouble())
    val dx = sin(rad).toFloat()
    val dy = -cos(rad).toFloat()
    val cx = size.width / 2f
    val cy = size.height / 2f
    val half = (abs(dx) * size.width + abs(dy) * size.height) / 2f
    return Brush.linearGradient(
        colorStops = stops.zip(colors).toTypedArray(),
        start = Offset(cx - dx * half, cy - dy * half),
        end = Offset(cx + dx * half, cy + dy * half),
    )
}

/** 椭圆径向渐变（Android RadialGradient + 本地缩放矩阵）：与 CSS `radial-gradient(rx ry at ...)` 一致。 */
private class EllipticalGradient(
    private val center: Offset,
    private val radiusX: Float,
    private val radiusY: Float,
    private val colors: List<Color>,
    private val stops: List<Float>,
) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val rx = radiusX.coerceAtLeast(1f)
        val shader = RadialGradient(
            center.x,
            center.y,
            rx,
            IntArray(colors.size) { colors[it].toArgb() },
            FloatArray(stops.size) { stops[it] },
            android.graphics.Shader.TileMode.CLAMP,
        )
        val ry = radiusY.coerceAtLeast(1f)
        if (ry != rx) {
            val matrix = Matrix()
            matrix.setScale(1f, ry / rx, center.x, center.y)
            shader.setLocalMatrix(matrix)
        }
        return shader
    }
}

// ---------------------------------------------------------------------------------------------
// 名称 / 形状 / 主色
// ---------------------------------------------------------------------------------------------

@Composable
private fun NameRow(
    name: String,
    onNameChange: (String) -> Unit,
    platform: TemplatePlatform?,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "名称",
                style = SightCraftType.caption.copy(letterSpacing = 0.48.sp),
                color = colors.muted,
                maxLines = 1,
            )
            BasicTextField(
                value = name,
                onValueChange = onNameChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .onFocusChanged { focused = it.isFocused },
                singleLine = true,
                textStyle = SightCraftType.label.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    color = if (focused) colors.accent else colors.ink,
                ),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterEnd) { innerTextField() }
                },
            )
            if (platform != null) {
                Spacer(Modifier.width(12.dp))
                ScPlatformTag(platform = platform.toScPlatform())
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.line),
        )
    }
}

@Composable
private fun ShapeSection(shape: ReticleShape, onShapeChange: (ReticleShape) -> Unit) {
    // 首次进入时若当前形状在横滑行后半段（第 4 个起），自动滚到可见位置
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    LaunchedEffect(Unit) {
        val index = ReticleShape.entries.indexOf(shape)
        if (index >= 3) {
            val itemPx = with(density) { (SHAPE_TILE_WIDTH + SHAPE_TILE_GAP).roundToPx() }
            val padPx = with(density) { SightCraftSpacing.pad.roundToPx() }
            snapshotFlow { scrollState.maxValue }.first { it > 0 }
            scrollState.scrollTo((padPx + itemPx * (index - 2)).coerceIn(0, scrollState.maxValue))
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        EditorBlockHead(
            title = "形状",
            value = shape.label,
            modifier = Modifier.padding(horizontal = SightCraftSpacing.pad),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(start = SightCraftSpacing.pad, end = SightCraftSpacing.pad, top = 1.dp, bottom = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(SHAPE_TILE_GAP),
        ) {
            ReticleShape.entries.forEach { option ->
                ShapeButton(
                    shape = option,
                    active = option == shape,
                    onClick = { onShapeChange(option) },
                )
            }
        }
    }
}

@Composable
private fun EditorBlockHead(title: String, value: String, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 7.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            style = SightCraftType.label.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.26.sp),
            color = colors.ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Text(
            text = value,
            style = SightCraftType.monoCaption.copy(fontSize = 12.sp, letterSpacing = 0.36.sp),
            color = colors.accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun ShapeButton(shape: ReticleShape, active: Boolean, onClick: () -> Unit) {
    val colors = SightCraftTheme.colors
    val shapeR = RoundedCornerShape(14.dp)
    val background = if (active) {
        Modifier
            .background(colors.surface, shapeR)
            .background(
                Brush.verticalGradient(listOf(Color(0x2BFF6A1F), Color(0x0DFF6A1F))),
                shapeR,
            )
    } else {
        Modifier.background(colors.surface, shapeR)
    }
    Column(
        modifier = Modifier
            .size(width = SHAPE_TILE_WIDTH, height = SHAPE_TILE_HEIGHT)
            .clip(shapeR)
            .then(background)
            .border(1.dp, if (active) colors.brandLine else colors.line, shapeR)
            .clickable(role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ShapeGlyph(
            shape = shape,
            color = if (active) colors.accent else colors.ink2,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = shape.label,
            style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold),
            color = if (active) colors.ink else colors.ink2,
            maxLines = 1,
        )
    }
}

/** 形状图标（design/editor.html `.shape-btn svg` 26×26 路径的 Canvas 还原）。 */
@Composable
private fun ShapeGlyph(shape: ReticleShape, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 26f
        val center = Offset(13f * u, 13f * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float) {
            drawLine(
                color = color,
                start = Offset(x1 * u, y1 * u),
                end = Offset(x2 * u, y2 * u),
                strokeWidth = w * u,
                cap = StrokeCap.Round,
            )
        }
        fun ring(r: Float, w: Float, alpha: Float = 1f) {
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = r * u,
                center = center,
                style = Stroke(width = w * u),
            )
        }
        fun dot(r: Float) {
            drawCircle(color = color, radius = r * u, center = center)
        }
        when (shape) {
            ReticleShape.DOT -> {
                ring(r = 7f, w = 1.8f, alpha = 0.35f)
                dot(3.4f)
            }
            ReticleShape.CROSS -> {
                line(13f, 3f, 13f, 9f, 1.9f)
                line(13f, 17f, 13f, 23f, 1.9f)
                line(3f, 13f, 9f, 13f, 1.9f)
                line(17f, 13f, 23f, 13f, 1.9f)
            }
            ReticleShape.RING -> ring(r = 7.4f, w = 1.9f)
            ReticleShape.TEE -> {
                line(13f, 4f, 13f, 10f, 1.9f)
                line(4f, 13f, 10f, 13f, 1.9f)
                line(16f, 13f, 22f, 13f, 1.9f)
                dot(1.1f)
            }
            ReticleShape.DOT_RING -> {
                ring(r = 7.8f, w = 1.9f)
                dot(2f)
            }
            ReticleShape.CROSS_RING -> {
                ring(r = 5.6f, w = 1.7f)
                line(13f, 2.5f, 13f, 7.5f, 1.7f)
                line(13f, 18.5f, 13f, 23.5f, 1.7f)
                line(2.5f, 13f, 7.5f, 13f, 1.7f)
                line(18.5f, 13f, 23.5f, 13f, 1.7f)
            }
            ReticleShape.CORNER -> {
                line(5f, 10f, 5f, 5f, 1.8f)
                line(5f, 5f, 10f, 5f, 1.8f)
                line(21f, 10f, 21f, 5f, 1.8f)
                line(21f, 5f, 16f, 5f, 1.8f)
                line(5f, 16f, 5f, 21f, 1.8f)
                line(5f, 21f, 10f, 21f, 1.8f)
                line(21f, 16f, 21f, 21f, 1.8f)
                line(21f, 21f, 16f, 21f, 1.8f)
            }
        }
    }
}

@Composable
private fun ColorSection(
    color: String,
    onColorChange: (String) -> Unit,
    onCustomClick: () -> Unit,
) {
    val presetColors = ReticleLimits.PRESET_COLORS
    val isCustom = presetColors.none { it.equals(color, ignoreCase = true) }
    // 当前主色为自定义 HEX 时，首次进入自动滚到末尾露出自定义色块
    val scrollState = rememberScrollState()
    LaunchedEffect(Unit) {
        if (isCustom) {
            snapshotFlow { scrollState.maxValue }.first { it > 0 }
            scrollState.scrollTo(scrollState.maxValue)
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        EditorBlockHead(
            title = "主色",
            value = color.uppercase(),
            modifier = Modifier.padding(horizontal = SightCraftSpacing.pad),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(start = SightCraftSpacing.pad, end = SightCraftSpacing.pad),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            presetColors.forEach { hex ->
                SwatchButton(
                    hex = hex,
                    selected = hex.equals(color, ignoreCase = true),
                    onClick = { onColorChange(hex) },
                )
            }
            CustomSwatchButton(
                currentHex = color,
                isCustom = isCustom,
                selected = isCustom,
                onClick = onCustomClick,
            )
        }
    }
}

/** 颜色色块（44dp 触控区，30dp 圆点；选中时 2dp 外环 + 对勾，对应 `.swatch-btn[data-active]`）。 */
@Composable
private fun SwatchButton(hex: String, selected: Boolean, onClick: () -> Unit) {
    val fill = Color(CrosshairRenderer.colorArgb(hex, ReticleParams.DEFAULT_COLOR))
    SwatchFrame(selected = selected, onClick = onClick) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(fill)
                .border(1.dp, Color(0x2EFFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                ScIcon(
                    icon = SightCraftIcons.Check,
                    contentDescription = null,
                    tint = Color(0xFF10151D),
                    size = 15.dp,
                )
            }
        }
    }
}

/** 自定义颜色入口：当前主色不在 8 个预设色中时显示该颜色并标记选中，否则显示「+」。 */
@Composable
private fun CustomSwatchButton(
    currentHex: String,
    isCustom: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    SwatchFrame(selected = selected, onClick = onClick) {
        if (isCustom) {
            val fill = Color(CrosshairRenderer.colorArgb(currentHex, ReticleParams.DEFAULT_COLOR))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(fill)
                    .border(1.dp, Color(0x2EFFFFFF), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    ScIcon(
                        icon = SightCraftIcons.Check,
                        contentDescription = null,
                        tint = Color(0xFF10151D),
                        size = 15.dp,
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.surface2)
                    .border(1.dp, colors.lineStrong, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                ScIcon(
                    icon = SightCraftIcons.Plus,
                    contentDescription = null,
                    tint = colors.muted,
                    size = 15.dp,
                )
            }
        }
    }
}

@Composable
private fun SwatchFrame(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .border(2.dp, Color(0xFFF1F5F9), CircleShape),
            )
        }
        content()
    }
}

/** HEX 自定义颜色弹层：输入 6 位十六进制（# 前缀固定），实时预览，合法才可确定。 */
@Composable
private fun CustomColorSheet(
    initialHex: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = SightCraftTheme.colors
    var digits by remember { mutableStateOf(initialHex.removePrefix("#").take(6).uppercase()) }
    val valid = digits.length == 6 && ReticleLimits.isValidHexColor("#$digits")
    val preview = if (valid) Color(CrosshairRenderer.colorArgb("#$digits", ReticleParams.DEFAULT_COLOR)) else colors.surface2
    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            Text(text = "自定义主色", style = SightCraftType.h2, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "输入 6 位 HEX 色值（#RRGGBB），例如 #FF3A2E",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(preview)
                        .border(1.dp, colors.lineStrong, CircleShape),
                )
                Spacer(Modifier.width(12.dp))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(
                            1.dp,
                            if (digits.isNotEmpty() && !valid) colors.danger else colors.lineStrong,
                            RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "#", style = SightCraftType.monoValue, color = colors.muted)
                    Spacer(Modifier.width(2.dp))
                    BasicTextField(
                        value = digits,
                        onValueChange = { raw ->
                            digits = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = SightCraftType.monoValue.copy(color = colors.ink, letterSpacing = 1.sp),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm("#$digits") }),
                    )
                }
            }
            if (digits.isNotEmpty() && !valid) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "请输入 6 位十六进制色值（0–9 / A–F）",
                    style = SightCraftType.captionSm,
                    color = colors.danger,
                )
            }
            Spacer(Modifier.height(16.dp))
            ScButton(
                text = "确定",
                onClick = { if (valid) onConfirm("#$digits") },
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            ScButton(
                text = "取消",
                onClick = onDismiss,
                variant = ScButtonVariant.Ghost,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 参数卡 / 位置调整 / 底部操作栏 / 草稿恢复
// ---------------------------------------------------------------------------------------------

@Composable
private fun ParamsCard(
    params: ReticleParams,
    onParamsChange: (ReticleParams) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    ScCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 4.dp),
        ) {
            EditorParam.entries.forEachIndexed { index, param ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.line),
                    )
                }
                ParamRow(
                    param = param,
                    value = params.valueOf(param),
                    onValueChange = { onParamsChange(params.withValue(param, it)) },
                )
            }
        }
    }
}

@Composable
private fun ParamRow(param: EditorParam, value: Int, onValueChange: (Int) -> Unit) {
    val colors = SightCraftTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = param.label,
                style = SightCraftType.label,
                color = colors.ink2,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            ScNumberField(
                value = value,
                onValueChange = onValueChange,
                range = param.range,
                suffix = param.suffix,
                modifier = Modifier.width(94.dp),
            )
        }
        ScSlider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = param.range.first.toFloat()..param.range.last.toFloat(),
            steps = (param.range.last - param.range.first - 1).coerceAtLeast(0),
        )
    }
}

@Composable
private fun PositionAdjustCard(
    running: Boolean,
    adjusting: Boolean,
    onToggle: () -> Unit,
    onRecenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    ScCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "位置调整",
                    style = SightCraftType.label.copy(fontWeight = FontWeight.Bold),
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                if (adjusting) {
                    Text(
                        text = "调整中",
                        style = SightCraftType.monoCaption.copy(fontSize = 11.sp),
                        color = colors.accent,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "进入后可直接拖动悬浮准星，松手保存偏移（精度 1dp）；「归中」清除偏移，退出后恢复不可触摸。",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScButton(
                    text = if (adjusting) "退出位置调整" else "进入位置调整",
                    onClick = onToggle,
                    modifier = Modifier.weight(1f),
                    variant = if (adjusting) ScButtonVariant.Ghost else ScButtonVariant.Tint,
                    size = ScButtonSize.Sm,
                )
                ScButton(
                    text = "归中",
                    onClick = onRecenter,
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Ghost,
                    size = ScButtonSize.Sm,
                    enabled = running,
                )
            }
        }
    }
}

@Composable
private fun EditorBottomBar(
    onSave: () -> Unit,
    onApply: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.34f to colors.bg.copy(alpha = 0.94f),
                    1f to colors.bg,
                ),
            )
            .padding(start = SightCraftSpacing.pad, end = SightCraftSpacing.pad, top = 10.dp, bottom = 14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ScButton(
                text = "保存预设",
                onClick = onSave,
                modifier = Modifier.widthIn(min = 116.dp),
                variant = ScButtonVariant.Ghost,
                enabled = enabled,
            )
            ScButton(
                text = "应用并开启",
                onClick = onApply,
                modifier = Modifier.weight(1f),
                enabled = enabled,
            )
        }
    }
}

/** 草稿恢复提示（FR-03-05：「恢复上次未保存的修改」；点遮罩 / 返回视为丢弃）。 */
@Composable
private fun DraftRestoreSheet(
    draft: PresetDraft,
    presetName: String,
    onRestore: () -> Unit,
    onDiscard: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    ScBottomSheet(onDismissRequest = onDiscard, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            Text(text = "恢复上次未保存的修改", style = SightCraftType.h2, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "「$presetName」上次退出前有未保存的修改（${draft.shape.label} · 主色 ${draft.params.color.uppercase()}），是否恢复？",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(16.dp))
            ScButton(
                text = "恢复",
                onClick = onRestore,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            ScButton(
                text = "丢弃",
                onClick = onDiscard,
                variant = ScButtonVariant.Ghost,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
