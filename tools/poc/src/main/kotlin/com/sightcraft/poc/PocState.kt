package com.sightcraft.poc

import kotlinx.coroutines.flow.MutableStateFlow

/** 服务 ↔ 页面的进程内状态镜像（PoC 用，进程被杀即清空）。 */
object PocState {
    val serviceRunning = MutableStateFlow(false)
    val overlayVisible = MutableStateFlow(false)

    /** 准星窗口矩形 [x, y, width, height]（px，TOP|START 坐标系）。 */
    val overlayRect = MutableStateFlow(listOf(0, 0, 0, 0))

    /** 当前屏幕尺寸（px）。 */
    val screenSize = MutableStateFlow(listOf(0, 0))
}
