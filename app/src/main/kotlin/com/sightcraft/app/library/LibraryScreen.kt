package com.sightcraft.app.library

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sightcraft.app.AppContainer
import com.sightcraft.app.home.ReticleFitCanvas
import com.sightcraft.app.home.reticleCanvasBackdrop
import com.sightcraft.app.presets.PresetActions
import com.sightcraft.app.presets.countLabel
import com.sightcraft.app.presets.metaTextColor
import com.sightcraft.app.presets.toScPlatform
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.data.PresetResult
import com.sightcraft.core.designsystem.component.ScBadge
import com.sightcraft.core.designsystem.component.ScBadgeTone
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScIconButton
import com.sightcraft.core.designsystem.component.ScIconButtonVariant
import com.sightcraft.core.designsystem.component.ScPlatformTag
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.designsystem.component.ScTabBar
import com.sightcraft.core.designsystem.component.ScTopBar
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.BuiltinTemplate
import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleLimits
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.model.TemplateFilter
import com.sightcraft.core.model.TemplatePlatform
import com.sightcraft.core.model.label
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 准星库的两个分段（design/presets.html `.seg`）。 */
enum class LibraryTab(val label: String) {
    My("我的预设"),
    Official("官方模板"),
}

/** 准星库内打开的底部弹层。 */
private sealed interface LibrarySheet {
    data class Actions(val presetId: String) : LibrarySheet
    data class Rename(val presetId: String) : LibrarySheet
    data class DeleteConfirm(val presetId: String) : LibrarySheet
    data object Reorder : LibrarySheet
    data class TemplateDetail(val templateId: String) : LibrarySheet
}

/**
 * 准星库（M5-02，W8；design/presets.html + design/templates.html）：
 *
 * - 「我的预设」Tab：自定义预设 2 列卡片栅格（实时准星预览 [ReticleFitCanvas]、使用中徽标、平台标签）、
 *   「新建预设」虚线卡、「导入准星码」入口与免费上限说明；底部 5 Tab（高亮准星库）；
 *   - 点卡片 = 应用（FR-03-03「应用」，服务运行中实时生效 ≤200ms）；铅笔 = 应用并进入编辑页；
 *   - 长按卡片 = 操作弹层：应用 / 应用并开启 / 编辑 / 重命名 / 复制 / 调整顺序 / 删除（二级确认）；
 * - 「官方模板」Tab（design/templates.html，独立顶栏 + 返回）：12 套官方模板，按平台 / 玩法筛选（[TemplateFilter]，
 *   角标计数随筛选联动，右侧 `ALL 12` / `手游 8` 计数）；点卡片打开模板详情（应用 / 应用并开启 / 保存到我的预设 / 复制并编辑），
 *   保留官方模板只读（FR-04-04）；PRO 模板 MVP 阶段免费试用不拦截；
 * - 平台 / 玩法 / 排序等业务规则来自 `:core:data`（`PresetRepository.reorderCustom`）与 `:core:model`；
 *   应用 / 应用并开启走 [PresetActions]；所有增删改即时落盘。
 */
