package com.sightcraft.app

import android.app.Application

class SightCraftApplication : Application() {

    /** 应用级依赖容器（手动 DI：单人项目不引入 Hilt，构建更简单、可预测）。 */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
