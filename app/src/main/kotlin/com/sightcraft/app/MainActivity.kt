package com.sightcraft.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import com.sightcraft.app.analytics.Analytics
import com.sightcraft.app.code.CodeExportRoute
import com.sightcraft.app.editor.ReticleEditorRoute
import com.sightcraft.app.home.ComingSoonPages
import com.sightcraft.app.home.ComingSoonScreen
import com.sightcraft.app.home.HomeContent
import com.sightcraft.app.home.HomeRoute
import com.sightcraft.app.home.HomeUiState
import com.sightcraft.app.library.LibraryRoute
import com.sightcraft.app.library.LibraryTab
import com.sightcraft.app.onboarding.OnboardingRoute
import com.sightcraft.app.onboarding.SplashRoute
import com.sightcraft.app.permission.PermissionRoute
import com.sightcraft.app.profile.ProfileRoute
import com.sightcraft.app.quick.QuickControlsRoute
import com.sightcraft.app.settings.SettingsRoute
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.overlay.OverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 应用内路由（W5 起手工导航；W6 / M5-07 起接入底部 5 Tab；W7 / M4-01 起接入启动页、首启引导与权限与保活页；
 * W8 起接入正式首页、准星库、设置页与快捷控制页）：
 * Splash 启动页 →（首启）Onboarding 3 屏 → Permission 权限与保活页 → Home 首页；
 * Home / Presets / Training / Tools / Profile 为底部 5 Tab 对应页（训练 / 工具按 D7 为「即将上线」占位，
 * 准星库自 W8 起为正式页，我的自 W7 起为正式页），Settings 设置页（从「我的」齿轮进入），
 * QuickControls 快捷控制页（从「我的 → 快捷控制」或「设置 → 快捷控制」进入），
 * Code 为准星码页，Editor 为编辑当前准星过渡页。
 */
enum class AppRoute {
    Splash, Onboarding, Permission, Home, Presets, Training, Tools, Profile,
    Settings, QuickControls, Code, Editor,
}

/** 底部 Tab → 应用路由（M5-07）。 */
internal fun ScTab.toRoute(): AppRoute = when (this) {
    ScTab.Home -> AppRoute.Home
    ScTab.Presets -> AppRoute.Presets
    ScTab.Training -> AppRoute.Training
    ScTab.Tools -> AppRoute.Tools
    ScTab.Profile -> AppRoute.Profile
}

/** 应用路由 → 底部 Tab（仅 5 个 Tab 路由有值）。 */
internal fun AppRoute.toTabOrNull(): ScTab? = when (this) {
    AppRoute.Home -> ScTab.Home
    AppRoute.Presets -> ScTab.Presets
    AppRoute.Training -> ScTab.Training
    AppRoute.Tools -> ScTab.Tools
    AppRoute.Profile -> ScTab.Profile
    AppRoute.Splash, AppRoute.Onboarding, AppRoute.Permission,
    AppRoute.Settings, AppRoute.QuickControls, AppRoute.Code, AppRoute.Editor,
    -> null
}

