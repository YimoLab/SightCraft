package com.sightcraft.app.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sightcraft.app.AppContainer
import com.sightcraft.app.analytics.Analytics
import com.sightcraft.app.home.ReticleCanvas
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScSlider
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftRadius
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 首启（未完成引导）时品牌启动页的自动停留时长（design/splash.html：轻触任意处可提前继续）；已完成引导的冷启动不停留（W10 / AC-01）。 */
private const val SPLASH_DURATION_MS = 1_400L

// ---------------------------------------------------------------------------------------------
// 启动页（M4-01，design/splash.html）
// ---------------------------------------------------------------------------------------------

/**
 * 启动页状态容器：读取 `AppSettings.onboardingCompleted` 决定去首页还是首启引导（AC-12：清除数据后回到初始引导）。
 * - 首启（未完成引导）：按设计稿（`design/splash.html`「品牌启动页，轻触进入引导」）停留 [SPLASH_DURATION_MS]
 *   或用户轻触任意处 → 引导 3 屏；
 * - 已完成引导的日常冷启动（W10 / AC-01 冷启动 ≤1.5s）：不再等待启动页停留，读完本地状态即进首页
 *   （启动页只占 Android 冷启动首帧的短暂占位；首启的品牌停留不变）。
 * 只触发一次（`handled` 防重入）。
 */
@Composable
fun SplashRoute(
    container: AppContainer,
    onDecided: (onboardingCompleted: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var handled by remember { mutableStateOf(false) }
    val proceed: () -> Unit = {
        if (!handled) {
            handled = true
            scope.launch {
                onDecided(readOnboardingCompleted(container))
            }
        }
    }
    LaunchedEffect(Unit) {
        val completed = readOnboardingCompleted(container)
        if (handled) return@LaunchedEffect
        if (!completed) {
            delay(SPLASH_DURATION_MS)
            if (handled) return@LaunchedEffect
        }
        handled = true
        onDecided(completed)
    }
    SplashScreen(onContinue = proceed, modifier = modifier)
}

/** 读取首启完成标记；读取失败按未完成处理（回到引导不丢人）。 */
private suspend fun readOnboardingCompleted(container: AppContainer): Boolean = runCatching {
    container.stateRepository.state.first().settings.onboardingCompleted
}.getOrDefault(false)

/** 启动页视觉（design/splash.html）：径向渐变底 + 渐隐网格 + 暖光 + 双轨道 + 品牌标 + 品牌名 + 底部提示。 */
@Composable
fun SplashScreen(onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF1B2536),
                            0.58f to Color(0xFF0A101A),
                            1f to Color(0xFF05080E),
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.22f),
                        radius = size.width * 1.2f,
                    ),
                )
                drawMaskedGrid(
                    stepPx = 42.dp.toPx(),
                    lineColor = Color.White.copy(alpha = 0.035f),
                    lineWidthPx = 1.dp.toPx(),
                    maskCenter = Offset(size.width * 0.5f, size.height * 0.38f),
                    maskRadiusPx = size.width * 0.64f,
                )
                // 暖光：left 50% top 31%，320dp 圆，rgba(255,106,31,.2) → 透明 64%
                val glowCenter = Offset(size.width * 0.5f, size.height * 0.31f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(0f to Color(0x33FF6A1F), 0.64f to Color(0x00FF6A1F), 1f to Color.Transparent),
                        center = glowCenter,
                        radius = 160.dp.toPx(),
                    ),
                    radius = 160.dp.toPx(),
                    center = glowCenter,
                )
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onContinue,
            ),
    ) {
        SplashOrbits(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 230.dp)
                .size(300.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))
            SplashMark()
            Spacer(Modifier.height(30.dp))
            Text(
                text = "准星工坊",
                style = SightCraftType.h1.copy(
                    fontSize = 34.sp,
                    lineHeight = 41.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = 2.7.sp,
                ),
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(9.dp))
            Text(
                text = "SIGHTCRAFT",
                style = SightCraftType.eyebrow.copy(fontSize = 10.sp, letterSpacing = 4.4.sp),
                color = colors.accent,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = "把准星，调成你的样子。",
                style = SightCraftType.body.copy(fontSize = 15.sp, fontWeight = FontWeight.W500, letterSpacing = 0.6.sp),
                color = colors.ink2,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val dotColors = listOf(
                    Color.White.copy(alpha = 0.28f),
                    colors.accent,
                    Color.White.copy(alpha = 0.28f),
                )
                dotColors.forEach { dot ->
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .background(dot, CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "轻触任意处继续",
                style = SightCraftType.captionSm.copy(letterSpacing = 1.32.sp),
                color = colors.muted,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "V 1.0.0 · 本地优先",
                style = SightCraftType.monoSmall.copy(letterSpacing = 0.8.sp),
                color = colors.subtle,
            )
            Spacer(Modifier.height(34.dp))
        }
    }
}

