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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
 * 5. 预设资料（我的预设 + 当前生效预设名）→ 推送给运行中的悬浮服务（M2-02 菜单 / M2-03 通知栏共用，`OverlayPresetFeed`）；
 * 6. 操作反馈振动开关（`AppSettings.hapticsEnabled`，M2-04）与常驻通知快捷控制开关（`AppSettings.notificationEnabled`，M5-04）→ 推送给运行中的悬浮服务；
 * 7. 异常恢复提醒通知（M4-04，FR-05-05）：`OverlayState.enabled = true` 但服务未运行（异常停止）时，去抖后弹出
 *    「准星服务已停止 · 原因码 + 一键重启」通知；服务恢复运行 / 用户主动停止（`enabled = false`）后撤掉。
 *
 * 说明（W7 / M4-03）：W3–W6 在冷启动时把残留的 `OverlayState.enabled` 归位为 false 的对账逻辑已移除——
 * `enabled` 表达「用户希望准星开启」的意图，进程被系统清理 / 强制停止后重开时由首页横幅「准星服务已停止 · 一键恢复」提示恢复（PRD FR-05-02）。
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
        // M2-04 / M5-04：操作反馈振动与常驻通知快捷控制开关（设置页可关）推送给运行中的悬浮服务；服务每次重建后同样重新推送
        appScope.launch {
            combine(
                stateRepository.state.map { it.settings.hapticsEnabled to it.settings.notificationEnabled }
                    .distinctUntilChanged(),
                overlayController.status.map { it.running }.distinctUntilChanged(),
            ) { (hapticsEnabled, notificationEnabled), running ->
                Triple(hapticsEnabled, notificationEnabled, running)
            }.collect { (hapticsEnabled, notificationEnabled, running) ->
                if (running) {
                    overlayController.setHapticsEnabled(hapticsEnabled)
                    overlayController.setNotificationControlsEnabled(notificationEnabled)
                }
            }
        }
        // M4-04：异常恢复提醒通知（FR-05-05）。enabled = true 但服务未运行 = 异常停止（用户主动停止会把 enabled 置 false，
        // 系统崩溃自重启 / 正常启动时 running 会很快变为 true）→ 600ms 去抖，避免正常停止与进程自重启瞬间误报。
        appScope.launch {
            combine(
                stateRepository.state.map { it.overlay.enabled }.distinctUntilChanged(),
                overlayController.status.map { it.running }.distinctUntilChanged(),
            ) { enabled, running -> enabled to running }
                .collectLatest { (enabled, running) ->
                    if (running || !enabled) {
                        overlayController.cancelRecoveryNotification()
                    } else {
                        delay(RECOVERY_NOTIFY_DEBOUNCE_MS)
                        overlayController.showRecoveryNotification(overlayController.lastExit()?.reason)
                    }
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

        /** 异常停止后弹出恢复通知前的去抖时长（ms）：等待正常停止落盘 / 系统自重启把服务拉起。 */
        const val RECOVERY_NOTIFY_DEBOUNCE_MS = 600L
    }
}
