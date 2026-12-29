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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sightcraft.app.AppContainer
import com.sightcraft.app.SightCraftApplication
import com.sightcraft.app.home.ReticleCanvas
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonSize
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScChip
import com.sightcraft.core.designsystem.component.ScNumberField
import com.sightcraft.core.designsystem.component.ScSlider
import com.sightcraft.core.designsystem.component.ScTopBar
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.ReticleAnimation
import com.sightcraft.core.model.ReticleLimits
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.overlay.OverlayContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * G2（W3 末）真机验证面板 —— 仅 debug 构建包含（`app/src/debug`），不进入正式包。
 *
 * 用途：在正式编辑器（M5-03）尚未实现前，于真机上验证：
 * - 开启 / 关闭悬浮准星（前台服务 + 系统通知 + 窗口增删）；
 * - 7 种形状与全部参数（颜色 / 大小 / 粗细 / 描边 / 描边色 / 留空 / 透明度 / 旋转）实时生效与耗时；
 * - 当前窗口位置 / 边长与服务状态回显（配合旋转、灭屏验证居中与暂停恢复）。
 *
 * 启动：`adb shell am start -n com.sightcraft.app.debug/com.sightcraft.app.debug.G2DebugActivity`
 */
class G2DebugActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val container = (application as SightCraftApplication).container
        setContent {
            SightCraftTheme(darkTheme = true) {
                G2Screen(container = container, onBack = { finish() })
            }
        }
    }
}

private val SWATCH_COLORS = listOf(
    "#FF3B30", "#FF6A1F", "#FFD60A", "#30D158", "#00E5FF", "#3B82F6", "#BF5AF2", "#FFFFFF",
)

