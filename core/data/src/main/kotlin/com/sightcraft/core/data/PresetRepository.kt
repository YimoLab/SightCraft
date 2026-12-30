package com.sightcraft.core.data

import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleLimits
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.UUID

/** 预设仓库的业务错误（FR-03-02 / M3-01）；[message] 为面向用户的中文提示。 */
enum class PresetError(val message: String) {
    INVALID_NAME("名称需为 1–16 个字符"),
    INVALID_PARAMS("准星参数超出允许范围"),
    LIMIT_REACHED("免费版最多保存 ${ReticleLimits.MAX_FREE_PRESETS} 套自定义预设，升级 Pro 不限"),
    NOT_FOUND("预设不存在或已被删除"),
    BUILTIN_IMMUTABLE("官方模板不可修改或删除"),
    INVALID_ORDER("排序列表必须恰好包含全部预设且不重复"),
}

/** 预设仓库操作结果：成功携带结果值，失败携带 [PresetError]。 */
sealed interface PresetResult<out T> {
    data class Success<T>(val value: T) : PresetResult<T>
    data class Failure(val error: PresetError) : PresetResult<Nothing>
}

/**
 * 预设仓库（M3-01，PRD 5.3 FR-03-02 / FR-03-03，8.3）。
 *
 * 在 [StateRepository] 的原子读改写之上实现业务规则：
 * - 自定义预设（`isBuiltin = false`）免费上限 [ReticleLimits.MAX_FREE_PRESETS] 套；官方模板不计入（但复制官方模板得到的是自定义预设，计入上限）；
 * - 名称去首尾空白后 1–16 个字符（按 code point 计数，不拆代理对）；参数须落在 [ReticleLimits.isWithinRange] 范围内；
 * - 内置模板只读（不可编辑 / 重命名 / 删除）；可复制、可应用、可参与排序；
 * - 删除被 `OverlayState.activePresetId` 引用的预设时自动清空当前预设；若草稿正对应被删预设则一并清除草稿；
 * - 列表展示顺序 = `sortOrder` 升序（`createdAt`、`id` 兜底保证确定）；[reorder] 接受全部预设 id 的一个排列并重排 `sortOrder`；
 *   [reorderCustom] 只重排自定义预设（「我的预设」排序），官方模板不参与。
 *
 * 持久化副作用（应用预设到悬浮准星、服务启停）由上层 PresetActions / UI 负责，本仓库只写数据。
 */