/** 启动页双轨道（300dp 方框，对应设计稿 300×300 viewBox）：外圈点线顺时针 46s，内圈虚线逆时针 64s。 */
@Composable
private fun SplashOrbits(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "splashOrbits")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 46_000, easing = LinearEasing)),
        label = "spin",
    )
    val spinReverse by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 64_000, easing = LinearEasing)),
        label = "spinReverse",
    )
    Canvas(modifier = modifier.alpha(0.55f)) {
        val s = size.width / 300f
        val center = Offset(150f * s, 150f * s)
        rotate(degrees = spin, pivot = center) {
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = 118f * s,
                center = center,
                style = Stroke(
                    width = 1f * s,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f * s, 9f * s)),
                ),
            )
            drawCircle(color = Color(0xFFFF7A33), radius = 3f * s, center = Offset(150f * s, 32f * s))
        }
        rotate(degrees = spinReverse, pivot = center) {
            drawCircle(
                color = Color(0x47FF7A33),
                radius = 86f * s,
                center = center,
                style = Stroke(
                    width = 1f * s,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f * s, 8f * s)),
                ),
            )
            drawCircle(color = Color(0xFF35D0E0), radius = 2.4f * s, center = Offset(214f * s, 214f * s))
        }
    }
}

/** 启动页品牌标：116dp 圆角 30dp 品牌橙渐变方块 + 深色准星图形 + 右上虚线圆装饰。 */
@Composable
private fun SplashMark(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier.size(168.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // ::after：right -26 / top -26 / 62×62 虚线圆（30dp 圆角方块居中于 168 容器 → 左上 (26, 26)）
            val center = Offset(26f + 116f + 26f - 31f, 26f - 26f + 31f)
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = 31.dp.toPx(),
                center = Offset(center.x.dp.toPx(), center.y.dp.toPx()),
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 6.dp.toPx())),
                ),
            )
        }
        Box(
            modifier = Modifier
                .size(116.dp)
                .shadow(
                    elevation = 22.dp,
                    shape = shape,
                    ambientColor = Color(0x8CFF6A1F),
                    spotColor = Color(0x8CFF6A1F),
                )
                .background(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFFFF8A3D),
                            0.46f to Color(0xFFFF6A1F),
                            1f to Color(0xFFE84A0C),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(360f, 600f),
                    ),
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(66.dp)) {
                val s = size.width / 66f
                val c = Offset(33f * s, 33f * s)
                val ink = Color(0xFF1A0C04)
                drawCircle(color = ink, radius = 19f * s, center = c, style = Stroke(width = 4.6f * s, cap = StrokeCap.Round))
                drawLine(ink, Offset(33f * s, 24f * s), Offset(33f * s, 42f * s), 4.6f * s, StrokeCap.Round)
                drawLine(ink, Offset(24f * s, 33f * s), Offset(42f * s, 33f * s), 4.6f * s, StrokeCap.Round)
                drawCircle(color = ink, radius = 8.4f * s, center = c)
                drawCircle(color = Color(0xFFFF7A33), radius = 4.6f * s, center = c)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 首启引导 3 屏（M4-01，design/onboarding.html / onboarding-2.html / onboarding-3.html）
// ---------------------------------------------------------------------------------------------

/**
 * 首启引导 3 屏（[step] 0..2），由 MainActivity 持有当前页以便从权限页返回时停在原页。
 *
 * - 第 1 屏：准星样式预览（红点圈 + 3 个幽灵样式 + 尺寸/粗细药丸）；
 * - 第 2 屏：可交互调参卡片（大小 12–48dp / 粗细 1–8dp / 4 种颜色，实时预览，默认红点圈）；
 * - 第 3 屏：悬浮层示意（仅显示准星 · 不读取画面），「稍后再说」回首页，「开启悬浮层」进权限与保活页；
 *   正文下方附 PRD 11.2 游戏协议提示（AC-13：首启与关于页均需出现）；
 * - 「跳过」/「稍后再说」直接把引导标记为已完成（`onSkip`）；埋点 `onboarding_step`：每屏曝光 `view`，前进 `next`，跳过 `skip`。
 */
@Composable
fun OnboardingRoute(
    step: Int,
    onStepChange: (Int) -> Unit,
    onSkip: () -> Unit,
    onEnableOverlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = step.coerceIn(0, 2)
    LaunchedEffect(current) {
        Analytics.record(
            Analytics.EVENT_ONBOARDING_STEP,
            mapOf(
                Analytics.PARAM_STEP to (current + 1).toString(),
                Analytics.PARAM_ACTION to Analytics.ACTION_VIEW,
            ),
        )
    }
    OnboardingScreen(
        step = current,
        onNext = {
            Analytics.record(
                Analytics.EVENT_ONBOARDING_STEP,
                mapOf(
                    Analytics.PARAM_STEP to (current + 1).toString(),
                    Analytics.PARAM_ACTION to Analytics.ACTION_NEXT,
                ),
            )
            onStepChange((current + 1).coerceAtMost(2))
        },
        onBack = { if (current > 0) onStepChange(current - 1) },
        onSkip = {
            Analytics.record(
                Analytics.EVENT_ONBOARDING_STEP,
                mapOf(
                    Analytics.PARAM_STEP to (current + 1).toString(),
                    Analytics.PARAM_ACTION to Analytics.ACTION_SKIP,
                ),
            )
            onSkip()
        },
        onEnableOverlay = onEnableOverlay,
        modifier = modifier,
    )
}

@Composable
private fun OnboardingScreen(
    step: Int,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onEnableOverlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF172234),
                            0.62f to Color(0xFF0A101A),
                            1f to Color(0xFF070C14),
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.26f),
                        radius = size.width * 1.1f,
                    ),
                )
                drawMaskedDots(
                    stepPx = 22.dp.toPx(),
                    radiusPx = 1.dp.toPx(),
                    color = Color.White.copy(alpha = 0.06f),
                    maskCenter = Offset(size.width * 0.5f, size.height * 0.36f),
                    maskRadiusPx = size.width * 0.62f,
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            ObTopBar(onSkip = onSkip)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (step) {
                    0 -> ObArtA(Modifier.fillMaxWidth())
                    1 -> ObArtB(Modifier.fillMaxWidth())
                    else -> ObArtC(Modifier.fillMaxWidth())
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp, end = 28.dp, top = 24.dp),
            ) {
                Text(
                    text = onboardingTitle(step, colors.accent),
                    style = SightCraftType.h1.copy(
                        fontWeight = FontWeight.W800,
                        lineHeight = 36.2.sp,
                        letterSpacing = 0.4.sp,
                    ),
                    color = colors.ink,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = onboardingBody(step),
                    style = SightCraftType.body.copy(
                        fontSize = 15.sp,
                        lineHeight = 26.3.sp,
                        letterSpacing = 0.3.sp,
                    ),
                    color = colors.ink2,
                    modifier = Modifier.widthIn(max = 322.dp),
                )
                // PRD 11.2 游戏协议提示（AC-13：首启引导第 3 屏与设置「关于」页均需出现）
                if (step == 2) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "部分游戏可能对第三方悬浮窗有检测或限制，请遵守所游玩游戏的用户协议；本产品不保证任何游戏内的显示效果。",
                        style = SightCraftType.captionSm.copy(fontSize = 11.sp, lineHeight = 17.sp),
                        color = colors.muted,
                        modifier = Modifier.widthIn(max = 322.dp),
                    )
                }
            }
            ObFooter(
                step = step,
                onNext = onNext,
                onBack = onBack,
                onSkip = onSkip,
                onEnableOverlay = onEnableOverlay,
            )
        }
    }
}