@Composable
fun LibraryRoute(
    container: AppContainer,
    tab: LibraryTab,
    onTabChange: (LibraryTab) -> Unit,
    onSelectTab: (ScTab) -> Unit,
    onOpenCode: (importTab: Boolean) -> Unit,
    onOpenEditor: (presetId: String) -> Unit,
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

    val activeId = persisted?.overlay?.activePresetId
    val myPresets = remember(storedPresets) { storedPresets.filter { !it.isBuiltin } }
    val officialTemplates = remember { BuiltinTemplates.official }

    var sheet by remember { mutableStateOf<LibrarySheet?>(null) }
    var renameError by remember { mutableStateOf<String?>(null) }
    var filterName by rememberSaveable { mutableStateOf(TemplateFilter.ALL.name) }
    val filter = TemplateFilter.entries.firstOrNull { it.name == filterName } ?: TemplateFilter.ALL

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun openOverlayPermission() {
        runCatching {
            context.startActivity(controller.overlayPermissionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun applyPreset(preset: Preset) {
        scope.launch {
            when (container.presetActions.apply(preset)) {
                PresetActions.ApplyOutcome.UPDATED_LIVE -> toast("已应用「${preset.name}」")
                PresetActions.ApplyOutcome.SELECTED_ONLY -> toast("已选中「${preset.name}」，开启准星后生效")
                else -> Unit
            }
        }
    }

    fun applyAndEnable(preset: Preset) {
        scope.launch {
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
    }

    /** 新建空白预设（名称自动去重「新准星」「新准星 2」…，默认点 + 环 / 24dp 红色）；成功后应用并进入编辑页。 */
    fun createPreset(openEditor: Boolean) {
        scope.launch {
            val state = repository.state.first()
            val name = nextNewPresetName(state.presets.map { it.name }.toSet())
            when (val result = presetRepository.create(name, ReticleShape.DOT_RING, ReticleParams())) {
                is PresetResult.Success -> {
                    val created = result.value
                    container.presetActions.apply(created)
                    toast("已创建「${created.name}」")
                    if (openEditor) onOpenEditor(created.id)
                }
                is PresetResult.Failure -> toast(result.error.message)
            }
        }
    }

    /** 复制预设（我的预设「复制」/ 官方模板「保存到我的预设」「复制并编辑」）。 */
    fun duplicatePreset(sourceId: String, openEditorAfter: Boolean) {
        scope.launch {
            when (val result = presetRepository.duplicate(sourceId)) {
                is PresetResult.Success -> {
                    val copy = result.value
                    if (openEditorAfter) {
                        container.presetActions.apply(copy)
                        toast("已创建「${copy.name}」")
                        onOpenEditor(copy.id)
                    } else {
                        toast("已复制为「${copy.name}」")
                    }
                }
                is PresetResult.Failure -> toast(result.error.message)
            }
        }
    }

    // 官方模板是准星库内的子页：系统返回键先回到「我的预设」
    BackHandler(enabled = tab == LibraryTab.Official) { onTabChange(LibraryTab.My) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        when (tab) {
            LibraryTab.My -> MyPresetsTab(
                myPresets = myPresets,
                activeId = activeId,
                officialCount = officialTemplates.size,
                onTabChange = onTabChange,
                onSelectTab = onSelectTab,
                onClickPreset = { applyPreset(it) },
                onEditPreset = { preset ->
                    scope.launch {
                        container.presetActions.apply(preset)
                        onOpenEditor(preset.id)
                    }
                },
                onLongClickPreset = { sheet = LibrarySheet.Actions(it.id) },
                onCreatePreset = { createPreset(openEditor = true) },
                onOpenCode = { onOpenCode(true) },
            )

            LibraryTab.Official -> OfficialTemplatesTab(
                templates = officialTemplates,
                filter = filter,
                onFilterChange = { filterName = it.name },
                activeId = activeId,
                onBack = { onTabChange(LibraryTab.My) },
                onClickTemplate = { sheet = LibrarySheet.TemplateDetail(it.id) },
            )
        }
    }

    when (val current = sheet) {
        null -> Unit

        is LibrarySheet.Actions -> {
            val preset = storedPresets.firstOrNull { it.id == current.presetId }
            if (preset == null) {
                LaunchedEffect(current) { sheet = null }
            } else {
                PresetActionsSheet(
                    preset = preset,
                    active = preset.id == activeId,
                    canReorder = myPresets.size >= 2,
                    onDismiss = { sheet = null },
                    onApply = {
                        sheet = null
                        applyPreset(preset)
                    },
                    onApplyAndEnable = {
                        sheet = null
                        applyAndEnable(preset)
                    },
                    onEdit = {
                        sheet = null
                        scope.launch {
                            container.presetActions.apply(preset)
                            onOpenEditor(preset.id)
                        }
                    },
                    onRename = {
                        renameError = null
                        sheet = LibrarySheet.Rename(preset.id)
                    },
                    onDuplicate = {
                        sheet = null
                        duplicatePreset(preset.id, openEditorAfter = false)
                    },
                    onReorder = { sheet = LibrarySheet.Reorder },
                    onDelete = { sheet = LibrarySheet.DeleteConfirm(preset.id) },
                )
            }
        }

        is LibrarySheet.Rename -> {
            val preset = storedPresets.firstOrNull { it.id == current.presetId }
            if (preset == null) {
                LaunchedEffect(current) { sheet = null }
            } else {
                RenamePresetSheet(
                    preset = preset,
                    error = renameError,
                    onDismiss = {
                        sheet = null
                        renameError = null
                    },
                    onConfirm = { newName ->
                        scope.launch {
                            when (val result = presetRepository.rename(preset.id, newName)) {
                                is PresetResult.Success -> {
                                    sheet = null
                                    renameError = null
                                    toast("已重命名为「${result.value.name}」")
                                }
                                is PresetResult.Failure -> renameError = result.error.message
                            }
                        }
                    },
                )
            }
        }

        is LibrarySheet.DeleteConfirm -> {
            val preset = storedPresets.firstOrNull { it.id == current.presetId }
            if (preset == null) {
                LaunchedEffect(current) { sheet = null }
            } else {
                DeletePresetSheet(
                    name = preset.name,
                    isActive = preset.id == activeId,
                    onDismiss = { sheet = null },
                    onConfirm = {
                        sheet = null
                        scope.launch {
                            val wasActive = repository.state.first().overlay.activePresetId == preset.id
                            when (val result = presetRepository.delete(preset.id)) {
                                is PresetResult.Success -> {
                                    if (wasActive) {
                                        val remaining = presetRepository.presets.first()
                                        val fallback = remaining.firstOrNull { !it.isBuiltin } ?: remaining.firstOrNull()
                                        if (fallback != null) {
                                            container.presetActions.apply(fallback)
                                            toast("已删除「${preset.name}」，已切换到「${fallback.name}」")
                                        } else {
                                            toast("已删除「${preset.name}」")
                                        }
                                    } else {
                                        toast("已删除「${preset.name}」")
                                    }
                                }
                                is PresetResult.Failure -> toast(result.error.message)
                            }
                        }
                    },
                )
            }
        }

        LibrarySheet.Reorder -> ReorderPresetsSheet(
            presets = myPresets,
            onDismiss = { sheet = null },
            onMove = { orderedIds ->
                scope.launch {
                    val result = presetRepository.reorderCustom(orderedIds)
                    if (result is PresetResult.Failure) {
                        toast(result.error.message)
                        sheet = null
                    }
                }
            },
        )

        is LibrarySheet.TemplateDetail -> {
            val template = BuiltinTemplates.find(current.templateId)
            if (template == null) {
                LaunchedEffect(current) { sheet = null }
            } else {
                val templatePreset = storedPresets.firstOrNull { it.id == template.id }
                    ?: Preset(
                        id = template.id,
                        name = template.name,
                        shape = template.shape,
                        params = template.params,
                        isBuiltin = true,
                    )
                TemplateDetailSheet(
                    template = template,
                    active = activeId == template.id,
                    onDismiss = { sheet = null },
                    onApply = {
                        sheet = null
                        applyPreset(templatePreset)
                    },
                    onApplyAndEnable = {
                        sheet = null
                        applyAndEnable(templatePreset)
                    },
                    onSaveToMine = {
                        sheet = null
                        duplicatePreset(template.id, openEditorAfter = false)
                    },
                    onCopyAndEdit = {
                        sheet = null
                        duplicatePreset(template.id, openEditorAfter = true)
                    },
                )
            }
        }
    }
}

/** 新预设默认名：优先「新准星」，重名时依次尝试「新准星 2」「新准星 3」…（均 ≤16 字）。 */
internal fun nextNewPresetName(existingNames: Set<String>): String {
    val base = "新准星"
    if (base !in existingNames) return base
    for (n in 2..99) {
        val candidate = "$base $n"
        if (candidate !in existingNames && candidate.length <= ReticleLimits.NAME_MAX_LENGTH) return candidate
    }
    for (n in 2..99) {
        val candidate = "新准星$n"
        if (candidate !in existingNames) return candidate
    }
    return base
}

// ---------------------------------------------------------------------------------------------
// 我的预设 Tab
// ---------------------------------------------------------------------------------------------

@Composable
private fun MyPresetsTab(
    myPresets: List<Preset>,
    activeId: String?,
    officialCount: Int,
    onTabChange: (LibraryTab) -> Unit,
    onSelectTab: (ScTab) -> Unit,
    onClickPreset: (Preset) -> Unit,
    onEditPreset: (Preset) -> Unit,
    onLongClickPreset: (Preset) -> Unit,
    onCreatePreset: () -> Unit,
    onOpenCode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(top = 14.dp, bottom = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "准星库",
                        style = SightCraftType.h1.copy(
                            fontSize = 27.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight(750),
                            letterSpacing = (-0.27).sp,
                        ),
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "手游、端游的准星，都收在这里。",
                        style = SightCraftType.caption.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = colors.muted,
                    )
                }
                ScIconButton(
                    icon = SightCraftIcons.Plus,
                    contentDescription = "新建准星",
                    onClick = onCreatePreset,
                    variant = ScIconButtonVariant.Accent,
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 20.dp),
        ) {
            LibrarySeg(
                selected = LibraryTab.My,
                myCount = myPresets.size,
                officialCount = officialCount,
                onSelect = onTabChange,
            )
            Spacer(Modifier.height(14.dp))
            if (myPresets.isEmpty()) {
                Text(
                    text = "还没有自己的预设：点「新建预设」从空白开始调校，或在「官方模板」里复制一套再改。",
                    style = SightCraftType.caption,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 2.dp).padding(bottom = 10.dp),
                )
            }
            // 2 列栅格：我的预设 + 末尾「新建预设」虚线卡（design/presets.html `.pgrid`）
            val cells = myPresets.size + 1
            var rowStart = 0
            while (rowStart < cells) {
                if (rowStart > 0) Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (col in 0..1) {
                        val index = rowStart + col
                        when {
                            index < myPresets.size -> {
                                val preset = myPresets[index]
                                MyPresetCard(
                                    preset = preset,
                                    active = preset.id == activeId,
                                    onClick = { onClickPreset(preset) },
                                    onEditClick = { onEditPreset(preset) },
                                    onLongClick = { onLongClickPreset(preset) },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            index == myPresets.size -> NewPresetCard(
                                onClick = onCreatePreset,
                                modifier = Modifier.weight(1f),
                            )

                            else -> Spacer(Modifier.weight(1f))
                        }
                    }
                }
                rowStart += 2
            }
            Spacer(Modifier.height(14.dp))
            ImportCard(onClick = onOpenCode)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "免费版可保存 ${ReticleLimits.MAX_FREE_PRESETS} 套自定义预设 · 长按卡片可重命名与复制",
                style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 16.5.sp),
                color = colors.subtle,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            )
        }
        ScTabBar(active = ScTab.Presets, onSelect = onSelectTab)
    }
}

