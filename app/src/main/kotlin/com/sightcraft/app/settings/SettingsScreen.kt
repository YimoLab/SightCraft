package com.sightcraft.app.settings

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sightcraft.app.AppContainer
import com.sightcraft.app.permission.PermissionChecks
import com.sightcraft.core.data.PersistedState
import com.sightcraft.core.designsystem.component.ScBottomSheet
import com.sightcraft.core.designsystem.component.ScButton
import com.sightcraft.core.designsystem.component.ScButtonSize
import com.sightcraft.core.designsystem.component.ScButtonVariant
import com.sightcraft.core.designsystem.component.ScCard
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScSwitch
import com.sightcraft.core.designsystem.component.ScTopBar
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftSpacing
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import com.sightcraft.core.model.AppSettings
import com.sightcraft.core.model.OverlayState
import com.sightcraft.core.overlay.NotificationAccess
import kotlinx.coroutines.launch
import java.io.File

/** 设置页内打开的底部弹层。 */
private enum class SettingsSheet { Privacy, About, ClearData }

/**
 * 设置页（M5-04，W8；从「我的」右上角齿轮进入；无独立设计稿，按 PRD 4.3 与 app.css 令牌组织）：
 *
 * - 通知与反馈：常驻通知快捷控制（`AppSettings.notificationEnabled`，写入后由 [AppContainer] 推送给运行中的悬浮服务，
 *   关闭后通知栏只保留「准星运行中」最小化通知与「打开 App」入口，不再带开关 / 下一套按钮；通知权限或渠道被关闭时给出
 *   可点击的恢复提示 → 系统通知设置）、操作反馈振动（`AppSettings.hapticsEnabled`）；
 * - 悬浮层：悬浮小窗开关（`OverlayState.ballVisible`，运行中同步 `OverlayController.setBallVisible`）、
 *   快捷控制入口（→ [onOpenQuickControls]）；
 * - 隐私与关于：隐私政策与权限说明（6 项权限用途 + 不使用的能力 + 撤回同意）、关于（版本号、PRD 11.2 游戏协议提示、
 *   开源组件 ZXing Core）、清除本地数据（危险操作，二级确认：停止悬浮服务 → 重置 `PersistedState` → 清分享缓存 →
 *   重新写入首装模板 → [onDataCleared] 回到首启引导，AC-12）；
 * - 浅色主题 / 外观切换暂未开放（当前恒为深色，后续版本提供）；
 * - 悬浮层组内的「电池优化白名单」行（M4-04 / FR-05-04）显示当前是否已忽略电池优化，点击发起系统授权弹窗
 *   （未加入时）或在已加入时打开系统电池优化列表；不做强制、不循环弹窗。
 */
