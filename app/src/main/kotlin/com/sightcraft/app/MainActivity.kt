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
import androidx.compose.ui.tooling.preview.Preview
import com.sightcraft.app.code.CodeExportRoute
import com.sightcraft.app.editor.EditorStubScreen
import com.sightcraft.app.home.ComingSoonPages
import com.sightcraft.app.home.ComingSoonScreen
import com.sightcraft.app.home.HomeContent
import com.sightcraft.app.home.HomeRoute
import com.sightcraft.app.home.HomeUiState
import com.sightcraft.core.designsystem.component.ScTab
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.overlay.OverlayService
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 应用内路由（W5 起手工导航；W6 / M5-07 起接入底部 5 Tab 占位）：
 * Home / Presets / Training / Tools / Profile 为底部 5 Tab 对应页（训练 / 工具按 D7 为「即将上线」占位，
 * 准星库 / 我的在 W7–W8 交付前同样占位），Code 为准星码页，Editor 为编辑当前准星过渡页。
 */
enum class AppRoute { Home, Presets, Training, Tools, Profile, Code, Editor }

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
    AppRoute.Code, AppRoute.Editor -> null
}

/**
 * 唯一 Activity。
 * W2（M0-03）起接入设计系统主题，并以「首页原型」承载验收（design/home.html → Compose）；
 * W3（M1-02 ~ M1-04）起首页开关 / 快捷预设驱动真实的悬浮准星前台服务；
 * W5（M2-02 / M3-02 / M3-04 / M3-07）起增加准星码页、编辑过渡页与小窗菜单直达；
 * W6（M5-07）起底部 5 Tab 接入路由：首页 / 准星库 / 训练 / 工具 / 我的（后四者当前为占位页），
 * 系统返回键从任意 Tab / 准星码 / 编辑页回到首页；路由在配置变更（旋转等）时保存恢复。
 * 准星码页（首页右上角二维码按钮进入）：导出票券 / 二维码 / 复制 / 分享卡片 + 导入（W6 M3-05）。
 * 正式首页 / 准星库 / 我的 / 编辑器在 M5-01 ~ M5-04 落地。
 */
class MainActivity : ComponentActivity() {

    private val route = MutableStateFlow(AppRoute.Home)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 页面恒为深色底：强制状态栏 / 导航栏使用浅色图标
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (savedInstanceState != null) {
            // 配置变更恢复：保持当前 Tab / 页面，而不是重置回首页
            route.value = savedInstanceState.getString(KEY_ROUTE)
                ?.let { name -> AppRoute.entries.firstOrNull { it.name == name } }
                ?: AppRoute.Home
        } else {
            route.value = routeFromIntent(intent) ?: AppRoute.Home
        }
        val container = (application as SightCraftApplication).container
        setContent {
            AppTheme {
                val current by route.collectAsState()
                BackHandler(enabled = current != AppRoute.Home) {
                    route.value = AppRoute.Home
                }
                val onSelectTab: (ScTab) -> Unit = { tab -> route.value = tab.toRoute() }
                when (current) {
                    AppRoute.Home -> HomeRoute(
                        container = container,
                        onOpenCode = { route.value = AppRoute.Code },
                        onOpenEditor = { route.value = AppRoute.Editor },
                        onSelectTab = onSelectTab,
                    )
                    AppRoute.Code -> CodeExportRoute(
                        container = container,
                        onBack = { route.value = AppRoute.Home },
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
    }

    private fun routeFromIntent(intent: Intent?): AppRoute? {
        val open = intent?.getStringExtra(OverlayService.EXTRA_OPEN_ROUTE)
        return when (open) {
            OverlayService.ROUTE_EDITOR -> AppRoute.Editor
            null -> null
            else -> AppRoute.Home
        }
    }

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