@Composable
private fun ObTopBar(onSkip: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(modifier = Modifier.size(22.dp)) {
                val s = size.width / 22f
                val c = Offset(11f * s, 11f * s)
                drawCircle(color = colors.accent, radius = 7f * s, center = c, style = Stroke(width = 2.4f * s))
                drawCircle(color = colors.accent, radius = 2.6f * s, center = c)
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = "准星工坊",
                style = SightCraftType.label.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight(650),
                    letterSpacing = 0.78.sp,
                ),
                color = colors.ink2,
            )
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onSkip)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "跳过",
                style = SightCraftType.label.copy(fontWeight = FontWeight.W500, letterSpacing = 0.52.sp),
                color = colors.muted,
            )
        }
    }
}

private fun onboardingTitle(step: Int, accent: Color): AnnotatedString = when (step) {
    0 -> buildAnnotatedString {
        append("同一把枪，\n不同的")
        withStyle(SpanStyle(color = accent)) { append("手感") }
        append("。")
    }
    1 -> buildAnnotatedString {
        append("所见即所得，\n调完就")
        withStyle(SpanStyle(color = accent)) { append("上场") }
        append("。")
    }
    else -> buildAnnotatedString {
        append("悬浮在你\n")
        withStyle(SpanStyle(color = accent)) { append("需要") }
        append("的地方。")
    }
}

