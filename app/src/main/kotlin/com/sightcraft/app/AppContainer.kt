package com.sightcraft.app

import android.content.Context
import com.sightcraft.core.data.StateRepository

/**
 * 应用级单例容器（M0-04 起）。
 * 进程内同一 DataStore 文件只允许一个实例，[stateRepository] 必须此处唯一持有。
 */
class AppContainer(context: Context) {

    val stateRepository: StateRepository = StateRepository.create(context)
}