private val SHAPE_LABELS: List<Pair<ReticleShape, String>> = listOf(
    ReticleShape.DOT to "点",
    ReticleShape.CROSS to "十字",
    ReticleShape.RING to "圆环",
    ReticleShape.TEE to "T 形",
    ReticleShape.DOT_RING to "点+环",
    ReticleShape.CROSS_RING to "十字+环",
    ReticleShape.CORNER to "四角",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun G2Screen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val controller = container.overlayController
    val scope = rememberCoroutineScope()
    val status by controller.status.collectAsStateWithLifecycle()

    // 首次进入时与服务当前内容对齐（服务可能已在运行）
    val initial = remember { controller.status.value.content }
    var shape by remember { mutableStateOf(initial?.shape ?: ReticleShape.DOT_RING) }
    var params by remember { mutableStateOf(initial?.params ?: ReticleParams(size = 40, thickness = 3)) }
    var touring by remember { mutableStateOf(false) }

    val running = status.running && status.visible
    val colors = SightCraftTheme.colors

    fun push(newShape: ReticleShape = shape, newParams: ReticleParams = params) {
        shape = newShape
        params = newParams
        if (status.running) controller.update(OverlayContent(newShape, newParams))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScTopBar(title = "G2 验证 · 悬浮准星", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 预览（真实渲染器几何，1:1 dp）
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ReticleCanvas(shape = shape, params = params, modifier = Modifier.size(140.dp))
                }
            }

            // 状态回显
            ScCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = buildString {
                            append("服务：")
                            append(if (status.running) "运行中" else "已停止")
                            append(" · 窗口：")
                            append(if (status.visible) "可见" else "不可见")
                            if (status.paused) append(" · 暂停中")
                            if (controller.canDrawOverlays()) append(" · 权限 OK") else append(" · 无悬浮窗权限")
                        },
                        style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                    )
                    Text(
                        text = "更新：${status.lastUpdatePath ?: "-"} · 调度 ${ms(status.lastScheduleMs)} ms · 绘制 ${ms(status.lastDrawMs)} ms",
                        style = SightCraftType.caption,
                        color = colors.ink2,
                    )
                    Text(
                        text = "窗口 [${status.windowX}, ${status.windowY}, ${status.windowSidePx}] px",
                        style = SightCraftType.caption,
                        color = colors.ink2,
                    )
                    status.lastError?.let { error ->
                        Text(text = error, style = SightCraftType.caption, color = colors.danger)
                    }
                }
            }

            // 开关与自动巡览
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScButton(
                    text = if (running) "关闭悬浮准星" else "开启悬浮准星",
                    onClick = {
                        if (running) {
                            controller.stop()
                        } else if (!controller.canDrawOverlays()) {
                            Toast.makeText(context, "请先授予「显示在其他应用上层」权限", Toast.LENGTH_LONG).show()
                            runCatching {
                                context.startActivity(
                                    controller.overlayPermissionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        } else {
                            controller.start(OverlayContent(shape, params))
                        }
                    },
                    variant = if (running) ScButtonVariant.Ghost else ScButtonVariant.Primary,
                    size = ScButtonSize.Sm,
                    modifier = Modifier.weight(1f),
                )
                ScButton(
                    text = "7 形状巡览",
                    onClick = {
                        touring = true
                        scope.launch {
                            val p = params
                            for (s in ReticleShape.entries) {
                                shape = s
                                controller.update(OverlayContent(s, p))
                                delay(800)
                            }
                            touring = false
                        }
                    },
                    variant = ScButtonVariant.Tint,
                    size = ScButtonSize.Sm,
                    enabled = running && !touring,
                )
            }

            ScButton(
                text = "全部参数巡览（大小 / 粗细 / 描边 / 描边色 / 留空 / 颜色 / 透明度 / 旋转）",
                onClick = {
                    touring = true
                    scope.launch {
                        val s = shape
                        val steps = listOf(
                            "base" to ReticleParams(size = 18, thickness = 3, outline = 1, outlineColor = "#000000", gap = 30, alpha = 100, color = "#FF3B30", rotation = 0),
                            "size 18 -> 64" to ReticleParams(size = 64, thickness = 3, outline = 1, outlineColor = "#000000", gap = 30, alpha = 100, color = "#FF3B30", rotation = 0),
                            "thickness 3 -> 10" to ReticleParams(size = 64, thickness = 10, outline = 1, outlineColor = "#000000", gap = 30, alpha = 100, color = "#FF3B30", rotation = 0),
                            "outline 1 -> 4" to ReticleParams(size = 64, thickness = 10, outline = 4, outlineColor = "#000000", gap = 30, alpha = 100, color = "#FF3B30", rotation = 0),
                            "outlineColor -> #FFFFFF" to ReticleParams(size = 64, thickness = 10, outline = 4, outlineColor = "#FFFFFF", gap = 30, alpha = 100, color = "#FF3B30", rotation = 0),
                            "gap 30 -> 50" to ReticleParams(size = 64, thickness = 10, outline = 4, outlineColor = "#FFFFFF", gap = 50, alpha = 100, color = "#FF3B30", rotation = 0),
                            "color -> #00E5FF · alpha -> 45" to ReticleParams(size = 64, thickness = 10, outline = 4, outlineColor = "#FFFFFF", gap = 50, alpha = 45, color = "#00E5FF", rotation = 0),
                            "rotation -> 45" to ReticleParams(size = 64, thickness = 10, outline = 4, outlineColor = "#FFFFFF", gap = 50, alpha = 45, color = "#00E5FF", rotation = 45),
                        )
                        for ((_, step) in steps) {
                            params = step
                            controller.update(OverlayContent(s, step))
                            delay(700)
                        }
                        touring = false
                    }
                },
                variant = ScButtonVariant.Ghost,
                size = ScButtonSize.Xs,
                enabled = running && !touring,
                modifier = Modifier.fillMaxWidth(),
            )

            // 形状
            Text("形状（7 种）", style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SHAPE_LABELS.forEach { (s, label) ->
                    ScChip(text = label, selected = shape == s, onClick = { push(newShape = s) })
                }
            }

            // 主色
            Text("主色", style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SWATCH_COLORS.forEach { hex ->
                    val selected = params.color == hex
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(ComposeColor(CrosshairArgb.of(hex)))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) colors.accent else colors.lineStrong,
                                shape = CircleShape,
                            )
                            .clickable { push(newParams = params.copy(color = hex)) },
                    )
                }
            }

            // 描边色
            Text("描边色", style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScChip(
                    text = "黑 #000000",
                    selected = params.outlineColor == "#000000",
                    onClick = { push(newParams = params.copy(outlineColor = "#000000")) },
                )
                ScChip(
                    text = "白 #FFFFFF",
                    selected = params.outlineColor == "#FFFFFF",
                    onClick = { push(newParams = params.copy(outlineColor = "#FFFFFF")) },
                )
                ScChip(
                    text = "红 #FF3B30",
                    selected = params.outlineColor == "#FF3B30",
                    onClick = { push(newParams = params.copy(outlineColor = "#FF3B30")) },
                )
            }

            // 数值参数
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    ParamSlider(
                        label = "大小（size）",
                        value = params.size,
                        range = ReticleLimits.SIZE,
                        onChange = { push(newParams = params.copy(size = it)) },
                    )
                }
                ScNumberField(
                    value = params.size,
                    onValueChange = { push(newParams = params.copy(size = it)) },
                    modifier = Modifier.width(92.dp),
                    range = ReticleLimits.SIZE,
                    suffix = "dp",
                )
            }
            ParamSlider(
                label = "粗细（thickness）",
                value = params.thickness,
                range = ReticleLimits.THICKNESS,
                onChange = { push(newParams = params.copy(thickness = it)) },
            )
            ParamSlider(
                label = "描边（outline）",
                value = params.outline,
                range = ReticleLimits.OUTLINE,
                onChange = { push(newParams = params.copy(outline = it)) },
            )
            ParamSlider(
                label = "留空（gap %）",
                value = params.gap,
                range = ReticleLimits.GAP,
                onChange = { push(newParams = params.copy(gap = it)) },
            )
            ParamSlider(
                label = "透明度（alpha %）",
                value = params.alpha,
                range = ReticleLimits.ALPHA,
                onChange = { push(newParams = params.copy(alpha = it)) },
            )
            ParamSlider(
                label = "旋转（rotation °，V1 参数）",
                value = params.rotation,
                range = ReticleLimits.ROTATION,
                onChange = { push(newParams = params.copy(rotation = it, animation = ReticleAnimation.NONE)) },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "当前读数：${shape.wireName} · ${params.color} · size ${params.size} · thick ${params.thickness} · " +
                    "outline ${params.outline} ${params.outlineColor} · gap ${params.gap} · alpha ${params.alpha} · rot ${params.rotation}",
                style = SightCraftType.caption,
                color = colors.muted,
            )
        }
    }
}

@Composable
private fun ParamSlider(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
) {
    val colors = SightCraftTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = SightCraftType.caption, color = colors.muted)
            Text(
                text = "$value",
                style = SightCraftType.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                color = colors.ink,
            )
        }
        ScSlider(
            value = value.toFloat(),
            onValueChange = { raw -> onChange(raw.roundToInt().coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }
}

private fun ms(value: Float?): String = value?.let { String.format(Locale.US, "%.1f", it) } ?: "-"

/** 颜色十六进制 → ARGB（仅 debug 面板取色用，复用主模块渲染器的解析口径）。 */
private object CrosshairArgb {
    fun of(hex: String): Int =
        com.sightcraft.core.overlay.CrosshairRenderer.colorArgb(hex, ReticleParams.DEFAULT_COLOR)
}