private fun onboardingBody(step: Int): String = when (step) {
    0 -> "准星的大小、粗细、形状与颜色，都会悄悄改变你的瞄准节奏。先找到属于自己的那一种。"
    1 -> "拖动滑杆、换一种颜色，准星立刻回应你。暗场、明场、杂景三种靶面，在编辑器里随时切换。"
    else -> "授权「显示在其他应用上层」后，准星会以轻量悬浮窗停留在最上层；下拉通知栏，随时一键显隐。"
}

@Composable
private fun ObFooter(
    step: Int,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onEnableOverlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 34.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(3) { index ->
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (index == step) 24.dp else 6.dp)
                            .background(
                                color = if (index == step) colors.accent else Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(999.dp),
                            ),
                    )
                }
            }
            Text(
                text = "0${step + 1} / 03",
                style = SightCraftType.monoSmall.copy(fontWeight = FontWeight.W600, letterSpacing = 1.8.sp),
                color = colors.muted,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (step) {
                0 -> {
                    Spacer(Modifier.weight(1f))
                    ObNextButton(
                        text = "下一步",
                        icon = SightCraftIcons.ChevronRight,
                        onClick = onNext,
                        modifier = Modifier.width(176.dp),
                    )
                }
                1 -> {
                    ObTextLink(text = "上一步", onClick = onBack)
                    ObNextButton(
                        text = "下一步",
                        icon = SightCraftIcons.ChevronRight,
                        onClick = onNext,
                        modifier = Modifier.weight(1f),
                    )
                }
                else -> {
                    ObTextLink(text = "稍后再说", onClick = onSkip)
                    ObNextButton(
                        text = "开启悬浮层",
                        icon = SightCraftIcons.ShieldCheck,
                        onClick = onEnableOverlay,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ObTextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = SightCraftType.label.copy(fontWeight = FontWeight.W600, letterSpacing = 0.26.sp),
            color = colors.muted,
        )
    }
}

/** 主按钮（app.css `.btn--primary`）：品牌橙纵向渐变 + 深色墨字，图标在文字右侧（引导页设计稿）。 */
@Composable
private fun ObNextButton(
    text: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(SightCraftRadius.button)
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFFF7E3A), Color(0xFFFF6A1F), Color(0xFFF65F17)),
                ),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, style = SightCraftType.button, color = colors.accentInk, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        ScIcon(icon = icon, contentDescription = null, tint = colors.accentInk, size = 16.dp)
    }
}

// ---------------------------------------------------------------------------------------------
// 第 1 屏：准星样式预览
// ---------------------------------------------------------------------------------------------

