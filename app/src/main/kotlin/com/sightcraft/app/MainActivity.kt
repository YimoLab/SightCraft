package com.sightcraft.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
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
import com.sightcraft.app.editor.EditorStubScreen
import com.sightcraft.app.home.ComingSoonPages
import com.sightcraft.app.home.ComingSoonScreen
import com.sightcraft.app.home.HomeContent
import com.sightcraft.app.home.HomeRoute
import com.sightcraft.app.home.HomeUiState
import com.sightcraft.app.onboarding.OnboardingRoute
import com.sightcraft.app.onboarding.SplashRoute
import com.sightcraft.app.permission.PermissionRoute
import com.sightcraft.app.profile.ProfileRoute
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.overlay.OverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 应用内路由（W5 起手工导航；W6 / M5-07 起接入底部 5 Tab；W7 / M4-01 起接入启动页、首启引导与权限与保活页）：
 * Splash 启动页 →（首启）Onboarding 3 屏 → Permission 权限与保活页 → Home 首页；
 * Home / Presets / Training / Tools / Profile 为底部 5 Tab 对应页（训练 / 工具按 D7 为「即将上线」占位，
 * 准星库在 W8 交付前占位；我的自 W7 起为正式页），Code 为准星码页，Editor 为编辑当前准星过渡页。
 */
enum class AppRoute { Splash, Onboarding, Permission, Home, Presets, Training, Tools, Profile, Code, Editor }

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
    AppRoute.Splash, AppRoute.Onboarding, AppRoute.Permission, AppRoute.Code, AppRoute.Editor -> null
}

/**
 * 唯一 Activity。
 * W2（M0-03）起接入设计系统主题，并以「首页原型」承载验收（design/home.html → Compose）；
 * W3（M1-02 ~ M1-04）起首页开关 / 快捷预设驱动真实的悬浮准星前台服务；
 * W5（M2-02 / M3-02 / M3-04 / M3-07）起增加准星码页、编辑过渡页与小窗菜单直达；
 * W6（M5-07）起底部 5 Tab 接入路由：首页 / 准星库 / 训练 / 工具 / 我的（后四者当时为占位页）；
 * W7（M4-01 / M4-02 / M4-03 / M5-04 起步）起：
 * - 冷启动先进启动页（Splash，1.4s 或轻触跳过），按 `AppSettings.onboardingCompleted` 决定进首页或首启引导 3 屏；
 * - 引导第 3 屏「开启悬浮层」进权限与保活页（`permissionFromOnboarding = true`），授权返回后自动开启默认准星并回首页；
 * - 「跳过 / 稍后再说 / 完成 / 开启成功」都会把 `onboardingCompleted` 置为 true（清除数据后回到初始引导，AC-12）；
 * - 「我的」Tab 为正式页（离线玩家卡、Pro 横幅、权限与保活自检入口、准星码入口）；
 * - 埋点 `app_open`（冷 / 暖启动、是否首次打开、版本号；`Analytics` 仅内存 + 日志，D8 未拍板）；
 * - 系统返回键：引导页内回到上一屏；权限页回到引导第 3 屏或「我的」；其余非首页页面回首页。
 * 路由在配置变更（旋转等）时保存恢复。
 */
class MainActivity : ComponentActivity() {

    private val route = MutableStateFlow(AppRoute.Home)
    private var coldOpenRecorded = false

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
        } else {
            // 冷启动：小窗菜单 / 通知栏的直达路由优先，否则先进启动页（M4-01）
            route.value = routeFromIntent(intent) ?: AppRoute.Splash
            recordAppOpen(container, cold = true)
        }
        setContent {
            AppTheme {
                val current by route.collectAsState()
                val scope = rememberCoroutineScope()
                var onboardingStep by rememberSaveable { mutableIntStateOf(0) }
                var permissionFromOnboarding by rememberSaveable { mutableStateOf(false) }
                // 准星码页的返回目标：从首页进入回首页，从「我的」进入回「我的」
                var codeBackTo by rememberSaveable { mutableStateOf(AppRoute.Home.name) }
                val onSelectTab: (ScTab) -> Unit = { tab -> route.value = tab.toRoute() }
                val markOnboardingCompleted: () -> Unit = {
                    scope.launch {
                        container.stateRepository.updateSettings { it.copy(onboardingCompleted = true) }
                    }
                }

                // 系统返回键：其余页面回首页（引导页 / 权限页各自处理，启动页交还系统；准星码页回到进入它的页面）
                BackHandler(
                    enabled = current != AppRoute.Home &&
                        current != AppRoute.Splash &&
                        current != AppRoute.Onboarding &&
                        current != AppRoute.Permission,
                ) {
                    route.value = if (current == AppRoute.Code && codeBackTo == AppRoute.Profile.name) {
                        AppRoute.Profile
                    } else {
                        AppRoute.Home
                    }
                }
                BackHandler(enabled = current == AppRoute.Onboarding && onboardingStep > 0) {
                    onboardingStep -= 1
                }

                when (current) {
                    AppRoute.Splash -> SplashRoute(
                        container = container,
                        onDecided = { completed ->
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
                            route.value = AppRoute.Code
                        },
                        onOpenEditor = { route.value = AppRoute.Editor },
                        onSelectTab = onSelectTab,
                    )
                    AppRoute.Profile -> ProfileRoute(
                        container = container,
                        onOpenPermission = {
                            permissionFromOnboarding = false
                            route.value = AppRoute.Permission
                        },
                        onOpenCode = {
                            codeBackTo = AppRoute.Profile.name
                            route.value = AppRoute.Code
                        },
                        onSelectTab = onSelectTab,
                    )
                    AppRoute.Code -> CodeExportRoute(
                        container = container,
                        onBack = {
                            route.value = if (codeBackTo == AppRoute.Profile.name) AppRoute.Profile else AppRoute.Home
                        },
                    )
                    AppRoute.Editor -> EditorStubScreen(
                        container = container,
                        onBack = { route.value = AppRoute.Home },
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
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // singleTop + CLEAR_TOP：悬浮小窗菜单 / 通知栏「编辑当前准星」「打开 App」复用现有实例并切换路由
        route.value = routeFromIntent(intent) ?: AppRoute.Home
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

    @Suppress("DEPRECATION")
    private fun appVersionName(): String =
        runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "unknown"

    private companion object {
        const val KEY_ROUTE = "sightcraft.route"
    }
}

/** 应用主题入口：当前原型恒为深色（PRD 7.3 深色为默认）；`ThemeMode` 接线在 M5 设置页落地。 */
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