@Composable
fun SettingsRoute(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenQuickControls: () -> Unit,
    onDataCleared: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = SightCraftTheme.colors
    val repository = container.stateRepository
    val controller = container.overlayController

    var persisted by remember { mutableStateOf<PersistedState?>(null) }
    LaunchedEffect(repository) {
        repository.state.collect { persisted = it }
    }
    val settings = persisted?.settings ?: AppSettings()
    val overlay = persisted?.overlay ?: OverlayState()

    var notificationAccess by remember { mutableStateOf(controller.notificationAccess()) }
    var batteryIgnored by remember { mutableStateOf(PermissionChecks.isIgnoringBatteryOptimizations(context)) }
    LifecycleResumeEffect(controller) {
        notificationAccess = controller.notificationAccess()
        batteryIgnored = PermissionChecks.isIgnoringBatteryOptimizations(context)
        onPauseOrDispose { }
    }

    var sheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var clearing by remember { mutableStateOf(false) }

    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "unknown"
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScTopBar(
                title = "设置",
                onBack = onBack,
                centered = true,
                modifier = Modifier.statusBarsPadding(),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SightCraftSpacing.pad)
                    .padding(top = 2.dp, bottom = 18.dp),
            ) {
                SettingsGroupLabel("通知与反馈")
                ScCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsRow(
                            icon = SightCraftIcons.Bell,
                            title = "常驻通知快捷控制",
                            subtitle = "在通知栏显示准星开关与「下一套预设」",
                            onClick = null,
                        ) {
                            ScSwitch(
                                checked = settings.notificationEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        repository.updateSettings { it.copy(notificationEnabled = enabled) }
                                    }
                                },
                                small = true,
                            )
                        }
                        if (settings.notificationEnabled && notificationAccess != NotificationAccess.ENABLED) {
                            SettingsRow(
                                icon = SightCraftIcons.Bell,
                                title = "通知权限未开启",
                                subtitle = when (notificationAccess) {
                                    NotificationAccess.APP_BLOCKED ->
                                        "系统通知被关闭，通知栏快捷控制不会显示；点此前往开启"
                                    NotificationAccess.CHANNEL_BLOCKED ->
                                        "「准星运行中」通知渠道被关闭；点此前往开启"
                                    NotificationAccess.ENABLED -> ""
                                },
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            controller.notificationSettingsIntent()
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                },
                                divider = true,
                                tint = colors.warn,
                                trailingChevron = true,
                            )
                        }
                        SettingsRow(
                            icon = SightCraftIcons.Activity,
                            title = "操作反馈振动",
                            subtitle = "切换预设、暂停准星等操作时轻振提示",
                            onClick = null,
                            divider = true,
                        ) {
                            ScSwitch(
                                checked = settings.hapticsEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        repository.updateSettings { it.copy(hapticsEnabled = enabled) }
                                    }
                                },
                                small = true,
                            )
                        }
                    }
                }

                SettingsGroupLabel("悬浮层")
                ScCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsRow(
                            icon = SightCraftIcons.DeviceMobile,
                            title = "悬浮小窗",
                            subtitle = "显示可拖动的控制圆点，长按打开菜单",
                            onClick = null,
                        ) {
                            ScSwitch(
                                checked = overlay.ballVisible,
                                onCheckedChange = { visible ->
                                    scope.launch {
                                        repository.updateOverlay { it.copy(ballVisible = visible) }
                                        if (controller.status.value.running) {
                                            controller.setBallVisible(visible)
                                        }
                                    }
                                },
                                small = true,
                            )
                        }
                        SettingsRow(
                            icon = SightCraftIcons.Adjustments,
                            title = "快捷控制",
                            subtitle = "悬浮小窗 · 准星显隐 · 透明度 · 小窗尺寸",
                            onClick = onOpenQuickControls,
                            divider = true,
                            trailingChevron = true,
                        )
                        // M4-04 电池白名单引导（FR-05-04：可选、不强制、不循环弹窗）：仅在设置内给出状态与入口
                        SettingsRow(
                            icon = SightCraftIcons.Battery,
                            title = "电池优化白名单",
                            subtitle = if (batteryIgnored) {
                                "已加入白名单 · 系统清理后台时优先保留准星服务，点此可在系统设置中修改"
                            } else {
                                "未加入 · 系统可能在后台清理准星服务，点此加入（可选）"
                            },
                            onClick = {
                                val opened = if (batteryIgnored) {
                                    runCatching {
                                        context.startActivity(
                                            PermissionChecks.batteryOptimizationSettingsIntent()
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }.isSuccess
                                } else {
                                    runCatching {
                                        context.startActivity(
                                            PermissionChecks.batteryOptimizationRequestIntent(context)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }.isSuccess ||
                                        runCatching {
                                            context.startActivity(
                                                PermissionChecks.batteryOptimizationSettingsIntent()
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }.isSuccess
                                }
                                if (!opened) {
                                    toast("无法打开电池优化设置，请手动设置")
                                }
                            },
                            divider = true,
                            tint = if (batteryIgnored) null else colors.warn,
                            trailingChevron = true,
                        )
                    }
                }

                SettingsGroupLabel("隐私与关于")
                ScCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsRow(
                            icon = SightCraftIcons.ShieldCheck,
                            title = "隐私政策与权限说明",
                            subtitle = "每项权限的用途与能力边界",
                            onClick = { sheet = SettingsSheet.Privacy },
                            trailingChevron = true,
                        )
                        SettingsRow(
                            icon = SightCraftIcons.InfoCircle,
                            title = "关于准星工坊",
                            subtitle = "版本 $versionName · 游戏协议提示",
                            onClick = { sheet = SettingsSheet.About },
                            divider = true,
                            trailingChevron = true,
                        )
                        SettingsRow(
                            icon = SightCraftIcons.X,
                            title = "清除本地数据",
                            subtitle = "删除预设、草稿与设置，恢复到首次安装状态",
                            onClick = { sheet = SettingsSheet.ClearData },
                            divider = true,
                            tint = colors.danger,
                            trailingChevron = true,
                        )
                    }
                }

                Text(
                    text = "SIGHT CRAFT $versionName · 所有数据仅存本机",
                    style = SightCraftType.captionSm.copy(letterSpacing = 0.44.sp),
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                )
            }
        }
    }

    when (sheet) {
        null -> Unit
        SettingsSheet.Privacy -> PrivacySheet(onDismiss = { sheet = null })
        SettingsSheet.About -> AboutSheet(versionName = versionName, onDismiss = { sheet = null })
        SettingsSheet.ClearData -> ClearDataSheet(
            clearing = clearing,
            onDismiss = { if (!clearing) sheet = null },
            onConfirm = {
                if (clearing) return@ClearDataSheet
                clearing = true
                scope.launch {
                    runCatching { controller.stop() }
                    repository.update { PersistedState() }
                    runCatching { File(context.cacheDir, "share").deleteRecursively() }
                    runCatching { container.presetSeeder.seedIfNeeded() }
                    clearing = false
                    sheet = null
                    toast("已清除本地数据")
                    onDataCleared()
                }
            },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 列表行
// ---------------------------------------------------------------------------------------------

@Composable
private fun SettingsGroupLabel(text: String, modifier: Modifier = Modifier) {
    val colors = SightCraftTheme.colors
    Text(
        text = text,
        style = SightCraftType.caption.copy(fontWeight = FontWeight.W600, letterSpacing = 0.72.sp),
        color = colors.muted,
        modifier = modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 6.dp),
    )
}

@Composable
private fun SettingsRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    divider: Boolean = false,
    tint: Color? = null,
    trailingChevron: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = SightCraftTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (divider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 57.dp)
                    .height(1.dp)
                    .background(colors.line),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = 50.dp)
                .padding(start = 13.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        if (tint != null) tint.copy(alpha = 0.14f) else colors.surface2,
                        RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                ScIcon(
                    icon = icon,
                    contentDescription = null,
                    tint = tint ?: colors.ink2,
                    size = 18.dp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = SightCraftType.label.copy(fontWeight = FontWeight.W600, letterSpacing = 0.14.sp),
                    color = tint ?: colors.ink,
                    maxLines = 1,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = SightCraftType.captionSm,
                    color = colors.muted,
                    maxLines = 2,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                trailing()
                if (trailingChevron) {
                    ScIcon(
                        icon = SightCraftIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.subtle,
                        size = 17.dp,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 底部弹层：隐私政策与权限说明 / 关于 / 清除本地数据
// ---------------------------------------------------------------------------------------------

@Composable
private fun SheetTitle(text: String) {
    Text(text = text, style = SightCraftType.h2, color = SightCraftTheme.colors.ink)
}

@Composable
private fun SheetSubHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = SightCraftType.label.copy(fontWeight = FontWeight.W700),
        color = SightCraftTheme.colors.ink,
        modifier = modifier,
    )
}

@Composable
private fun PrivacySheet(onDismiss: () -> Unit) {
    val colors = SightCraftTheme.colors
    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            SheetTitle("隐私政策与权限说明")
            Spacer(Modifier.height(6.dp))
            Text(
                text = "准星工坊是本地优先的工具：所有预设、设置与草稿只保存在这台设备的应用私有目录，" +
                    "不联网、不上传、不收集任何个人信息。",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(14.dp))
            SheetSubHeading("权限用途")
            Spacer(Modifier.height(6.dp))
            PermissionItem("显示在其他应用上层（悬浮窗）", "在游戏与其他应用之上绘制准星与悬浮小窗；只负责绘制，不读取屏幕内容。")
            PermissionItem("前台服务", "保持准星在后台运行，并在通知栏提供快捷控制。")
            PermissionItem("通知", "显示「准星运行中」常驻通知；可在设置中关闭快捷控制，仅保留最小化通知。")
            PermissionItem("相机", "仅在你主动扫描准星码时调用，用于识别二维码；不拍照、不录像、不在后台访问。")
            PermissionItem("忽略电池优化", "可选项：让系统尽量不清理后台的准星服务。")
            Spacer(Modifier.height(12.dp))
            SheetSubHeading("我们不使用的能力")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "不读取内存、文件与进程列表；不注入其他应用；不截屏、不识别屏幕内容；不模拟点击；" +
                    "不使用无障碍服务、设备管理器或录屏；不读取已安装应用列表、麦克风、位置、通讯录、短信与通话记录；" +
                    "不申请存储权限。",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(12.dp))
            SheetSubHeading("撤回同意")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "可随时在系统设置中关闭单项权限，或在设置内「清除本地数据」重置全部本地数据；卸载应用即撤回全部授权。",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(16.dp))
            ScButton(
                text = "关闭",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                variant = ScButtonVariant.Ghost,
                size = ScButtonSize.Sm,
            )
        }
    }
}