@Composable
private fun ObArtA(modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .aspectRatio(350f / 286f)
            .clip(shape)
            .background(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFF111D30),
                        0.62f to Color(0xFF0A111D),
                        1f to Color(0xFF060A12),
                    ),
                    center = Offset(500f, 480f),
                    radius = 900f,
                ),
                shape = shape,
            )
            .border(1.dp, colors.line, shape)
            .drawBehind {
                drawMaskedGrid(
                    stepPx = 26.dp.toPx(),
                    lineColor = Color.White.copy(alpha = 0.05f),
                    lineWidthPx = 1.dp.toPx(),
                    maskCenter = Offset(size.width / 2f, size.height / 2f),
                    maskRadiusPx = size.width * 0.78f,
                )
            },
    ) {
        ObFigureA(modifier = Modifier.fillMaxSize())
        ObPill(
            number = "18",
            label = "dp 大小",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 20.dp),
        )
        ObPill(
            number = "3",
            label = "dp 粗细",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 20.dp),
        )
        Text(
            text = "红点圈 · 预览",
            style = SightCraftType.monoSmall.copy(letterSpacing = 1.sp),
            color = colors.muted,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun ObPill(number: String, label: String, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .shadow(elevation = 8.dp, shape = shape, ambientColor = Color(0x99000000), spotColor = Color(0x99000000))
            .background(Color(0xDB0F1724), shape)
            .border(1.dp, colors.lineStrong, shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(colors.accent, CircleShape),
        )
        Spacer(Modifier.width(7.dp))
        Text(text = number, style = SightCraftType.monoCaption.copy(fontWeight = FontWeight.W700), color = colors.ink)
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            style = SightCraftType.captionSm.copy(letterSpacing = 0.33.sp),
            color = colors.muted,
            maxLines = 1,
        )
    }
}

