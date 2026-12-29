package com.sightcraft.app.home

import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.model.label
import com.sightcraft.core.overlay.OverlayContent

/**
 * 首页当前准星 / 快捷预设的展示模型（W5 / M3-02 起由数据层 `PresetRepository` + [BuiltinTemplates] 驱动）。
 *
 * @property id 预设 id（与 `OverlayState.activePresetId` 一致）
 * @property description Hero 卡片副标题
 */
data class HomePreset(
    val id: String,
    val name: String,
    val description: String,
    val shape: ReticleShape,
    val params: ReticleParams,
) {
    val content: OverlayContent get() = OverlayContent(shape, params)
}

/**
 * 首装 3 套推荐（PRD 附录 15.1）的展示模型。
 * 数据层首装写入（`PresetSeeder`）完成前作为占位；写入后 id 与参数一致，由 `PresetRepository` 接管。
 */
val RecommendedHomePresets: List<HomePreset> = BuiltinTemplates.recommended.map { template ->
    HomePreset(
        id = template.id,
        name = template.name,
        description = template.description,
        shape = template.shape,
        params = template.params,
    )
}

/** 自定义预设 → 首页展示模型：副标题优先取内置模板说明（按 id / 同名），否则标为自定义预设。 */
fun Preset.toHomePreset(): HomePreset {
    val template = BuiltinTemplates.find(id) ?: BuiltinTemplates.findByName(name)
    return HomePreset(
        id = id,
        name = name,
        description = template?.description ?: "${shape.label} · 自定义预设",
        shape = shape,
        params = params,
    )
}