@Composable
private fun PermissionItem(title: String, detail: String) {
    val colors = SightCraftTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .background(colors.accent, RoundedCornerShape(999.dp)),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = SightCraftType.label.copy(fontWeight = FontWeight.W600),
                color = colors.ink,
            )
            Spacer(Modifier.height(1.dp))
            Text(text = detail, style = SightCraftType.caption, color = colors.muted)
        }
    }
}

@Composable
private fun AboutSheet(versionName: String, onDismiss: () -> Unit) {
    val colors = SightCraftTheme.colors
    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            SheetTitle("关于准星工坊")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "版本 $versionName",
                style = SightCraftType.monoSmall.copy(fontSize = 11.sp),
                color = colors.muted,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "准星工坊 SightCraft 是一款本地优先的悬浮准星调校工具：自由调整形状、颜色与大小，" +
                    "在游戏与任意界面之上显示；支持准星码分享、官方模板与我的预设。",
                style = SightCraftType.caption,
                color = colors.muted,
            )
            Spacer(Modifier.height(12.dp))
            val warnShape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.warnSoft, warnShape)
                    .border(1.dp, Color(0x33F5A524), warnShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "游戏协议提示",
                    style = SightCraftType.label.copy(fontWeight = FontWeight.W700),
                    color = colors.warn,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "部分游戏可能对第三方悬浮窗有检测或限制，请遵守所游玩游戏的用户协议；本产品不保证任何游戏内的显示效果。",
                    style = SightCraftType.caption,
                    color = colors.ink2,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "开源组件：ZXing Core（Apache License 2.0），用于离线生成与识别二维码。",
                style = SightCraftType.captionSm,
                color = colors.muted,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "所有数据仅存本机 · 不联网 · 不收集个人信息",
                style = SightCraftType.captionSm,
                color = colors.muted,
            )
            Spacer(Modifier.height(16.dp))
            ScButton(
                text = "关闭",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                variant = ScButtonVariant.Ghost,
                size = ScButtonSize.Sm,
            )
        }
    }
}

@Composable
private fun ClearDataSheet(
    clearing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = SightCraftTheme.colors
    ScBottomSheet(onDismissRequest = onDismiss, skipPartiallyExpanded = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SightCraftSpacing.pad)
                .padding(bottom = 18.dp),
        ) {
            SheetTitle("清除本地数据？")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "将删除这台设备上的全部自定义预设、草稿与设置（含引导状态与当前准星），并停止正在运行的悬浮准星。此操作无法撤销。",
                style = SightCraftType.label,
                color = colors.ink2,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "清除后会重新进入首次启动引导，并恢复首装的 3 套推荐预设与 12 套官方模板。",
                style = SightCraftType.captionSm,
                color = colors.muted,
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Ghost,
                    size = ScButtonSize.Sm,
                    enabled = !clearing,
                )
                ScButton(
                    text = if (clearing) "清除中…" else "确认清除",
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    variant = ScButtonVariant.Danger,
                    size = ScButtonSize.Sm,
                    enabled = !clearing,
                )
            }
        }
    }
}