/** 第 1 屏插画（350×286 视口按容器宽度缩放）：暖光 + 虚线轨道 + 十字刻度 + 3 个幽灵样式 + 红点圈主视觉。 */
@Composable
private fun ObFigureA(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.width / 350f
        val center = Offset(175f * s, 140f * s)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(0f to Color(0x42FF6A1F), 1f to Color(0x00FF6A1F)),
                center = center,
                radius = 118f * s,
            ),
            radius = 118f * s,
            center = center,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.13f),
            radius = 94f * s,
            center = center,
            style = Stroke(
                width = 1f * s,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f * s, 9f * s)),
            ),
        )
        val tickColor = Color.White.copy(alpha = 0.16f)
        val tickWidth = 1.2f * s
        drawLine(tickColor, Offset(175f * s, 20f * s), Offset(175f * s, 42f * s), tickWidth, StrokeCap.Round)
        drawLine(tickColor, Offset(175f * s, 238f * s), Offset(175f * s, 260f * s), tickWidth, StrokeCap.Round)
        drawLine(tickColor, Offset(55f * s, 140f * s), Offset(77f * s, 140f * s), tickWidth, StrokeCap.Round)
        drawLine(tickColor, Offset(273f * s, 140f * s), Offset(295f * s, 140f * s), tickWidth, StrokeCap.Round)

        // 幽灵样式 A：小冰青圆环（86, 78）
        translate(86f * s, 78f * s) {
            val c = Offset.Zero
            drawCircle(Color.Black.copy(alpha = 0.9f), radius = 17f * s, center = c, style = Stroke(5.4f * s))
            drawCircle(Color(0xFF00E5FF).copy(alpha = 0.9f), radius = 17f * s, center = c, style = Stroke(2.6f * s))
            drawCircle(Color(0xFF00E5FF).copy(alpha = 0.9f), radius = 2.4f * s, center = c)
        }
        // 幽灵样式 B：四角括号（270, 208）
        translate(270f * s, 208f * s) {
            val yellow = Color(0xFFFFD60A).copy(alpha = 0.9f)
            val w = 2.8f * s
            drawLine(yellow, Offset(-16f * s, -6f * s), Offset(-5f * s, -6f * s), w, StrokeCap.Round)
            drawLine(yellow, Offset(-16f * s, -6f * s), Offset(-16f * s, 5f * s), w, StrokeCap.Round)
            drawLine(yellow, Offset(16f * s, -6f * s), Offset(5f * s, -6f * s), w, StrokeCap.Round)
            drawLine(yellow, Offset(16f * s, -6f * s), Offset(16f * s, 5f * s), w, StrokeCap.Round)
            drawLine(yellow, Offset(-16f * s, 6f * s), Offset(-5f * s, 6f * s), w, StrokeCap.Round)
            drawLine(yellow, Offset(-16f * s, 6f * s), Offset(-16f * s, -5f * s), w, StrokeCap.Round)
            drawLine(yellow, Offset(16f * s, 6f * s), Offset(5f * s, 6f * s), w, StrokeCap.Round)
            drawLine(yellow, Offset(16f * s, 6f * s), Offset(16f * s, -5f * s), w, StrokeCap.Round)
        }
        // 幽灵样式 C：细十字（64, 212）
        translate(64f * s, 212f * s) {
            val alpha = 0.72f
            val paths = listOf(
                Offset(-16f, 0f) to Offset(-3f, 0f),
                Offset(3f, 0f) to Offset(16f, 0f),
                Offset(0f, -16f) to Offset(0f, -3f),
                Offset(0f, 3f) to Offset(0f, 16f),
            )
            paths.forEach { (a, b) ->
                drawLine(
                    color = Color.Black.copy(alpha = alpha),
                    start = Offset(a.x * s, a.y * s),
                    end = Offset(b.x * s, b.y * s),
                    strokeWidth = 4.4f * s,
                    cap = StrokeCap.Round,
                )
            }
            paths.forEach { (a, b) ->
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(a.x * s, a.y * s),
                    end = Offset(b.x * s, b.y * s),
                    strokeWidth = 1.6f * s,
                    cap = StrokeCap.Round,
                )
            }
        }
        // 主视觉：红点圈（175, 140）——黑描边环 + 红环 + 黑底圆点 + 红点
        translate(175f * s, 140f * s) {
            val c = Offset.Zero
            drawCircle(Color.Black, radius = 46f * s, center = c, style = Stroke(14f * s))
            drawCircle(Color(0xFFFF3B30), radius = 46f * s, center = c, style = Stroke(8.4f * s))
            drawCircle(Color.Black, radius = 15f * s, center = c)
            drawCircle(Color(0xFFFF3B30), radius = 12.2f * s, center = c)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 第 2 屏：可交互调参卡片
// ---------------------------------------------------------------------------------------------

@Composable
private fun ObArtB(modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    var retSize by rememberSaveable { mutableIntStateOf(24) }
    var thickness by rememberSaveable { mutableIntStateOf(4) }
    var colorHex by rememberSaveable { mutableStateOf("#FF3B30") }
    val swatches = listOf("#FF3B30", "#00E5FF", "#32D74B", "#FFFFFF")
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .shadow(elevation = 26.dp, shape = shape, ambientColor = Color(0xCC000000), spotColor = Color(0xCC000000))
            .clip(shape)
            .background(colors.surface, shape)
            .border(1.dp, colors.line, shape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to Color(0xFF101C2D),
                                0.68f to Color(0xFF080D16),
                                1f to Color(0xFF05080E),
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.48f),
                            radius = size.width * 0.8f,
                        ),
                    )
                    drawMaskedGrid(
                        stepPx = 22.dp.toPx(),
                        lineColor = Color.White.copy(alpha = 0.045f),
                        lineWidthPx = 1.dp.toPx(),
                        maskCenter = Offset(size.width * 0.5f, size.height * 0.5f),
                        maskRadiusPx = size.width * 0.72f,
                    )
                    drawLine(
                        color = colors.line,
                        start = Offset(0f, size.height - 0.5.dp.toPx()),
                        end = Offset(size.width, size.height - 0.5.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            ReticleCanvas(
                shape = ReticleShape.DOT_RING,
                params = ReticleParams(
                    color = colorHex,
                    size = retSize,
                    thickness = thickness,
                    outline = 3,
                    gap = 30,
                    alpha = 100,
                ),
                modifier = Modifier.size(122.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB30A101A))
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "LIVE · 预览",
                    style = SightCraftType.monoSmall.copy(letterSpacing = 0.8.sp),
                    color = colors.muted,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 15.dp),
        ) {
            ObSliderRow(
                label = "大小",
                value = retSize.toFloat(),
                valueText = "$retSize dp",
                onValueChange = { retSize = it.roundToInt() },
                valueRange = 12f..48f,
                steps = 35,
            )
            ObSliderRow(
                label = "粗细",
                value = thickness.toFloat(),
                valueText = "$thickness dp",
                onValueChange = { thickness = it.roundToInt() },
                valueRange = 1f..8f,
                steps = 6,
            )
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.line),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "颜色",
                    style = SightCraftType.label,
                    color = colors.ink2,
                )
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    swatches.forEach { hex ->
                        val selected = hex == colorHex
                        val swatchColor = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) colors.surface2 else Color.Transparent)
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .border(2.dp, swatchColor, CircleShape)
                                        .padding(4.dp)
                                        .background(swatchColor, CircleShape),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(swatchColor, CircleShape)
                                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ObSliderRow(
    label: String,
    value: Float,
    valueText: String,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier,
) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = SightCraftType.label,
            color = colors.ink2,
            modifier = Modifier.width(40.dp),
            maxLines = 1,
        )
        ScSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            valueRange = valueRange,
            steps = steps,
        )
        Text(
            text = valueText,
            style = SightCraftType.monoValue.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = colors.ink,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 50.dp), // 1.3 倍字号下「24 dp」不截断（M5-05）
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 第 3 屏：悬浮层示意
// ---------------------------------------------------------------------------------------------

