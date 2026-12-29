package com.sightcraft.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.sightcraft.core.model.AppSettings
import com.sightcraft.core.model.OverlayState
import com.sightcraft.core.model.PresetDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import java.io.File
import java.io.IOException

/**
 * 本地状态仓库（M0-04）：包装 DataStore<PersistedState>，向上层提供：
 * - [state]：当前持久化状态流（首次订阅触发磁盘读取）；
 * - [storageNotice]：读取失败回退默认值后的一次性提示事件；
 * - [update] / [updateOverlay] / [updateSettings]：串行、原子的读改写；
 * - [acknowledgeStorageNotice]：提示已被 UI 消费。
 *
 * 预设的业务规则（CRUD、上限、排序）由 M3-01 在 [update] 之上实现。
 * 进程内同一文件只允许一个 DataStore 实例：请通过 [create] 获取，并由应用级容器（:app 的 AppContainer）单例持有。
 */
class StateRepository internal constructor(
    private val dataStore: DataStore<PersistedState>,
    private val notices: MutableStateFlow<StorageNotice?>,
) {

    /** 持久化状态流。兜底 IO 异常：回退默认值并发出提示（损坏的解析异常已由 DataStore 损坏处理器接管）。 */
    val state: Flow<PersistedState> = dataStore.data.catch { throwable ->
        if (throwable is IOException) {
            notices.value = StorageNotice.FallbackToDefaults(throwable)
            emit(PersistedState())
        } else {
            throw throwable
        }
    }

    /** 需要展示给用户的一次性提示；消费后调用 [acknowledgeStorageNotice]。 */
    val storageNotice: StateFlow<StorageNotice?> = notices.asStateFlow()

    fun acknowledgeStorageNotice() {
        notices.value = null
    }

    suspend fun update(transform: (PersistedState) -> PersistedState): PersistedState =
        dataStore.updateData { current -> transform(current) }

    suspend fun updateOverlay(transform: (OverlayState) -> OverlayState): PersistedState =
        update { it.copy(overlay = transform(it.overlay)) }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings): PersistedState =
        update { it.copy(settings = transform(it.settings)) }

    /** 读改写草稿（M3-06）；transform 返回 null 表示清除草稿。 */
    suspend fun updateDraft(transform: (PresetDraft?) -> PresetDraft?): PersistedState =
        update { it.copy(draft = transform(it.draft)) }

    suspend fun clearDraft(): PersistedState = update { it.copy(draft = null) }

    companion object {
        const val STATE_FILE_NAME = "sightcraft_state.json"

        /** 生产入口：文件位于 `Context.dataStoreFile`（应用私有目录 files/datastore）。 */
        fun create(context: Context): StateRepository {
            val appContext = context.applicationContext
            return create(produceFile = { appContext.dataStoreFile(STATE_FILE_NAME) })
        }

        /** 可注入文件与协程作用域的入口（单测与后续多进程/迁移使用）。 */
        fun create(
            produceFile: () -> File,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ): StateRepository {
            val notices = MutableStateFlow<StorageNotice?>(null)
            val dataStore = DataStoreFactory.create(
                serializer = SightCraftStateSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { cause ->
                    // 文件损坏：记录提示后以默认状态替换损坏文件，不崩溃（PRD 6.5）
                    notices.value = StorageNotice.FallbackToDefaults(cause)
                    PersistedState()
                },
                scope = scope,
                produceFile = produceFile,
            )
            return StateRepository(dataStore, notices)
        }
    }
}
