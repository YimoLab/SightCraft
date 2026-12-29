package com.sightcraft.core.model

import kotlinx.serialization.Serializable

/**
 * 应用设置（PRD 8.3）。
 *
 * @property themeMode 外观模式，默认 [ThemeMode.DARK]（设计稿为深色默认）
 * @property hapticsEnabled 操作振动反馈，默认开（FR-02-07）
 * @property doubleTapSwitch 双击悬浮小窗在最近两套预设间切换，默认开（FR-02-04）
 * @property analyticsOptIn 匿名统计开关，默认关：D8 建议「MVP 仅本地事件计数、不申请网络权限」（W3 前拍板）
 * @property notificationEnabled 常驻通知开关，默认开（FR-02-05）
 */
@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val hapticsEnabled: Boolean = true,
    val doubleTapSwitch: Boolean = true,
    val analyticsOptIn: Boolean = false,
    val notificationEnabled: Boolean = true,
)