@Composable
private fun ObArtC(modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .aspectRatio(350f / 286f)
            .clip(shape)
            .background(Color(0xFF060A12), shape)
            .border(1.dp, colors.line, shape),
    ) {
        ObWorld(modifier = Modifier.fillMaxSize())
        // 安全提示药丸
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 16.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xC7080E18))
                .border(1.dp, colors.ok.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScIcon(icon = SightCraftIcons.ShieldCheck, contentDescription = null, tint = colors.ok, size = 13.dp)
            Spacer(Modifier.width(5.dp))
            Text(
                text = "仅显示准星 · 不读取画面",
                style = SightCraftType.captionSm.copy(fontWeight = FontWeight.W600, letterSpacing = 0.22.sp),
                color = colors.ok,
                maxLines = 1,
            )
        }
        // 悬浮窗示意（78dp 圆角 24dp + 抓取点 + 准星 + 下方标签）
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .shadow(elevation = 16.dp, shape = RoundedCornerShape(24.dp), ambientColor = Color(0xB3000000), spotColor = Color(0xB3000000))
                    .background(Color(0xE60D1421), RoundedCornerShape(24.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(3.dp)
                                    .background(Color.White.copy(alpha = 0.32f), CircleShape),
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Canvas(modifier = Modifier.size(36.dp)) {
                        val s = size.width / 36f
                        val c = Offset(18f * s, 18f * s)
                        drawCircle(Color.Black, radius = 10f * s, center = c, style = Stroke(6f * s))
                        drawCircle(Color(0xFFFF7A33), radius = 10f * s, center = c, style = Stroke(3.2f * s))
                        drawCircle(Color.Black, radius = 4.4f * s, center = c)
                        drawCircle(Color(0xFFFF7A33), radius = 2.8f * s, center = c)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xD10A101A))
                    .border(1.dp, colors.line, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "悬浮窗 · 可拖动",
                    style = SightCraftType.monoSmall.copy(letterSpacing = 0.8.sp),
                    color = colors.ink2,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = "OVERLAY · ON",
            style = SightCraftType.monoSmall.copy(letterSpacing = 1.sp),
            color = colors.muted,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
        )
    }
}

