package com.sightcraft.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.sightcraft.app.home.HomeContent
import com.sightcraft.app.home.HomeRoute
import com.sightcraft.app.home.HomeUiState
import com.sightcraft.core.designsystem.theme.SightCraftTheme

/**
 * 唯一 Activity。
 * W2（M0-03）起接入设计系统主题，并以「首页原型」承载验收（design/home.html → Compose）；
 * W3（M1-02 ~ M1-04）起首页开关 / 快捷预设驱动真实的悬浮准星前台服务；
 * 正式首页 / 5 Tab 导航在 M5-01 / M5-07 落地。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 页面恒为深色底：强制状态栏 / 导航栏使用浅色图标
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val container = (application as SightCraftApplication).container
        setContent {
            AppTheme {
                HomeRoute(container = container)
            }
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
