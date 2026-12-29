package com.sightcraft.core.data

import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.Preset

/**
 * 内置模板首装写入（M3-02，FR-03-01；PRD 附录 15.1）。
 *
 * 在 [StateRepository] 之上做一次原子读改写，幂等：
 * - 仅当 `PersistedState.seedVersion < BuiltinTemplates.SEED_VERSION` 时执行，随后把版本号置为当前目录版本，
 *   用户之后删除 / 修改推荐预设不会在下次启动被重新写回；后续模板包扩展只需提升目录版本并追加新条目；
 * - 写入首装 3 套推荐（`recommend-*`，`isBuiltin = false`，可编辑、占用免费 3 套自定义名额）与
 *   12 套官方模板（`builtin-*`，`isBuiltin = true`，只读、不计入上限）；已存在的同 id 条目不重复写入（不覆盖用户数据）；
 * - `activePresetId` 为空时默认指向「红点圈」(`recommend-dot-ring`)，已有选择保持不变。
 *
 * 由 `:app` 在应用启动时调用（[AppContainer] / `SightCraftApplication`）；重复调用安全。
 */
class PresetSeeder(
    private val state: StateRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /** 执行首装写入；返回 true 表示本次确实写入了模板。 */
    suspend fun seedIfNeeded(): Boolean {
        var seeded = false
        state.update { current ->
            if (current.seedVersion >= BuiltinTemplates.SEED_VERSION) {
                seeded = false
                return@update current
            }
            val existingIds = current.presets.mapTo(HashSet()) { it.id }
            val now = clock()
            var nextSortOrder = (current.presets.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val recommendations = BuiltinTemplates.recommended.mapNotNull { template ->
                if (template.id in existingIds) return@mapNotNull null
                Preset(
                    id = template.id,
                    name = template.name,
                    shape = template.shape,
                    params = template.params,
                    isBuiltin = false,
                    createdAt = now,
                    updatedAt = now,
                    sortOrder = nextSortOrder++,
                )
            }
            val official = BuiltinTemplates.official.mapNotNull { template ->
                if (template.id in existingIds) return@mapNotNull null
                Preset(
                    id = template.id,
                    name = template.name,
                    shape = template.shape,
                    params = template.params,
                    isBuiltin = true,
                    createdAt = now,
                    updatedAt = now,
                    sortOrder = nextSortOrder++,
                )
            }
            val activePresetId = current.overlay.activePresetId ?: BuiltinTemplates.defaultRecommendedId
            seeded = true
            current.copy(
                seedVersion = BuiltinTemplates.SEED_VERSION,
                presets = current.presets + recommendations + official,
                overlay = current.overlay.copy(activePresetId = activePresetId),
            )
        }
        return seeded
    }
}