/** 第 3 屏场景插画（350×286 视口）：暮色天空 + 落日 + 远山 + 地面 + 远处目标 + 近景遮挡 + 暗角。 */
@Composable
private fun ObWorld(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.width / 350f
        fun vx(x: Float) = x * s
        fun vy(y: Float) = y * s
        fun pathOf(points: List<Pair<Float, Float>>): Path = Path().apply {
            moveTo(vx(points[0].first), vy(points[0].second))
            for (i in 1 until points.size) lineTo(vx(points[i].first), vy(points[i].second))
            close()
        }

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF1C2540),
                    0.48f to Color(0xFF5B3550),
                    0.8f to Color(0xFFC9654A),
                    1f to Color(0xFFF0A25C),
                ),
            ),
        )
        val sun = Offset(vx(252f), vy(164f))
        drawCircle(color = Color(0xE6FFD8A0), radius = 46f * s, center = sun)
        drawCircle(color = Color(0x24FFD8A0), radius = 74f * s, center = sun)

        drawPath(
            path = pathOf(
                listOf(
                    0f to 172f, 44f to 146f, 88f to 164f, 142f to 132f, 196f to 166f,
                    246f to 148f, 302f to 170f, 350f to 152f, 350f to 286f, 0f to 286f,
                ),
            ),
            color = Color(0xFF4B2E4A).copy(alpha = 0.92f),
        )
        drawPath(
            path = pathOf(
                listOf(
                    0f to 190f, 62f to 172f, 120f to 188f, 190f to 170f, 256f to 190f,
                    310f to 178f, 350f to 190f, 350f to 286f, 0f to 286f,
                ),
            ),
            color = Color(0xFF2B2036),
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF3A2433), Color(0xFF0B0A12)),
                startY = vy(186f),
                endY = vy(286f),
            ),
            topLeft = Offset(0f, vy(186f)),
            size = Size(vx(350f), vy(100f)),
        )

        val targetAlpha = 0.85f
        drawRoundRect(
            color = Color(0xFF171426).copy(alpha = targetAlpha),
            topLeft = Offset(vx(58f), vy(150f)),
            size = Size(vx(22f), vy(34f)),
            cornerRadius = CornerRadius(3f * s),
        )
        drawRoundRect(
            color = Color(0xFF171426).copy(alpha = targetAlpha),
            topLeft = Offset(vx(64f), vy(140f)),
            size = Size(vx(10f), vy(10f)),
            cornerRadius = CornerRadius(2f * s),
        )
        drawCircle(
            color = Color(0xFFFFD60A).copy(alpha = targetAlpha),
            radius = 7f * s,
            center = Offset(vx(128f), vy(202f)),
            style = Stroke(width = 2f * s),
        )
        drawCircle(
            color = Color(0xFFFF7A33).copy(alpha = targetAlpha),
            radius = 10f * s,
            center = Offset(vx(226f), vy(216f)),
            style = Stroke(width = 2.4f * s),
        )

        drawPath(
            path = pathOf(
                listOf(
                    0f to 286f, 0f to 232f, 70f to 210f, 128f to 236f, 180f to 214f,
                    248f to 244f, 306f to 224f, 350f to 242f, 350f to 286f,
                ),
            ),
            color = Color(0xFF100D18),
        )
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(0.45f to Color.Transparent, 1f to Color(0xC704070E)),
                center = Offset(vx(175f), vy(137f)),
                radius = 252f * s,
            ),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 背景 / 网格绘制工具
// ---------------------------------------------------------------------------------------------

/** 渐隐线网格（设计稿 `background-image: linear-gradient(...)` + `mask-image: radial-gradient(...)`）。 */
private fun DrawScope.drawMaskedGrid(
    stepPx: Float,
    lineColor: Color,
    lineWidthPx: Float,
    maskCenter: Offset,
    maskRadiusPx: Float,
) {
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(Offset.Zero, size), Paint())
        var x = 0f
        while (x <= size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), lineWidthPx)
            x += stepPx
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), lineWidthPx)
            y += stepPx
        }
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(0f to Color.Black, 1f to Color.Transparent),
                center = maskCenter,
                radius = maskRadiusPx,
            ),
            blendMode = BlendMode.DstIn,
        )
        canvas.restore()
    }
}

/** 渐隐点阵（引导页 `radial-gradient(rgba(255,255,255,.06) 1px, transparent 1px)` + 径向蒙版）。 */
private fun DrawScope.drawMaskedDots(
    stepPx: Float,
    radiusPx: Float,
    color: Color,
    maskCenter: Offset,
    maskRadiusPx: Float,
) {
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(Offset.Zero, size), Paint())
        var y = stepPx / 2f
        while (y < size.height) {
            var x = stepPx / 2f
            while (x < size.width) {
                drawCircle(color = color, radius = radiusPx, center = Offset(x, y))
                x += stepPx
            }
            y += stepPx
        }
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(0f to Color.Black, 1f to Color.Transparent),
                center = maskCenter,
                radius = maskRadiusPx,
            ),
            blendMode = BlendMode.DstIn,
        )
        canvas.restore()
    }
}
