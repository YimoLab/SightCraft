package com.sightcraft.app

import android.content.Context
import com.sightcraft.app.presets.PresetActions
import com.sightcraft.core.data.DraftRepository
import com.sightcraft.core.data.PresetRepository
import com.sightcraft.core.data.StateRepository
import com.sightcraft.core.overlay.OverlayController

/**
 * 应用级单例容器（M0-04 起）。
 * 进程内同一 DataStore 文件只允许一个实例，[stateRepository] 必须此处唯一持有；
 * [presetRepository] / [draftRepository] 与它共用同一个 DataStore；
 * [overlayController] 是悬浮准星服务（同进程）的唯一入口。
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val stateRepository: StateRepository = StateRepository.create(appContext)

    val presetRepository: PresetRepository = PresetRepository(stateRepository)

    val draftRepository: DraftRepository = DraftRepository(stateRepository)

    val overlayController: OverlayController = OverlayController(appContext)

    val presetActions: PresetActions = PresetActions(stateRepository, overlayController)
}