/**
 * 唯一 Activity。
 * W2（M0-03）起接入设计系统主题，并以「首页原型」承载验收（design/home.html → Compose）；
 * W3（M1-02 ~ M1-04）起首页开关 / 快捷预设驱动真实的悬浮准星前台服务；
 * W5（M2-02 / M3-02 / M3-04 / M3-07）起增加准星码页、编辑过渡页与小窗菜单直达；
 * W6（M5-07）起底部 5 Tab 接入路由：首页 / 准星库 / 训练 / 工具 / 我的（后四者当时为占位页）；
 * W7（M4-01 / M4-02 / M4-03 / M5-04 起步）起：
 * - 冷启动先进启动页（Splash），按 `AppSettings.onboardingCompleted` 决定进首页或首启引导 3 屏；
 *   W10（AC-01 冷启动 ≤1.5s）起仅首启在启动页停留 1.4s（可轻触跳过），已完成引导的日常冷启动读完本地状态即进首页
 *   （见 `SplashRoute`），并记 `first_screen_ready` 埋点；
 * - 引导第 3 屏「开启悬浮层」进权限与保活页（`permissionFromOnboarding = true`），授权返回后自动开启默认准星并回首页；
 * - 「跳过 / 稍后再说 / 完成 / 开启成功」都会把 `onboardingCompleted` 置为 true（清除数据后回到初始引导，AC-12）；
 * - 「我的」Tab 为正式页（离线玩家卡、Pro 横幅、权限与保活自检入口、准星码入口）；
 * - 埋点 `app_open`（冷 / 暖启动、是否首次打开、版本号；`Analytics` 仅内存 + 日志，D8 未拍板）；
 * W8（M5-01 / M5-02 / M5-06 起步 / M5-04）起：
 * - 「准星库」Tab 为正式页（[LibraryRoute]）：分段「我的预设 / 官方模板」状态 `libraryTab` 在此提升并保存，
 *   首页「管理 / 新建预设 / 精选模板 / 全部 12 套」与底部 Tab 点击都会先设定分段再切路由；官方模板分段内
 *   系统返回键先回「我的预设」（由 LibraryRoute 内部 BackHandler 处理）；
 * - 准星码页支持 `initialTab`：准星库「导入准星码」直达导入 Tab，返回目标记录在 `codeBackTo`（首页 / 我的 / 准星库）；
 * - 设置页（[SettingsRoute]）与快捷控制页（[QuickControlsRoute]）为二级页面，返回键回「我的」；快捷控制「完成」回首页；
 * - 「清除本地数据」后重置引导步骤并回到首启引导（AC-12）；
 * - 系统返回键：引导页内回到上一屏；权限页回到引导第 3 屏或「我的」；准星码页回到进入它的页面；
 *   编辑页回到进入它的 Tab（首页 / 准星库）；设置 / 快捷控制回「我的」；其余非首页页面回首页。
 * 路由在配置变更（旋转等）时保存恢复。
 * W9（M5-03 / M4-04）起：
 * - 编辑页（[ReticleEditorRoute]）为正式编辑器：目标预设 id 由 `editorTarget` 记录（首页当前预设 / 准星库中编辑的预设 /
 *   新建或复制的预设；小窗菜单「编辑当前准星」为 null = 当前生效预设），返回目标 `editorBackTo`（首页 / 准星库），
 *   二者随 `onSaveInstanceState` 保存恢复；编辑页「应用并开启」成功后直接回首页；
 * - 本地数据读取失败回退默认配置时（`StateRepository.storageNotice`）弹一次 Toast 并确认（PRD 6.5 / M4-04）。
 */
class MainActivity : ComponentActivity() {

    private val route = MutableStateFlow(AppRoute.Home)

    /** 编辑页目标预设 id（M5-03）：null = 当前生效预设（小窗菜单「编辑当前准星」进入）；随实例状态保存恢复。 */
    private val editorTarget = MutableStateFlow<String?>(null)

    /** 编辑页返回目标（首页 / 准星库）；随实例状态保存恢复。 */
    private val editorBackTo = MutableStateFlow(AppRoute.Home)

    private var coldOpenRecorded = false

    /** W10 / AC-01 冷启动埋点：本次进程正从启动页离开、等待首个页面（首页 / 引导）完成首帧合成。 */
    private var awaitingFirstScreenFromSplash = false

