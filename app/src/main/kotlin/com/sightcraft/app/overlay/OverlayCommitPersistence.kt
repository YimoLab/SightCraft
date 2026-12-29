package com.sightcraft.app.overlay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.sightcraft.core.data.StateRepository
import com.sightcraft.core.overlay.OverlayStatus

/**
 * 悬浮层提交落盘（M1-05 / M2-01，首页与 debug 验证面板共用）：
 * 服务在位置调整松手 / 归中（`offsetCommitSeq`）与小窗松手吸边（`ballCommitSeq`）时推进提交序号，
 * 这里观察到变化后把量化后的偏移 / 小窗位置比例写回 `OverlayState`（DataStore）。
 * 服务停止时序号归零，同步清零本地记录，避免下次启动重复写入或漏写。
 */
@Composable
fun PersistOverlayCommits(repository: StateRepository, status: OverlayStatus) {
    var lastOffsetCommit by remember { mutableIntStateOf(0) }
    var lastBallCommit by remember { mutableIntStateOf(0) }
    LaunchedEffect(status.running) {
        if (!status.running) {
            lastOffsetCommit = 0
            lastBallCommit = 0
        }
    }
    LaunchedEffect(status.running, status.offsetCommitSeq, status.ballCommitSeq) {
        if (!status.running) return@LaunchedEffect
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