class PresetRepository(
    private val state: StateRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {

    /** 全部预设（内置模板 + 自定义），按展示顺序排列。 */
    val presets: Flow<List<Preset>> = state.state
        .map { sorted(it.presets) }
        .distinctUntilChanged()

    /** 新建自定义预设（FR-03-02 保存）。 */
    suspend fun create(name: String, shape: ReticleShape, params: ReticleParams): PresetResult<Preset> {
        val validName = validName(name) ?: return PresetResult.Failure(PresetError.INVALID_NAME)
        if (!ReticleLimits.isWithinRange(params)) return PresetResult.Failure(PresetError.INVALID_PARAMS)
        var result: PresetResult<Preset> = PresetResult.Failure(PresetError.NOT_FOUND)
        state.update { current ->
            if (customCount(current.presets) >= ReticleLimits.MAX_FREE_PRESETS) {
                result = PresetResult.Failure(PresetError.LIMIT_REACHED)
                current
            } else {
                val now = clock()
                val preset = Preset(
                    id = newId(),
                    name = validName,
                    shape = shape,
                    params = params,
                    isBuiltin = false,
                    createdAt = now,
                    updatedAt = now,
                    sortOrder = nextSortOrder(current.presets),
                )
                result = PresetResult.Success(preset)
                current.copy(presets = current.presets + preset)
            }
        }
        return result
    }

    /** 保存对自定义预设的编辑（名称 / 形状 / 参数）；`createdAt` 与排序不变，刷新 `updatedAt`。 */
    suspend fun update(id: String, name: String, shape: ReticleShape, params: ReticleParams): PresetResult<Preset> {
        val validName = validName(name) ?: return PresetResult.Failure(PresetError.INVALID_NAME)
        if (!ReticleLimits.isWithinRange(params)) return PresetResult.Failure(PresetError.INVALID_PARAMS)
        var result: PresetResult<Preset> = PresetResult.Failure(PresetError.NOT_FOUND)
        state.update { current ->
            val target = current.presets.firstOrNull { it.id == id }
            when {
                target == null -> {
                    result = PresetResult.Failure(PresetError.NOT_FOUND)
                    current
                }
                target.isBuiltin -> {
                    result = PresetResult.Failure(PresetError.BUILTIN_IMMUTABLE)
                    current
                }
                else -> {
                    val updated = target.copy(name = validName, shape = shape, params = params, updatedAt = clock())
                    result = PresetResult.Success(updated)
                    current.copy(presets = current.presets.map { if (it.id == id) updated else it })
                }
            }
        }
        return result
    }

    /** 重命名（≤16 字）。 */
    suspend fun rename(id: String, name: String): PresetResult<Preset> {
        val validName = validName(name) ?: return PresetResult.Failure(PresetError.INVALID_NAME)
        var result: PresetResult<Preset> = PresetResult.Failure(PresetError.NOT_FOUND)
        state.update { current ->
            val target = current.presets.firstOrNull { it.id == id }
            when {
                target == null -> {
                    result = PresetResult.Failure(PresetError.NOT_FOUND)
                    current
                }
                target.isBuiltin -> {
                    result = PresetResult.Failure(PresetError.BUILTIN_IMMUTABLE)
                    current
                }
                else -> {
                    val updated = target.copy(name = validName, updatedAt = clock())
                    result = PresetResult.Success(updated)
                    current.copy(presets = current.presets.map { if (it.id == id) updated else it })
                }
            }
        }
        return result
    }

    /**
     * 复制预设：得到一套新的自定义预设（重置 `isBuiltin = false`、`createdAt/updatedAt`、排在最后）。
     * 副本名称在原名后追加「 副本」，超长截断；重名时依次尝试「 2」「 3」…（均不超过 16 字）。
     * 计入免费 3 套上限。
     */
    suspend fun duplicate(id: String): PresetResult<Preset> {
        var result: PresetResult<Preset> = PresetResult.Failure(PresetError.NOT_FOUND)
        state.update { current ->
            val source = current.presets.firstOrNull { it.id == id }
            when {
                source == null -> {
                    result = PresetResult.Failure(PresetError.NOT_FOUND)
                    current
                }
                customCount(current.presets) >= ReticleLimits.MAX_FREE_PRESETS -> {
                    result = PresetResult.Failure(PresetError.LIMIT_REACHED)
                    current
                }
                else -> {
                    val now = clock()
                    val copy = source.copy(
                        id = newId(),
                        name = uniqueCopyName(source.name, current.presets.map { it.name }.toSet()),
                        isBuiltin = false,
                        createdAt = now,
                        updatedAt = now,
                        sortOrder = nextSortOrder(current.presets),
                    )
                    result = PresetResult.Success(copy)
                    current.copy(presets = current.presets + copy)
                }
            }
        }
        return result
    }

    /** 删除自定义预设（二级确认由 UI 负责）；同时清理当前预设引用与对应草稿。 */
    suspend fun delete(id: String): PresetResult<Unit> {
        var result: PresetResult<Unit> = PresetResult.Failure(PresetError.NOT_FOUND)
        state.update { current ->
            val target = current.presets.firstOrNull { it.id == id }
            when {
                target == null -> {
                    result = PresetResult.Failure(PresetError.NOT_FOUND)
                    current
                }
                target.isBuiltin -> {
                    result = PresetResult.Failure(PresetError.BUILTIN_IMMUTABLE)
                    current
                }
                else -> {
                    val overlay = if (current.overlay.activePresetId == id) {
                        current.overlay.copy(activePresetId = null)
                    } else {
                        current.overlay
                    }
                    val draft = if (current.draft?.presetId == id) null else current.draft
                    result = PresetResult.Success(Unit)
                    current.copy(
                        presets = current.presets.filterNot { it.id == id },
                        overlay = overlay,
                        draft = draft,
                    )
                }
            }
        }
        return result
    }

    /**
     * 重排全部预设（长按拖动排序，FR-03-02）：[orderedIds] 必须恰好是当前全部预设 id 的一个排列，
     * 否则返回 [PresetError.INVALID_ORDER] 且不做任何修改。
     */
    suspend fun reorder(orderedIds: List<String>): PresetResult<Unit> {
        var result: PresetResult<Unit> = PresetResult.Failure(PresetError.INVALID_ORDER)
        state.update { current ->
            val byId = current.presets.associateBy { it.id }
            val valid = orderedIds.size == current.presets.size &&
                orderedIds.distinct().size == orderedIds.size &&
                orderedIds.all { it in byId }
            if (!valid) {
                result = PresetResult.Failure(PresetError.INVALID_ORDER)
                current
            } else {
                val reordered = orderedIds.mapIndexed { index, presetId ->
                    byId.getValue(presetId).copy(sortOrder = index)
                }
                result = PresetResult.Success(Unit)
                current.copy(presets = reordered)
            }
        }
        return result
    }

    /**
     * 重排自定义预设（「我的预设」排序，FR-03-02，M5-02）：[orderedCustomIds] 必须恰好是当前全部自定义预设
     * （`isBuiltin = false`）id 的一个排列，官方模板不参与、数据不变；否则返回 [PresetError.INVALID_ORDER]。
     * 自定义预设的 `sortOrder` 按给定顺序重写为 0..n-1，官方模板保持原 `sortOrder`。
     */
    suspend fun reorderCustom(orderedCustomIds: List<String>): PresetResult<Unit> {
        var result: PresetResult<Unit> = PresetResult.Failure(PresetError.INVALID_ORDER)
        state.update { current ->
            val customById = current.presets.filter { !it.isBuiltin }.associateBy { it.id }
            val valid = orderedCustomIds.size == customById.size &&
                orderedCustomIds.distinct().size == orderedCustomIds.size &&
                orderedCustomIds.all { it in customById }
            if (!valid) {
                result = PresetResult.Failure(PresetError.INVALID_ORDER)
                current
            } else {
                val orderIndex = orderedCustomIds.withIndex().associate { (index, id) -> id to index }
                val updated = current.presets.map { preset ->
                    if (preset.isBuiltin) preset else preset.copy(sortOrder = orderIndex.getValue(preset.id))
                }
                result = PresetResult.Success(Unit)
                current.copy(presets = updated)
            }
        }
        return result
    }

    /** 设置当前生效预设（null = 清空）；id 不存在时返回 [PresetError.NOT_FOUND]。 */
    suspend fun setActive(id: String?): PresetResult<Unit> {
        var result: PresetResult<Unit> = PresetResult.Failure(PresetError.NOT_FOUND)
        state.update { current ->
            if (id != null && current.presets.none { it.id == id }) {
                result = PresetResult.Failure(PresetError.NOT_FOUND)
                current
            } else {
                result = PresetResult.Success(Unit)
                current.copy(overlay = current.overlay.copy(activePresetId = id))
            }
        }
        return result
    }

    private fun sorted(presets: List<Preset>): List<Preset> =
        presets.sortedWith(compareBy<Preset>({ it.sortOrder }, { it.createdAt }, { it.id }))

    private fun customCount(presets: List<Preset>): Int = presets.count { !it.isBuiltin }

    private fun nextSortOrder(presets: List<Preset>): Int = (presets.maxOfOrNull { it.sortOrder } ?: -1) + 1

    private fun validName(raw: String): String? {
        val trimmed = raw.trim()
        val count = trimmed.codePointCount(0, trimmed.length)
        return if (count in 1..ReticleLimits.NAME_MAX_LENGTH) trimmed else null
    }

    private fun uniqueCopyName(base: String, existing: Set<String>): String {
        val clean = base.trim().ifEmpty { "未命名" }
        val copySuffix = " 副本"
        val withCopy = clean.takeCodePoints(ReticleLimits.NAME_MAX_LENGTH - copySuffix.codePointCount(0, copySuffix.length))
            .trimEnd() + copySuffix
        if (withCopy !in existing) return withCopy
        for (n in 2..99) {
            val suffix = " $n"
            val candidate = clean.takeCodePoints(ReticleLimits.NAME_MAX_LENGTH - suffix.length)
                .trimEnd() + suffix
            if (candidate !in existing) return candidate
        }
        // 极端情况（同名 99 套）：截断原名后附加时间戳尾数，仍保证 ≤16 字
        val fallbackSuffix = " ${newId().takeLast(4)}"
        return clean.takeCodePoints(ReticleLimits.NAME_MAX_LENGTH - fallbackSuffix.length)
            .trimEnd() + fallbackSuffix
    }

    private fun String.takeCodePoints(max: Int): String {
        if (max <= 0) return ""
        val count = codePointCount(0, length)
        if (count <= max) return this
        return substring(0, offsetByCodePoints(0, max))
    }
}
