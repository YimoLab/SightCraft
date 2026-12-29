package com.sightcraft.app.debug

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.SightCraftApplication
import com.sightcraft.app.overlay.toBallConfig
import com.sightcraft.app.presets.PresetActions
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.data.PresetResult
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonSize
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScChip
import com.sightcraft.core.designsystem.component.ScSwitch
import com.sightcraft.core.designsystem.component.ScTopBar
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.BallSize
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleLimits
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.overlay.BallConfig
import com.sightcraft.core.overlay.OverlayContent
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.min

/**
 * W4 真机验证面板 —— 仅 debug 构建包含（`app/src/debug`），不进入正式包。
 *
 * 用途（M1-04 0.5 / M1-05 位置调整 / M2-01 悬浮小窗 / M3-01 预设仓库 / M3-06 草稿自动保存）：
 * - 开启 / 关闭悬浮准星（启动时带上持久化的偏移与小窗配置）；
 * - 位置调整模式进入 / 退出、归中；状态回显偏移比例、提交序号、窗口坐标；
 * - 小窗显示 / 隐藏、三档尺寸、固定位置锁；状态回显小窗坐标、静置变淡、拖动、吸附边缘、提交序号；
 * - 预设仓库：新建 / 重命名 / 复制 / 删除 / 上移下移 / 应用 / 应用并开启（含免费 3 套上限与官方模板只读提示）；
 * - 草稿：保存 / 清除，杀进程重启后仍显示磁盘上的草稿。
 *
 * 启动：`adb shell am start -n com.sightcraft.app.debug/com.sightcraft.app.debug.W4DebugActivity`
 */
class W4DebugActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val container = (application as SightCraftApplication).container
        setContent {
            SightCraftTheme(darkTheme = true) {
                W4Screen(container = container, onBack = { finish() })
            }
        }
    }
}

