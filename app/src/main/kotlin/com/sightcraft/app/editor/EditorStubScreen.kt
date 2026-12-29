package com.sightcraft.app.editor

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.home.ReticleCanvas
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonSize
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScTopBar
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.label
import com.sightcraft.core.overlay.CrosshairRenderer

/**
 * 编辑当前准星（W5 过渡页）：从首页「编辑」或小窗菜单「编辑当前准星」进入。
 *
 * 完整参数编辑器（大小 / 粗细 / 描边 / 颜色 / 留空 / 透明度、草稿自动保存、保存为预设）在 M5-03（W9）落地；
 * 当前版本提供当前准星 1:1 预览、参数只读摘要，以及 M1-05「位置调整 / 归中」的入口（PRD 5.1.3 允许在编辑页进入位置调整）。
 */
@Composable
fun EditorStubScreen(container: AppContainer, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val context = LocalContext.current
    val controller = container.overlayController
    val status by controller.status.collectAsStateWithLifecycle()
    var persisted by remember { mutableStateOf<PersistedState?>(null) }
    LaunchedEffect(container) {
        container.stateRepository.state.collect { persisted = it }
    }
    var presets by remember { mutableStateOf<List<Preset>>(emptyList()) }
    LaunchedEffect(container) {
        container.presetRepository.presets.collect { presets = it }
    }

    val activeId = persisted?.overlay?.activePresetId
    val preset = presets.firstOrNull { it.id == activeId } ?: presets.firstOrNull()
    val running = status.running && status.visible
    val adjusting = status.positionAdjusting

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        ScTopBar(
            title = "编辑当前准星",
            onBack = onBack,
            modifier = Modifier.statusBarsPadding(),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(top = 4.dp, bottom = 24.dp),
        ) {
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "1:1 实际大小预览",
                        style = SightCraftType.captionSm,
                        color = colors.muted,
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.bgDeep),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 柔光 + 准星：Canvas 按 dp 1:1 绘制，预览尺寸即悬浮窗实际尺寸
                        Box(
                            modifier = Modifier
                                .size(160.dp)
                                .background(
                                    Color(0x14FF3B30),
                                    CircleShape,
                                ),
                        )
                        if (preset != null) {
                            ReticleCanvas(
                                shape = preset.shape,
                                params = preset.params,
                                modifier = Modifier.size(200.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = preset?.name ?: "未选择预设",
                        style = SightCraftType.h2,
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(4.dp))
                    val template = BuiltinTemplates.find(activeId) ?: BuiltinTemplates.findByName(preset?.name.orEmpty())
                    Text(
                        text = template?.description
                            ?: preset?.let { "${it.shape.label} · 自定义预设" }
                            ?: "",
                        style = SightCraftType.caption,
                        color = colors.muted,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (preset != null) {
                        ParamSummary(params = preset.params)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "位置调整", style = SightCraftType.h3, color = colors.ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "进入后可直接拖动悬浮准星，松手保存偏移（精度 1dp）；「归中」清除偏移。",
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
                            onClick = {
                                when {
                                    !running -> Toast.makeText(
                                        context,
                                        "请先在首页开启准星，再调整位置",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    adjusting -> controller.setPositionAdjustMode(false)
                                    !controller.canDrawOverlays() -> {
                                        Toast.makeText(context, "需要允许「显示在其他应用上层」", Toast.LENGTH_LONG).show()
                                        runCatching { context.startActivity(controller.overlayPermissionIntent()) }
                                    }
                                    else -> controller.setPositionAdjustMode(true)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            variant = if (adjusting) ScButtonVariant.Ghost else ScButtonVariant.Tint,
                            size = ScButtonSize.Sm,
                        )
                        ScButton(
                            text = "归中",
                            onClick = {
                                if (running) {
                                    controller.recenter()
                                    Toast.makeText(context, "已归中", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "请先在首页开启准星", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            variant = ScButtonVariant.Ghost,
                            size = ScButtonSize.Sm,
                            enabled = running,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "完整编辑器开发中", style = SightCraftType.h3, color = colors.ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "大小、粗细、描边、颜色、留空、透明度调节与草稿自动保存将在 M5-03（W9）提供；" +
                            "在此之前可在首页或本页使用位置调整，并在准星码页面导出 / 分享当前准星。",
                        style = SightCraftType.caption,
                        color = colors.muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun ParamSummary(params: ReticleParams) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface2, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(Color(CrosshairRenderer.colorArgb(params.color, ReticleParams.DEFAULT_COLOR))),
        )
        Column {
            Text(
                text = "大小 ${params.size}dp · 粗细 ${params.thickness} · 描边 ${params.outline}",
                style = SightCraftType.labelSm,
                color = colors.ink2,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "留空 ${params.gap}% · 透明度 ${params.alpha}% · 颜色 ${params.color}",
                style = SightCraftType.captionSm,
                color = colors.muted,
            )
        }
    }
}
