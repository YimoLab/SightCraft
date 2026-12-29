package com.sightcraft.core.data

/** 本地存储需要提示给用户的一次性事件（PRD 6.5：读取失败时回退默认配置并提示，不让应用崩溃）。 */
sealed interface StorageNotice {
    /**
     * 本地数据无法读取/解析，已用默认配置继续运行。
     * UI 层读取 [StateRepository.storageNotice] 弹出提示，并调用 [StateRepository.acknowledgeStorageNotice] 确认。
     */
    data class FallbackToDefaults(val cause: Throwable? = null) : StorageNotice
}
