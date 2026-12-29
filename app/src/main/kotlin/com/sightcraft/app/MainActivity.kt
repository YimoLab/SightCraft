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
import com.sightcraft.app.home.HomeContent
import com.sightcraft.app.home.HomeRoute
import com.sightcraft.app.home.HomeUiState
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.overlay.OverlayService
import kotlinx.coroutines.flow.MutableStateFlow

/** 应用内路由（W5 起手工导航：首页 / 准星码 / 编辑当前准星；完整 5 Tab 导航在 M5-07 落地）。 */
enum class AppRoute { Home, Code, Editor }

/**
 * 唯一 Activity。
 * W2（M0-03）起接入设计系统主题，并以「首页原型」承载验收（design/home.html → Compose）；
 * W3（M1-02 ~ M1-04）起首页开关 / 快捷预设驱动真实的悬浮准星前台服务；
 * W5（M2-02 / M3-02 / M3-04 / M3-07）起增加：
 * - 准星码页（首页右上角二维码按钮进入）：导出票券 / 二维码 / 复制 / 分享卡片；
 * - 编辑当前准星过渡页（首页 Hero「编辑」或小窗菜单「编辑当前准星」进入，支持位置调整 / 归中）；
 * - 悬浮小窗菜单「打开 App」「编辑当前准星」经 [OverlayService.EXTRA_OPEN_ROUTE] 直达对应页面。
 * 正式首页 / 5 Tab 导航在 M5-01 / M5-07 落地。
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
        if (savedInstanceState == null) {
            route.value = routeFromIntent(intent) ?: AppRoute.Home
        }
        val container = (application as SightCraftApplication).container
        setContent {
            AppTheme {
                val current by route.collectAsState()
                BackHandler(enabled = current != AppRoute.Home) {
                    route.value = AppRoute.Home
                }
                when (current) {
                    AppRoute.Home -> HomeRoute(
                        container = container,
                        onOpenCode = { route.value = AppRoute.Code },
                        onOpenEditor = { route.value = AppRoute.Editor },
                    )
                    AppRoute.Code -> CodeExportRoute(
                        container = container,
                        onBack = { route.value = AppRoute.Home },
                    )
                    AppRoute.Editor -> EditorStubScreen(
                        container = container,
                        onBack = { route.value = AppRoute.Home },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // singleTop + CLEAR_TOP：悬浮小窗菜单「编辑当前准星」/「打开 App」复用现有实例并切换路由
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
