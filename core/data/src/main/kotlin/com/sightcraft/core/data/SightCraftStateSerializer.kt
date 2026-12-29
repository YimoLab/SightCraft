package com.sightcraft.core.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

/**
 * [PersistedState] 的 DataStore 序列化器（kotlinx.serialization JSON，UTF-8）。
 * - 写出：`encodeDefaults = true`，默认值显式落盘，便于迁移与排查；
 * - 读入：`ignoreUnknownKeys = true`，旧版本 App 读到新版本写入的未知字段不崩溃（FR-03-07 同口径）；
 * - 损坏：任何解析失败统一抛 [CorruptionException]，由 DataStore 的损坏处理器替换为默认值并记录提示。
 */
object SightCraftStateSerializer : Serializer<PersistedState> {

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    override val defaultValue: PersistedState = PersistedState()

    override suspend fun readFrom(input: InputStream): PersistedState {
        val text = input.readBytes().decodeToString()
        return try {
            json.decodeFromString(PersistedState.serializer(), text)
        } catch (e: SerializationException) {
            throw CorruptionException("本地数据无法解析为 PersistedState", e)
        } catch (e: IllegalArgumentException) {
            throw CorruptionException("本地数据无法解析为 PersistedState", e)
        }
    }

    override suspend fun writeTo(t: PersistedState, output: OutputStream) {
        output.write(json.encodeToString(PersistedState.serializer(), t).encodeToByteArray())
    }
}
