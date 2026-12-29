package com.sightcraft.app

import android.content.Context
import com.sightcraft.app.overlay.launchOverlayCommitPersistence
import com.sightcraft.app.overlay.toOverlayContent
import com.sightcraft.app.presets.PresetActions
import com.sightcraft.core.data.DraftRepository
import com.sightcraft.core.data.PresetRepository
import com.sightcraft.core.data.PresetSeeder
import com.sightcraft.core.data.StateRepository
import com.sightcraft.core.overlay.OverlayController
import com.sightcraft.core.overlay.OverlayMenuEvent
import com.sightcraft.core.overlay.OverlayPreset
import com.sightcraft.core.overlay.OverlayPresetFeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 应用级单例容器（M0-04 起）。
 * 进程内同一 DataStore 文件只允许一个实例，[stateRepository] 必须此处唯一持有；
 * [presetRepository] / [draftRepository] / [presetSeeder] 与它共用同一个 DataStore；
 * [overlayController] 是悬浮准星服务（同进程）的唯一入口。
 *
 * [appScope] 持有进程级后台任务（W5 起）：
 * 1. 首装内置模板写入（M3-02，[PresetSeeder]）；
 * 2. 小窗菜单「我的预设」列表与当前预设 → 推送给运行中的悬浮服务（M2-02）；
 * 3. 小窗菜单动作事件 → 写回 DataStore（`OverlayState.enabled / activePresetId / ballVisible`，M2-02）；
 * 4. 位置调整 / 小窗拖动提交 → 写回 `OverlayState.offsetXRatio / offsetYRatio / ballX / ballY`（M1-05 / M2-01，W5 起改为进程级，不再只在首页组合期生效）；
 * 5. 冷启动 `enabled` 对账（W3 首页逻辑，W5 起进程级，直接进入准星码 / 编辑页等非首页入口时同样生效）；
 * 6. 预设资料（我的预设 + 当前生效预设名）→ 推送给运行中的悬浮服务（M2-02 菜单 / M2-03 通知栏共用，`OverlayPresetFeed`）；
 * 7. 操作反馈振动开关（`AppSettings.hapticsEnabled`，M2-04）→ 推送给运行中的悬浮服务。
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val stateRepository: StateRepository = StateRepository.create(appContext)

    val presetRepository: PresetRepository = PresetRepository(stateRepository)

    val draftRepository: DraftRepository = DraftRepository(stateRepository)

    val presetSeeder: PresetSeeder = PresetSeeder(stateRepository)

    val overlayController: OverlayController = OverlayController(appContext)

    val presetActions: PresetActions = PresetActions(stateRepository, overlayController)

    init {
        // M1-05 / M2-01：位置调整与小窗拖动提交落盘（进程级，任意页面与后台均生效）
        appScope.launchOverlayCommitPersistence(stateRepository, overlayController)
        // 冷启动 enabled 对账（W3 首页逻辑，W5 起进程级，任意入口页均生效）：
        // 服务与 App 同进程，进程重启时服务必未运行（START_STICKY 无内容重建会自停），
        // 把上次残留的 enabled=true 归位，避免持久化状态与真实开关不一致（异常退出的「一键恢复」在 M4-04 落地）。
        appScope.launch {
            runCatching {
                val current = stateRepository.state.first()
                if (current.overlay.enabled && !overlayController.status.value.running) {
                    stateRepository.updateOverlay { it.copy(enabled = false) }
                }
            }
        }
        // M3-02：首装写入 3 套推荐（我的预设）+ 12 套官方模板；幂等，仅 seedVersion 落后时写一次
        appScope.launch {
            runCatching { presetSeeder.seedIfNeeded() }
        }
        // M2-02 / M2-03：小窗菜单可切换的预设（我的预设，不含只读官方模板）、当前选中项与当前预设名（含官方模板）；
        // 同时监听服务 running 从 false → true（服务每次重建后都需要重新推送一次，服务自身不持有预设表）
        appScope.launch {
            combine(
                presetRepository.presets,
                stateRepository.state,
                overlayController.status.map { it.running }.distinctUntilChanged(),
            ) { presets, state, running ->
                val active = presets.firstOrNull { it.id == state.overlay.activePresetId }
                MenuFeed(
                    feed = OverlayPresetFeed(
                        presets = presets
                            .filter { !it.isBuiltin }
                            .take(MAX_MENU_PRESETS)
                            .map { OverlayPreset(id = it.id, name = it.name, content = it.toOverlayContent()) },
                        activePresetId = state.overlay.activePresetId,
                        activePresetName = active?.name,
                    ),
                    running = running,
                )
            }.collect { feed ->
                if (feed.running) overlayController.setPresetFeed(feed.feed)
            }
        }
        // M2-04：操作反馈振动开关（设置可关）推送给运行中的悬浮服务；服务每次重建后同样重新推送
        appScope.launch {
            combine(
                stateRepository.state.map { it.settings.hapticsEnabled }.distinctUntilChanged(),
                overlayController.status.map { it.running }.distinctUntilChanged(),
            ) { enabled, running -> enabled to running }.collect { (enabled, running) ->
                if (running) overlayController.setHapticsEnabled(enabled)
            }
        }
        // M2-02：小窗菜单动作结果落盘（服务已即时生效，这里只负责持久化，重启后保持一致）
        appScope.launch {
            overlayController.menuEvents.collect { event ->
                when (event) {
                    is OverlayMenuEvent.ReticleVisibilityChanged ->
                        stateRepository.updateOverlay { it.copy(enabled = event.visible) }
                    is OverlayMenuEvent.PresetSelected ->
                        stateRepository.updateOverlay { it.copy(activePresetId = event.presetId) }
                    OverlayMenuEvent.BallHidden ->
                        stateRepository.updateOverlay { it.copy(ballVisible = false) }
                    OverlayMenuEvent.StopRequested ->
                        stateRepository.updateOverlay { it.copy(enabled = false) }
                }
            }
        }
    }

    private data class MenuFeed(
        val feed: OverlayPresetFeed,
        val running: Boolean,
    )

    private companion object {
        /** 菜单横向列表最多展示的预设数（免费版自定义上限 3，预留 1 格给 V1 更多入口）。 */
        const val MAX_MENU_PRESETS = 4
    }
}