/** 分段切换（design/presets.html `.seg`）：我的预设 N / 官方模板 12。 */
@Composable
private fun LibrarySeg(
    selected: LibraryTab,
    myCount: Int,
    officialCount: Int,
    onSelect: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(15.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .border(1.dp, colors.line, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LibrarySegItem(
            label = LibraryTab.My.label,
            count = myCount,
            active = selected == LibraryTab.My,
            onClick = { onSelect(LibraryTab.My) },
            modifier = Modifier.weight(1f),
        )
        LibrarySegItem(
            label = LibraryTab.Official.label,
            count = officialCount,
            active = selected == LibraryTab.Official,
            onClick = { onSelect(LibraryTab.Official) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LibrarySegItem(
    label: String,
    count: Int,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val itemShape = RoundedCornerShape(11.dp)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .clip(itemShape)
            .background(if (active) colors.surface3 else Color.Transparent, itemShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "$label $count" },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = SightCraftType.label.copy(fontSize = 13.sp, fontWeight = FontWeight(650)),
            color = if (active) colors.ink else colors.muted,
            maxLines = 1,
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .background(if (active) colors.brandSoft else colors.surface2, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = count.toString(),
                style = SightCraftType.monoSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = if (active) colors.accent else colors.subtle,
                maxLines = 1,
            )
        }
    }
}

/** 「使用中」徽标（品牌浅底 + 5dp 圆点）。 */
@Composable
private fun ActiveBadge(modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(7.dp)
    Row(
        modifier = modifier
            .height(22.dp)
            .background(colors.brandSoft, shape)
            .border(1.dp, Color(0x40FF6A1F), shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(modifier = Modifier.size(5.dp).background(colors.accent, CircleShape))
        Text(text = "使用中", style = SightCraftType.badge, color = colors.accent, maxLines = 1)
    }
}

/** 我的预设卡片（design/presets.html `.pcard`）：点按应用、铅笔进入编辑、长按打开操作弹层。 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun MyPresetCard(
    preset: Preset,
    active: Boolean,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val shadowModifier = if (active) {
        Modifier.shadow(
            elevation = 18.dp,
            shape = shape,
            clip = false,
            ambientColor = Color(0xB3FF6A1F),
            spotColor = Color(0xB3FF6A1F),
        )
    } else {
        Modifier
    }
    val platform = BuiltinTemplates.find(preset.id)?.platform
    Column(
        modifier = modifier
            .then(shadowModifier)
            .clip(shape)
            .background(colors.surface, shape)
            .border(1.dp, if (active) colors.brandLine else colors.line, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { contentDescription = "${preset.name}${if (active) "，使用中" else ""}" },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .reticleCanvasBackdrop(gridStep = 22.dp, gridAlpha = 0.045f)
                .drawBehind {
                    // .pcard__canvas::after 中心横线
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.22f to Color(0x17FFFFFF),
                                0.78f to Color(0x17FFFFFF),
                                1f to Color.Transparent,
                            ),
                        ),
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 1.dp.toPx(),
                    )
                },
        ) {
            ReticleFitCanvas(
                shape = preset.shape,
                params = preset.params,
                outerDiameter = 48.dp,
                maxZoom = 3f,
                modifier = Modifier.align(Alignment.Center).size(96.dp, 88.dp),
            )
            if (active) {
                ActiveBadge(modifier = Modifier.align(Alignment.TopStart).padding(9.dp))
            }
            if (platform != null) {
                ScPlatformTag(
                    platform = platform.toScPlatform(),
                    modifier = Modifier.align(Alignment.TopEnd).padding(9.dp),
                )
            }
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
                .padding(start = 12.dp, end = 2.dp, top = 10.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.name,
                    style = SightCraftType.label.copy(
                        fontSize = 15.sp,
                        lineHeight = 19.5.sp,
                        fontWeight = FontWeight(700),
                    ),
                    color = colors.ink,
                    maxLines = 2, // 1.3 倍字号下长名称折行而非省略（M5-05）
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = preset.shape.label,
                        style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = colors.muted,
                        maxLines = 1,
                    )
                    Box(modifier = Modifier.size(3.dp).background(colors.subtle, CircleShape))
                    Text(
                        text = "${preset.params.size} dp",
                        style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = colors.muted,
                        maxLines = 1,
                    )
                }
            }
            // 编辑：视觉 28dp（设计稿），触控热区经 minimumInteractiveComponentSize 扩至 48dp（M5-05）
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onEditClick)
                    .semantics { contentDescription = "编辑「${preset.name}」" },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(colors.surface2, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    ScIcon(
                        icon = SightCraftIcons.Pencil,
                        contentDescription = null,
                        tint = colors.muted,
                        size = 15.dp,
                    )
                }
            }
        }
    }
}

/** 「新建预设」虚线卡（design/presets.html `.pcard--new`），高度与预设卡一致。 */
@Composable
private fun NewPresetCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .height(163.dp)
            .clip(shape)
            .background(Color(0x73121A28), shape) // rgba(18,26,40,.45)
            .drawBehind {
                val inset = 0.5.dp.toPx()
                drawRoundRect(
                    color = Color(0x33FFFFFF),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                    ),
                )
            }
            .clickable(onClick = onClick)
            .semantics { contentDescription = "新建预设" },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(colors.brandSoft, RoundedCornerShape(14.dp))
                .border(1.dp, Color(0x38FF6A1F), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            ScIcon(
                icon = SightCraftIcons.Plus,
                contentDescription = null,
                tint = colors.accent,
                size = 22.dp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "新建预设",
            style = SightCraftType.label.copy(fontSize = 15.sp, fontWeight = FontWeight(650)),
            color = colors.ink,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "从空白开始调校",
            style = SightCraftType.captionSm.copy(fontSize = 11.sp),
            color = colors.muted,
        )
    }
}

/** 「导入准星码」入口（design/presets.html `.import`），点击打开准星码页的「导入准星码」Tab。 */
@Composable
private fun ImportCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(shape)
            .background(colors.surface, shape)
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0f to Color(0x1AFF6A1F),
                            0.52f to Color(0x00FF6A1F),
                            1f to Color(0x00FF6A1F),
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.86f, size.height * 0.5f),
                    ),
                )
            }
            .border(1.dp, colors.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(colors.brandSoft, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            ScIcon(
                icon = SightCraftIcons.QrCode,
                contentDescription = null,
                tint = colors.accent,
                size = 22.dp,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "导入准星码",
                style = SightCraftType.label.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight(650),
                    lineHeight = 20.sp,
                ),
                color = colors.ink,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "粘贴或扫描好友的 CrossCode",
                style = SightCraftType.captionSm.copy(fontSize = 11.sp),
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
// 官方模板 Tab（design/templates.html）
// ---------------------------------------------------------------------------------------------

@Composable
private fun OfficialTemplatesTab(
    templates: List<BuiltinTemplate>,
    filter: TemplateFilter,
    onFilterChange: (TemplateFilter) -> Unit,
    activeId: String?,
    onBack: () -> Unit,
    onClickTemplate: (BuiltinTemplate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val filtered = remember(templates, filter) { filter.filter(templates) }
    Column(modifier = modifier.fillMaxSize()) {
        ScTopBar(
            title = "官方模板",
            onBack = onBack,
            centered = true,
            modifier = Modifier.statusBarsPadding(),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${templates.size} 套官方调校 · " +
                        "手游 ${templates.count { it.platform == TemplatePlatform.MOBILE }} / " +
                        "端游 ${templates.count { it.platform == TemplatePlatform.PC }} / " +
                        "双端 ${templates.count { it.platform == TemplatePlatform.BOTH }}",
                    style = SightCraftType.captionSm.copy(fontSize = 11.sp, letterSpacing = 0.22.sp),
                    color = colors.muted,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = filter.countLabel(filtered.size),
                    style = SightCraftType.monoSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                    ),
                    color = colors.accent,
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TemplateFilter.entries.forEach { option ->
                    TemplateFilterChip(
                        filter = option,
                        count = option.count(templates),
                        selected = option == filter,
                        onClick = { onFilterChange(option) },
                    )
                }
            }
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                if (filtered.isEmpty()) {
                    Text(
                        text = "这个筛选下暂时没有模板。",
                        style = SightCraftType.caption.copy(fontSize = 13.sp),
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                    )
                } else {
                    val rows = (filtered.size + 1) / 2
                    for (row in 0 until rows) {
                        if (row > 0) Spacer(Modifier.height(11.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                        ) {
                            for (col in 0..1) {
                                val index = row * 2 + col
                                if (index < filtered.size) {
                                    val template = filtered[index]
                                    TemplateCard(
                                        template = template,
                                        active = template.id == activeId,
                                        onClick = { onClickTemplate(template) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "模板参数可再编辑，保存后会出现在「我的预设」\n" +
                        "端游模板为调参参考，需在游戏设置内手动填写\n" +
                        "PRO 模板在 MVP 阶段免费试用",
                    style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 17.6.sp),
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/** 筛选胶囊（design/templates.html `.cat`）：44dp 高，平台筛选用青 / 琥珀色选中态，其余用品牌色。 */
@Composable
private fun TemplateFilterChip(
    filter: TemplateFilter,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(999.dp)
    val mobile = filter == TemplateFilter.MOBILE
    val pc = filter == TemplateFilter.PC
    val background = when {
        selected && mobile -> Color(0x1F35D0E0) // rgba(53,208,224,.12)
        selected && pc -> Color(0x1FF5A524) // rgba(245,165,36,.12)
        selected -> colors.brandSoft
        else -> colors.surface
    }
    val border = when {
        selected && mobile -> Color(0x5735D0E0) // rgba(53,208,224,.34)
        selected && pc -> Color(0x4DF5A524) // rgba(245,165,36,.30)
        selected -> colors.brandLine
        else -> colors.line
    }
    val textColor = when {
        selected && mobile -> Color(0xFF7FE6F0)
        selected && pc -> Color(0xFFF5B54A)
        selected -> colors.accent
        else -> colors.ink2
    }
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .background(background, shape)
            .border(1.dp, border, shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = filter.label,
            style = SightCraftType.label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
        )
        Text(
            text = count.toString(),
            style = SightCraftType.monoSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
            color = if (selected) textColor else colors.muted,
            maxLines = 1,
        )
    }
}

/** 官方模板卡片（design/templates.html `.tcard`）：免费 / 可试用角标 + PRO 角标 + 实时准星预览。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateCard(
    template: BuiltinTemplate,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface, shape)
            .border(1.dp, if (active) colors.brandLine else colors.line, shape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "${template.name}，${template.category}，${template.params.size} dp，" +
                    if (template.pro) "PRO 模板" else "免费"
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .reticleCanvasBackdrop(gridStep = 21.dp, gridAlpha = 0.045f),
        ) {
            ReticleFitCanvas(
                shape = template.shape,
                params = template.params,
                outerDiameter = 46.dp,
                maxZoom = 2.6f,
                modifier = Modifier.align(Alignment.Center).size(70.dp, 60.dp),
            )
            ScBadge(
                text = if (template.pro) "可试用" else "免费",
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                tone = ScBadgeTone.Neutral,
            )
            if (template.pro) {
                ScBadge(
                    text = "PRO",
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    tone = ScBadgeTone.Warn,
                )
            }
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
                    text = template.name,
                    style = SightCraftType.label.copy(
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight(700),
                        letterSpacing = 0.15.sp,
                    ),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = template.category,
                        style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = colors.muted,
                        maxLines = 1,
                    )
                    Box(modifier = Modifier.size(3.dp).background(colors.subtle, CircleShape))
                    Text(
                        text = template.platform.label,
                        style = SightCraftType.captionSm.copy(
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = template.platform.metaTextColor(colors),
                        maxLines = 1,
                    )
                    Box(modifier = Modifier.size(3.dp).background(colors.subtle, CircleShape))
                    Text(
                        text = "${template.params.size} dp",
                        style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = colors.muted,
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(colors.surface2, RoundedCornerShape(9.dp)),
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
