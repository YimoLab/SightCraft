package com.sightcraft.app.overlay

import com.sightcraft.core.data.StateRepository
import com.sightcraft.core.overlay.OverlayController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * 悬浮层提交落盘（M1-05 / M2-01；W5 起由 [com.sightcraft.app.AppContainer] 在进程级启动）：
 * 服务在位置调整松手 / 归中（`offsetCommitSeq`）与小窗松手吸边（`ballCommitSeq`）时推进提交序号，
 * 这里观察到变化后把量化后的偏移 / 小窗位置比例写回 `OverlayState`（DataStore）。
 * 服务停止时序号归零，同步清零本地记录，避免下次启动重复写入或漏写。
 *
 * 进程级而非页面级：位置调整 / 小窗拖动可以发生在任意页面（首页 / 准星码 / 编辑过渡页）或 App 处于后台时，
 * 不依赖某个 Composable 仍在组合中。
 */
fun CoroutineScope.launchOverlayCommitPersistence(repository: StateRepository, controller: OverlayController) {
    launch {
        var lastOffsetCommit = 0
        var lastBallCommit = 0
        controller.status.collect { status ->
            if (!status.running) {
                lastOffsetCommit = 0
                lastBallCommit = 0
                return@collect
            }
            if (status.offsetCommitSeq != lastOffsetCommit) {
                lastOffsetCommit = status.offsetCommitSeq
                val x = status.offsetXRatio
                val y = status.offsetYRatio
                repository.updateOverlay { it.copy(offsetXRatio = x, offsetYRatio = y) }
            }
            if (status.ballCommitSeq != lastBallCommit) {
                lastBallCommit = status.ballCommitSeq
                val x = status.ballXRatio
                val y = status.ballYRatio
                repository.updateOverlay { it.copy(ballX = x, ballY = y) }
            }
        }
    }
}