private val DEMO_CONTENT = OverlayContent(
    shape = ReticleShape.DOT_RING,
    params = ReticleParams(size = 18, thickness = 3, outline = 1, gap = 30),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun W4Screen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val controller = container.overlayController
    val stateRepository = container.stateRepository
    val presetRepository = container.presetRepository
    val draftRepository = container.draftRepository
    val presetActions = container.presetActions
    val scope = rememberCoroutineScope()

    val status by controller.status.collectAsStateWithLifecycle()
    // 位置调整 / 小窗拖动提交落盘：W5 起由 AppContainer 进程级协程统一处理
    val presets by presetRepository.presets.collectAsStateWithLifecycle(initialValue = emptyList())
    var persisted by remember { mutableStateOf<PersistedState?>(null) }
    LaunchedEffect(stateRepository) { stateRepository.state.collect { persisted = it } }

    var message by remember { mutableStateOf("—") }
    var createSeq by remember { mutableIntStateOf(1) }
    var draftSeq by remember { mutableIntStateOf(1) }

    val colors = SightCraftTheme.colors
    val resources = LocalResources.current
    val running = status.running
    val density = resources.displayMetrics.density
    val shortestPx = min(
        resources.displayMetrics.widthPixels,
        resources.displayMetrics.heightPixels,
    ).coerceAtLeast(1)
    fun dpOf(ratio: Float): String = String.format(Locale.US, "%.1f", ratio * shortestPx / density)

    fun toast(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    }

    fun setBallVisible(visible: Boolean) {
        scope.launch { stateRepository.updateOverlay { it.copy(ballVisible = visible) } }
        if (running) controller.setBallVisible(visible)
    }

    fun setBallSize(size: BallSize) {
        scope.launch { stateRepository.updateSettings { it.copy(ballSize = size) } }
        if (running) controller.setBallSize(size)
    }

    fun setBallLocked(locked: Boolean) {
        scope.launch { stateRepository.updateSettings { it.copy(ballLocked = locked) } }
        if (running) controller.setBallLocked(locked)
    }

    fun reportResult(label: String, result: PresetResult<*>) {
        message = when (result) {
            is PresetResult.Success -> "$label 成功"
            is PresetResult.Failure -> "$label 失败：${result.error.message}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScTopBar(title = "W4 验证 · 位置 / 小窗 / 预设 / 草稿", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // ---------------- 状态回显 ----------------
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "服务：${if (status.running) "运行中" else "已停止"} · 准星：${if (status.visible) "可见" else "不可见"}" +
                            (if (status.paused) " · 暂停中" else "") +
                            (if (controller.canDrawOverlays()) " · 权限 OK" else " · 无悬浮窗权限"),
                        style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                    )
                    Text(
                        text = "准星窗口 [${status.windowX}, ${status.windowY}, ${status.windowSidePx}] px · " +
                            "调整=${status.positionAdjusting} · 路径=${status.lastUpdatePath ?: "-"} · " +
                            "调度 ${ms(status.lastScheduleMs)} / 绘制 ${ms(status.lastDrawMs)} ms",
                        style = SightCraftType.caption,
                        color = colors.ink2,
                    )
                    Text(
                        text = "准星偏移 ratio=[${format(status.offsetXRatio)}, ${format(status.offsetYRatio)}] " +
                            "= [${dpOf(status.offsetXRatio)}dp, ${dpOf(status.offsetYRatio)}dp] · commit=${status.offsetCommitSeq}",
                        style = SightCraftType.caption,
                        color = colors.ink2,
                    )
                    Text(
                        text = "小窗：${if (status.ballVisible) "显示" else "隐藏"} [${status.ballX}, ${status.ballY}, ${status.ballSidePx}] px · " +
                            "dim=${status.ballDimmed} · locked=${status.ballLocked} · drag=${status.ballDragging} · " +
                            "edge=${status.ballSnapEdge ?: "-"}",
                        style = SightCraftType.caption,
                        color = colors.ink2,
                    )
                    Text(
                        text = "小窗 ratio=[${format(status.ballXRatio)}, ${format(status.ballYRatio)}] " +
                            "= [${dpOf(status.ballXRatio)}dp, ${dpOf(status.ballYRatio)}dp] · commit=${status.ballCommitSeq}",
                        style = SightCraftType.caption,
                        color = colors.ink2,
                    )
                    Text(
                        text = "通知栏访问：${controller.notificationAccess()} · 振动开关=${persisted?.settings?.hapticsEnabled}",
                        style = SightCraftType.caption,
                        color = colors.ink2,
                    )
                    status.lastError?.let { error ->
                        Text(text = error, style = SightCraftType.caption, color = colors.danger)
                    }
                    Text(
                        text = "持久化：offset=[${format(persisted?.overlay?.offsetXRatio)}, ${format(persisted?.overlay?.offsetYRatio)}] · " +
                            "ball=[${format(persisted?.overlay?.ballX)}, ${format(persisted?.overlay?.ballY)}] · " +
                            "visible=${persisted?.overlay?.ballVisible} · size=${persisted?.settings?.ballSize} · " +
                            "locked=${persisted?.settings?.ballLocked} · active=${persisted?.overlay?.activePresetId ?: "null"}",
                        style = SightCraftType.caption,
                        color = colors.muted,
                    )
                }
            }

            // ---------------- 开关 / 位置调整（M1-05） ----------------
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScButton(
                    text = if (running) "关闭悬浮准星" else "开启悬浮准星",
                    onClick = {
                        if (running) {
                            controller.stop()
                            scope.launch { stateRepository.updateOverlay { it.copy(enabled = false) } }
                        } else if (!controller.canDrawOverlays()) {
                            toast("请先授予「显示在其他应用上层」权限")
                            runCatching {
                                context.startActivity(
                                    controller.overlayPermissionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        } else {
                            val store = persisted
                            controller.start(
                                content = status.content ?: DEMO_CONTENT,
                                offsetXRatio = store?.overlay?.offsetXRatio ?: 0f,
                                offsetYRatio = store?.overlay?.offsetYRatio ?: 0f,
                                ball = store?.toBallConfig() ?: BallConfig(),
                            )
                            scope.launch { stateRepository.updateOverlay { it.copy(enabled = true) } }
                        }
                    },
                    variant = if (running) ScButtonVariant.Ghost else ScButtonVariant.Primary,
                    size = ScButtonSize.Sm,
                    modifier = Modifier.weight(1f),
                )
                ScButton(
                    text = if (status.positionAdjusting) "退出位置调整" else "进入位置调整",
                    onClick = { controller.setPositionAdjustMode(!status.positionAdjusting) },
                    variant = if (status.positionAdjusting) ScButtonVariant.Primary else ScButtonVariant.Tint,
                    size = ScButtonSize.Sm,
                    enabled = running,
                    modifier = Modifier.weight(1f),
                )
                ScButton(
                    text = "归中",
                    onClick = { controller.recenter() },
                    variant = ScButtonVariant.Ghost,
                    size = ScButtonSize.Sm,
                    enabled = running,
                    modifier = Modifier.weight(0.6f),
                )
            }

            // ---------------- 悬浮小窗（M2-01） ----------------
            Text("悬浮小窗（M2-01）", style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.muted)
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("显示悬浮小窗", style = SightCraftType.caption, color = colors.ink)
                        ScSwitch(
                            checked = persisted?.overlay?.ballVisible ?: true,
                            onCheckedChange = { setBallVisible(it) },
                            small = true,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("固定小窗位置（锁定后不可拖动）", style = SightCraftType.caption, color = colors.ink)
                        ScSwitch(
                            checked = persisted?.settings?.ballLocked ?: false,
                            onCheckedChange = { setBallLocked(it) },
                            small = true,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("操作振动反馈（M2-04，小窗菜单点选时）", style = SightCraftType.caption, color = colors.ink)
                        ScSwitch(
                            checked = persisted?.settings?.hapticsEnabled ?: true,
                            onCheckedChange = { enabled ->
                                scope.launch { stateRepository.updateSettings { it.copy(hapticsEnabled = enabled) } }
                            },
                            small = true,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BallSize.entries.forEach { size ->
                            ScChip(
                                text = when (size) {
                                    BallSize.SMALL -> "小 48"
                                    BallSize.MEDIUM -> "中 60"
                                    BallSize.LARGE -> "大 72"
                                },
                                selected = (persisted?.settings?.ballSize ?: BallSize.DEFAULT) == size,
                                onClick = { setBallSize(size) },
                            )
                        }
                    }
                }
            }

            // ---------------- 预设仓库（M3-01） ----------------
            Text("预设仓库（M3-01）", style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.muted)
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("操作结果：$message", style = SightCraftType.caption, color = colors.ink2)
                    ScButton(
                        text = "新建预设（免费上限 ${ReticleLimits.MAX_FREE_PRESETS} 套）",
                        onClick = {
                            val seq = createSeq++
                            val name = "测试$seq"
                            val shape = ReticleShape.entries[(seq - 1) % ReticleShape.entries.size]
                            val params = ReticleParams(
                                size = 18 + (seq % 4) * 8,
                                color = ReticleLimits.PRESET_COLORS[seq % ReticleLimits.PRESET_COLORS.size],
                            )
                            scope.launch {
                                reportResult("新建「$name」", presetRepository.create(name, shape, params))
                            }
                        },
                        variant = ScButtonVariant.Tint,
                        size = ScButtonSize.Sm,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (presets.isEmpty()) {
                        Text("（暂无预设）", style = SightCraftType.caption, color = colors.muted)
                    }
                    presets.forEachIndexed { index, preset ->
                        PresetRow(
                            preset = preset,
                            index = index,
                            total = presets.size,
                            onApply = {
                                scope.launch {
                                    val startNs = System.nanoTime()
                                    val outcome = presetActions.apply(preset)
                                    val elapsed = (System.nanoTime() - startNs) / 1_000_000f
                                    message = "应用「${preset.name}」→ ${outcomeLabel(outcome)}（${ms(elapsed)} ms）"
                                }
                            },
                            onApplyAndEnable = {
                                scope.launch {
                                    val startNs = System.nanoTime()
                                    val outcome = presetActions.applyAndEnable(preset)
                                    val elapsed = (System.nanoTime() - startNs) / 1_000_000f
                                    message = "应用并开启「${preset.name}」→ ${outcomeLabel(outcome)}（${ms(elapsed)} ms）"
                                    if (outcome == PresetActions.ApplyOutcome.NEEDS_OVERLAY_PERMISSION) {
                                        toast("缺少「显示在其他应用上层」权限")
                                    }
                                }
                            },
                            onRename = {
                                scope.launch {
                                    reportResult("重命名", presetRepository.rename(preset.id, "改名${preset.sortOrder}"))
                                }
                            },
                            onDuplicate = {
                                scope.launch { reportResult("复制", presetRepository.duplicate(preset.id)) }
                            },
                            onDelete = {
                                scope.launch { reportResult("删除", presetRepository.delete(preset.id)) }
                            },
                            onMoveUp = {
                                scope.launch {
                                    val ids = presets.map { it.id }.toMutableList()
                                    if (index > 0) {
                                        val tmp = ids[index - 1]
                                        ids[index - 1] = ids[index]
                                        ids[index] = tmp
                                        reportResult("上移「${preset.name}」", presetRepository.reorder(ids))
                                    }
                                }
                            },
                            onMoveDown = {
                                scope.launch {
                                    val ids = presets.map { it.id }.toMutableList()
                                    if (index < ids.lastIndex) {
                                        val tmp = ids[index + 1]
                                        ids[index + 1] = ids[index]
                                        ids[index] = tmp
                                        reportResult("下移「${preset.name}」", presetRepository.reorder(ids))
                                    }
                                }
                            },
                        )
                    }
                }
            }

            // ---------------- 草稿自动保存（M3-06） ----------------
            Text("草稿自动保存（M3-06）", style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.muted)
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val draft = persisted?.draft
                    Text(
                        text = if (draft == null) {
                            "当前无草稿"
                        } else {
                            "草稿：${draft.name} · ${draft.shape.wireName} · size ${draft.params.size} · " +
                                "presetId=${draft.presetId?.take(8) ?: "null"} · updatedAt=${draft.updatedAt}"
                        },
                        style = SightCraftType.caption,
                        color = colors.ink2,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScButton(
                            text = "保存草稿",
                            onClick = {
                                val seq = draftSeq++
                                val base = presets.firstOrNull()
                                scope.launch {
                                    val saved = draftRepository.save(
                                        presetId = base?.id,
                                        name = "草稿$seq",
                                        shape = base?.shape ?: ReticleShape.DOT_RING,
                                        params = base?.params ?: ReticleParams(size = 30),
                                    )
                                    message = "草稿已保存：${saved.name}"
                                }
                            },
                            variant = ScButtonVariant.Tint,
                            size = ScButtonSize.Sm,
                            modifier = Modifier.weight(1f),
                        )
                        ScButton(
                            text = "清除草稿",
                            onClick = {
                                scope.launch {
                                    draftRepository.clear()
                                    message = "草稿已清除"
                                }
                            },
                            variant = ScButtonVariant.Ghost,
                            size = ScButtonSize.Sm,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetRow(
    preset: Preset,
    index: Int,
    total: Int,
    onApply: () -> Unit,
    onApplyAndEnable: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "#$index ${preset.name}${if (preset.isBuiltin) " [官方模板]" else ""} · " +
                "${preset.shape.wireName} · size ${preset.params.size} · ${preset.params.color} · id=${preset.id.take(8)}",
            style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ink,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ScChip(text = "应用", onClick = onApply)
            ScChip(text = "应用并开启", onClick = onApplyAndEnable)
            ScChip(text = "重命名", onClick = onRename)
            ScChip(text = "复制", onClick = onDuplicate)
            ScChip(text = "删除", onClick = onDelete)
            ScChip(text = "↑", onClick = onMoveUp, enabled = index > 0)
            ScChip(text = "↓", onClick = onMoveDown, enabled = index < total - 1)
        }
    }
}

private fun outcomeLabel(outcome: PresetActions.ApplyOutcome): String = when (outcome) {
    PresetActions.ApplyOutcome.UPDATED_LIVE -> "已应用并实时更新"
    PresetActions.ApplyOutcome.SELECTED_ONLY -> "已选中（服务未运行）"
    PresetActions.ApplyOutcome.STARTED -> "已启动服务并应用"
    PresetActions.ApplyOutcome.NEEDS_OVERLAY_PERMISSION -> "缺少悬浮窗权限，仅选中"
}

private fun ms(value: Float?): String = value?.let { String.format(Locale.US, "%.1f", it) } ?: "-"

private fun format(value: Float?): String =
    value?.let { String.format(Locale.US, "%.4f", it) } ?: "-"
