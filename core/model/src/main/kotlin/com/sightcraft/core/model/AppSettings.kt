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
 * @property ballSize 悬浮小窗尺寸档位，默认中 60dp（D10 / M2-01）
 * @property ballLocked 固定小窗位置（锁定后不可拖动，M2-01 / D10「固定小窗位置」）
 * @property onboardingCompleted 首启引导（启动页 → 3 屏价值引导 → 权限与保活页）是否已走完；默认 false（W7 / M4-01）；
 *   清除本地数据（DataStore 清空）后回到初始引导（AC-12）
 * @property ballCoachSeen 悬浮小窗首次使用引导浮层（「拖动悬浮小窗可移动，点击可快速开关」）是否已看过；只提示 1 次（W7 / M4-01）
 */
@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val hapticsEnabled: Boolean = true,
    val doubleTapSwitch: Boolean = true,
    val analyticsOptIn: Boolean = false,
    val notificationEnabled: Boolean = true,
    val ballSize: BallSize = BallSize.DEFAULT,
    val ballLocked: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val ballCoachSeen: Boolean = false,
)