    /** `first_screen_ready` 每进程只记一次。 */
    private var firstScreenReadyRecorded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 页面恒为深色底：强制状态栏 / 导航栏使用浅色图标
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val container = (application as SightCraftApplication).container
        if (savedInstanceState != null) {
            // 配置变更恢复：保持当前 Tab / 页面，而不是重置回启动页或首页
            route.value = savedInstanceState.getString(KEY_ROUTE)
                ?.let { name -> AppRoute.entries.firstOrNull { it.name == name } }
                ?: AppRoute.Splash
            editorTarget.value = savedInstanceState.getString(KEY_EDITOR_TARGET)
            editorBackTo.value = savedInstanceState.getString(KEY_EDITOR_BACK)
                ?.let { name -> AppRoute.entries.firstOrNull { it.name == name } }
                ?: AppRoute.Home
        } else {
            // 冷启动：小窗菜单 / 通知栏的直达路由优先，否则先进启动页（M4-01）
            val fromIntent = routeFromIntent(intent)
            if (fromIntent == AppRoute.Editor) {
                // 小窗菜单「编辑当前准星」：编辑当前生效预设，返回回首页
                editorTarget.value = null
                editorBackTo.value = AppRoute.Home
            }
            route.value = fromIntent ?: AppRoute.Splash
            recordAppOpen(container, cold = true)
        }
        setContent {
            AppTheme {
                val current by route.collectAsState()
                val scope = rememberCoroutineScope()
                var onboardingStep by rememberSaveable { mutableIntStateOf(0) }
                var permissionFromOnboarding by rememberSaveable { mutableStateOf(false) }
                // 准星库分段（我的预设 / 官方模板）：首页入口与底部 Tab 点击均先设定分段再切路由
                var libraryTabName by rememberSaveable { mutableStateOf(LibraryTab.My.name) }
                val libraryTab = LibraryTab.entries.firstOrNull { it.name == libraryTabName } ?: LibraryTab.My
                // 准星码页的返回目标与初始 Tab：从首页 /「我的」/ 准星库进入时分别记录
                var codeBackTo by rememberSaveable { mutableStateOf(AppRoute.Home.name) }
                var codeInitialTab by rememberSaveable { mutableIntStateOf(0) }
                // 编辑页（M5-03）：目标预设 id 与返回目标由 Activity 级 StateFlow 持有（支持小窗菜单直达与配置变更恢复）
                val editorTargetId by editorTarget.collectAsState()
                val editorBack by editorBackTo.collectAsState()
                // M4-04 / PRD 6.5：本地数据读取失败已回退默认配置时提示一次（StorageNotice）
                val storageNotice by container.stateRepository.storageNotice.collectAsState()
                LaunchedEffect(storageNotice) {
                    if (storageNotice != null) {
                        Toast.makeText(this@MainActivity, "本地数据读取失败，已恢复默认配置", Toast.LENGTH_LONG).show()
                        container.stateRepository.acknowledgeStorageNotice()
                    }
                }
                val onSelectTab: (ScTab) -> Unit = { tab ->
                    if (tab == ScTab.Presets) libraryTabName = LibraryTab.My.name
                    route.value = tab.toRoute()
                }
                val routeByName: (String) -> AppRoute = { name ->
                    AppRoute.entries.firstOrNull { it.name == name } ?: AppRoute.Home
                }
                val markOnboardingCompleted: () -> Unit = {
                    scope.launch {
                        container.stateRepository.updateSettings { it.copy(onboardingCompleted = true) }
                    }
                }

                // 系统返回键：引导页 / 权限页 / 准星库官方模板分段 / 设置 / 快捷控制各自有内部处理；
                // 兜底规则——准星码页与编辑页回到进入它们的页面，设置 / 快捷控制回「我的」，其余页面回首页
                BackHandler(
                    enabled = current != AppRoute.Home &&
                        current != AppRoute.Splash &&
                        current != AppRoute.Onboarding &&
                        current != AppRoute.Permission,
                ) {
                    route.value = when (current) {
                        AppRoute.Code -> routeByName(codeBackTo)
                        AppRoute.Editor -> editorBack
                        AppRoute.Settings, AppRoute.QuickControls -> AppRoute.Profile
                        else -> AppRoute.Home
                    }
                }
                BackHandler(enabled = current == AppRoute.Onboarding && onboardingStep > 0) {
                    onboardingStep -= 1
                }

                // W10 / AC-01 冷启动埋点 `first_screen_ready`：从启动页离开后，首个页面（首页 / 引导）完成组合即记录
                // （本效果在首帧合成提交后、绘制前运行，作为「可交互」的耗时口径；每进程一次，见 Analytics）。
                LaunchedEffect(current) {
                    if (awaitingFirstScreenFromSplash && !firstScreenReadyRecorded &&
                        (current == AppRoute.Home || current == AppRoute.Onboarding)
                    ) {
                        awaitingFirstScreenFromSplash = false
                        firstScreenReadyRecorded = true
                        recordFirstScreenReady(
                            if (current == AppRoute.Home) Analytics.SCREEN_HOME else Analytics.SCREEN_ONBOARDING,
                        )
                    }
                }

                when (current) {
                    AppRoute.Splash -> SplashRoute(
                        container = container,
                        onDecided = { completed ->
                            awaitingFirstScreenFromSplash = true
                            route.value = if (completed) AppRoute.Home else AppRoute.Onboarding
                        },
                    )
                    AppRoute.Onboarding -> OnboardingRoute(
                        step = onboardingStep,
                        onStepChange = { onboardingStep = it },
                        onSkip = {
                            markOnboardingCompleted()
                            route.value = AppRoute.Home
                        },
                        onEnableOverlay = {
                            permissionFromOnboarding = true
                            route.value = AppRoute.Permission
                        },
                    )
                    AppRoute.Permission -> PermissionRoute(
                        container = container,
                        fromOnboarding = permissionFromOnboarding,
                        onBack = {
                            route.value = if (permissionFromOnboarding) AppRoute.Onboarding else AppRoute.Profile
                        },
                        onComplete = {
                            route.value = if (permissionFromOnboarding) AppRoute.Home else AppRoute.Profile
                        },
                        onFinished = { route.value = AppRoute.Home },
                    )
                    AppRoute.Home -> HomeRoute(
                        container = container,
                        onOpenCode = {
                            codeBackTo = AppRoute.Home.name
                            codeInitialTab = 0
                            route.value = AppRoute.Code
                        },
                        onOpenEditor = { presetId ->
                            editorTarget.value = presetId
                            editorBackTo.value = AppRoute.Home
                            route.value = AppRoute.Editor
                        },
                        onOpenPresets = {
                            libraryTabName = LibraryTab.My.name
                            route.value = AppRoute.Presets
                        },
                        onOpenTemplates = {
                            libraryTabName = LibraryTab.Official.name
                            route.value = AppRoute.Presets
                        },
                        onSelectTab = onSelectTab,
                    )
                    AppRoute.Presets -> LibraryRoute(
                        container = container,
                        tab = libraryTab,
                        onTabChange = { libraryTabName = it.name },
                        onSelectTab = onSelectTab,
                        onOpenCode = { importTab ->
                            codeBackTo = AppRoute.Presets.name
                            codeInitialTab = if (importTab) 1 else 0
                            route.value = AppRoute.Code
                        },
                        onOpenEditor = { presetId ->
                            editorTarget.value = presetId
                            editorBackTo.value = AppRoute.Presets
                            route.value = AppRoute.Editor
                        },
                    )
                    AppRoute.Profile -> ProfileRoute(
                        container = container,
                        onOpenPermission = {
                            permissionFromOnboarding = false
                            route.value = AppRoute.Permission
                        },
                        onOpenCode = {
                            codeBackTo = AppRoute.Profile.name
                            codeInitialTab = 0
                            route.value = AppRoute.Code
                        },
                        onOpenSettings = { route.value = AppRoute.Settings },
                        onOpenQuickControls = { route.value = AppRoute.QuickControls },
                        onSelectTab = onSelectTab,
                    )
                    AppRoute.Settings -> SettingsRoute(
                        container = container,
                        onBack = { route.value = AppRoute.Profile },
                        onOpenQuickControls = { route.value = AppRoute.QuickControls },
                        onDataCleared = {
                            onboardingStep = 0
                            permissionFromOnboarding = false
                            libraryTabName = LibraryTab.My.name
                            codeBackTo = AppRoute.Home.name
                            codeInitialTab = 0
                            editorTarget.value = null
                            editorBackTo.value = AppRoute.Home
                            route.value = AppRoute.Onboarding
                        },
                    )
                    AppRoute.QuickControls -> QuickControlsRoute(
                        container = container,
                        onBack = { route.value = AppRoute.Profile },
                        onDone = { route.value = AppRoute.Home },
                    )
                    AppRoute.Code -> CodeExportRoute(
                        container = container,
                        onBack = { route.value = routeByName(codeBackTo) },
                        initialTab = codeInitialTab,
                    )
                    AppRoute.Editor -> ReticleEditorRoute(
                        container = container,
                        presetId = editorTargetId,
                        onBack = { route.value = editorBack },
                        onApplied = { route.value = AppRoute.Home },
                    )
                    else -> {
                        val tab = current.toTabOrNull() ?: ScTab.Home
                        ComingSoonScreen(
                            spec = ComingSoonPages.specFor(tab),
                            onSelectTab = onSelectTab,
                        )
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_ROUTE, route.value.name)
        outState.putString(KEY_EDITOR_TARGET, editorTarget.value)
        outState.putString(KEY_EDITOR_BACK, editorBackTo.value.name)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // singleTop + CLEAR_TOP：悬浮小窗菜单 / 通知栏「编辑当前准星」「打开 App」复用现有实例并切换路由
        val target = routeFromIntent(intent)
        if (target == AppRoute.Editor) {
            // 小窗菜单「编辑当前准星」：始终编辑当前生效预设，返回回首页
            editorTarget.value = null
            editorBackTo.value = AppRoute.Home
        }
        route.value = target ?: AppRoute.Home
        recordAppOpen((application as SightCraftApplication).container, cold = false)
    }

    private fun routeFromIntent(intent: Intent?): AppRoute? {
        val open = intent?.getStringExtra(OverlayService.EXTRA_OPEN_ROUTE)
        return when (open) {
            OverlayService.ROUTE_EDITOR -> AppRoute.Editor
            null -> null
            else -> AppRoute.Home
        }
    }

    /** `app_open`（PRD 9.2）：冷 / 暖启动、是否首次打开（引导尚未完成）、versionName。 */
    private fun recordAppOpen(container: AppContainer, cold: Boolean) {
        if (cold) {
            if (coldOpenRecorded) return
            coldOpenRecorded = true
        }
        lifecycleScope.launch {
            val firstOpen = runCatching {
                !container.stateRepository.state.first().settings.onboardingCompleted
            }.getOrDefault(false)
            Analytics.record(
                Analytics.EVENT_APP_OPEN,
                mapOf(
                    Analytics.PARAM_LAUNCH_TYPE to if (cold) Analytics.LAUNCH_COLD else Analytics.LAUNCH_WARM,
                    Analytics.PARAM_FIRST_OPEN to firstOpen.toString(),
                    Analytics.PARAM_VERSION to appVersionName(),
                ),
            )
        }
    }

    /**
     * `first_screen_ready`（W10 / AC-01 冷启动埋点）：距进程启动（[Process.getStartElapsedRealtime]）到首个页面
     * 完成首帧合成的毫秒数 + 页面名。仅内存 + Logcat（D8 未拍板），用于性能基准与回归对比。
     */
    private fun recordFirstScreenReady(screen: String) {
        val sinceProcessStartMs = (SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())
            .coerceAtLeast(0L)
        Analytics.record(
            Analytics.EVENT_FIRST_SCREEN_READY,
            mapOf(
                Analytics.PARAM_SCREEN to screen,
                Analytics.PARAM_SINCE_PROCESS_START_MS to sinceProcessStartMs.toString(),
            ),
        )
    }

    @Suppress("DEPRECATION")
    private fun appVersionName(): String =
        runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "unknown"

    private companion object {
        const val KEY_ROUTE = "sightcraft.route"
        const val KEY_EDITOR_TARGET = "sightcraft.editor.target"
        const val KEY_EDITOR_BACK = "sightcraft.editor.back"
    }
}

/** 应用主题入口：恒为深色（PRD 7.3 深色为默认）；浅色主题将在后续版本提供（设置页已预留说明）。 */
@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    SightCraftTheme(darkTheme = true, content = content)
}

@Preview(showBackground = true, backgroundColor = 0xFF0A101A, widthDp = 390, heightDp = 844)
@Composable
private fun HomePrototypePreview() {
    AppTheme {
        HomeContent(state = HomeUiState())
    }
}
