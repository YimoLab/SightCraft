# 准星工坊 SightCraft · Android 工程

本地优先的 Android 悬浮准星工具：系统悬浮窗绘制自定义准星 + 独立训练小游戏 + 本地离线计算与分享。
不做任何内存读取、注入、截屏、模拟操作。

## 文档基线（以仓库内为准）

| 文档 | 位置 | 说明 |
|---|---|---|
| PRD v1.1 | `docs/准星工坊_SightCraft_产品需求文档_v1.1.docx` | SC-PRD-001；v1.0 原稿保留对照 |
| 任务规划与开发计划 v1.2 | `docs/准星工坊_SightCraft_任务规划与开发计划_v1.2.md` | 单人基线：MVP W1–W11 / V1 W12–W22 / V2 W23–W34 |
| 高保真设计稿 | `design/` | 20 屏 HTML + `tokens.css`；D3 规定颜色 / 圆角 / 语义色**以 `tokens.css` 为准**（`design/README.md` 的「设计语言」表是旧色板，勿照抄） |
| W2 开发记录 | `docs/W2_开发记录.md` | M0-03 / M1-01 / M3-03 的口径、公式、用例与遗留 |
| W3 开发记录 | `docs/W3_开发记录.md` | M1-02 / M1-03 / M1-04 的窗口参数、定位数学、服务与更新管线、权限变更、G2 真机验证记录 |
| M0-01 PoC 结论 | `docs/M0-01_PoC结论报告.md` | 5 项 PoC 结论与小米机实测记录 |

冲突裁决：视觉 / 文案 / 交互以 `design/` + `tokens.css` 为准；版本归属（MVP / V1 / V2）以 PRD v1.1 + 计划 v1.2 为准。

## 模块

| 模块 | 类型 | 职责 | 对应任务 |
|---|---|---|---|
| `:app` | Android Application | 唯一 Activity、应用级容器（手动 DI，不引入 Hilt）、导航装配；首页原型（`home/`，W3 起由 `HomeRoute` 开关 / 快捷预设驱动真实悬浮准星）；debug 专属 G2 验证面板（`src/debug`） | M0-02、M0-03、M1-02 ~ M1-04 |
| `:core:model` | Kotlin/JVM | 领域模型：`Preset` / `ReticleParams` / `OverlayState` / `AppSettings`、取值范围与色板（纯 Kotlin，单测最快） | M0-04 |
| `:core:data` | Android Library | DataStore + kotlinx.serialization：`PersistedState`、`StateRepository`、读取失败回退默认并提示；`codec`：准星码 CrossCode 编解码（CRC16-CCITT + Base64URL） | M0-04、M3-03 |
| `:core:designsystem` | Android Library (Compose) | `tokens.css` → Compose 深浅色 Theme（颜色 / 字体 / 圆角 / 间距 / 动效）、38+1 个 Vector 图标、`Sc*` 基础组件 15 个 | M0-03 |
| `:core:overlay` | Android Library | 悬浮准星引擎：`CrosshairRenderer`（7 形状纯几何 + Canvas，M1-01）、`OverlayWindowLayout`（尺寸 / 居中 / 安全区 / 偏移数学）、`CrosshairOverlayView`、`OverlayService`（specialUse 前台服务 + 悬浮窗 + 更新管线，M1-02 ~ M1-04）、`OverlayController` / `OverlayRuntime`；位置调整（M1-05）待 W4 | E1（W2–W4） |
| `:feature:editor` | Android Library (Compose) | 准星编辑页 P05 | M5-03（W9） |
| `:feature:presets` | Android Library (Compose) | 准星库 / 官方模板 P04 | M5-02（W8） |
| `:tools:poc` | Android Application（PoC 测试包） | M0-01 PoC 实验室（`com.sightcraft.poc`）：悬浮准星、旋转重居中、specialUse 前台服务心跳、触摸穿透计数区、日志；独立包名，**不进入 `:app` 正式包与正式 Manifest** | M0-01 |
| `build-logic` | included build | Gradle 约定插件：`sightcraft.android.application` / `sightcraft.android.library` / `sightcraft.android.feature` / `sightcraft.jvm.library` | M0-02 |

依赖版本集中在 `gradle/libs.versions.toml`；SDK / JDK 口径统一在 `build-logic/.../AndroidConfig.kt`。

## 环境要求

- JDK 17（`JAVA_HOME`）
- Android SDK：`ANDROID_HOME` 指向 SDK（或写 `local.properties` 的 `sdk.dir`）；需要 `platforms;android-36` 与 `build-tools;36.0.0`（缺失时 AGP 在已接受许可的前提下自动下载）
- 无需安装 Gradle：使用仓库自带 `./gradlew`（Gradle 8.14.9，wrapper 已入库）

## 常用命令

```bash
./gradlew :app:assembleDebug                              # 编译 + 打包 debug APK
./gradlew :tools:poc:assembleDebug                        # M0-01 PoC 测试包（仅真机验证用）
./gradlew :core:model:test :core:data:testDebugUnitTest :core:overlay:testDebugUnitTest   # 单元测试
./gradlew lintDebug                                       # Android Lint（abortOnError = true；含 :tools:poc）
# CI 同款一条命令：
./gradlew :app:assembleDebug :core:model:test :core:data:testDebugUnitTest :core:overlay:testDebugUnitTest lintDebug
```

Windows 下可用 `gradlew.bat`，或在 Git Bash 中 `./gradlew`。

> **本机单测注意（仅 Windows JVM）**：DataStore 的 Android 产物在 JVM 单测里 `SDK_INT = 0`，文件原子移动退化为 `File.renameTo`，Windows 上无法覆盖已有文件——同一 DataStore 文件在同一实例上连续写第二次会抛 `IOException`（真机 API 26+ 走 `Os.rename`、Linux CI 均不受影响）。`StateRepositoryTest` 已按此约束编排：真实 DataStore 用例每实例最多写一次；连续多次写用例用内存替身覆盖，并在非 Windows 环境用真实 DataStore 再验一遍（Windows 本机该 1 条显示 skipped）。

## 版本号与签名

- `versionCode = 1`、`versionName = "0.1.0-alpha01"`（`app/build.gradle.kts`）；对外出包时递增。
- 包名 `com.sightcraft.app` 为**临时值**：Q1 商标检索结论（W1）出来前不视为最终；debug 包追加 `.debug` 后缀。
- 发布签名：复制 `keystore.properties.example` → `keystore.properties`（已在 `.gitignore`）并填入 keystore 路径 / 口令 / 别名；CI 以同名环境变量注入（`RELEASE_STORE_FILE`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`）。**四项缺任意一项时 release 不打签名**；debug / 单测 / lint 不受影响。
- keystore 文件（`*.jks`）不入库，由负责人双人托管（计划 R9）。

## 工具链说明（为什么不是 AGP 9）

- 当前选用 **AGP 8.13.2**（8.x 末版）+ Gradle 8.14.9 + Kotlin 2.4.21 + Compose BOM 2026.06.01；compileSdk / targetSdk 36、minSdk 26（Android 8.0，PRD 8.1）、JDK 17。
- 未选 AGP 9.x：AGP 9 内置 Kotlin 支持（DSL 有变化），且当前最新 androidx（core-ktx 1.19+ / Compose 1.13+）要求 compileSdk 37 + AGP 9.1；本机 SDK 只装到 platform 34 / build-tools 36。升级工具链作为独立任务评估，不阻塞 MVP。

## CI

`.github/workflows/ci.yml`：push / PR 到 `main` 时在 `ubuntu-latest` + JDK 17 上执行 编译 + 单测 + `lintDebug`，并上传测试与 Lint 报告。已接入 GitHub Actions（`YimoLab/SightCraft`，公开仓库）；注意 `gradlew` 在 git 索引中必须是可执行位（`100755`），Windows 上新增脚本文件后需 `git update-index --chmod=+x <file>`。

## 数据层用法（M0-04）

```kotlin
// :app 的 AppContainer 中持有唯一实例
val repository: StateRepository = StateRepository.create(context)

// 读取
repository.state.collect { state -> /* PersistedState(presets, overlay, settings) */ }

// 原子更新
repository.updateOverlay { it.copy(enabled = true, activePresetId = "p-1") }
repository.updateSettings { it.copy(hapticsEnabled = false) }

// 读取失败回退默认值的一次性提示（PRD 6.5）
repository.storageNotice.collect { notice -> if (notice != null) { /* 提示用户 */ repository.acknowledgeStorageNotice() } }
```

- 存储文件：`files/datastore/sightcraft_state.json`（`encodeDefaults = true`、`ignoreUnknownKeys = true`）。
- 文件损坏 / 无法解析：自动替换为默认状态并发出 `StorageNotice.FallbackToDefaults`，不崩溃。
- 预设 CRUD、免费 3 套上限、排序等业务规则由 M3-01 在 `StateRepository.update` 之上实现。

## 设计系统用法（M0-03）

```kotlin
SightCraftTheme(darkTheme = true) {            // 默认深色；false 走 tokens.css 浅色覆盖
    val colors = SightCraftTheme.colors        // SightCraftColors：brand / surface / ink / ok / optic / reticleRed …
    ScCard {                                   // 组件在 com.sightcraft.core.designsystem.component
        ScSwitch(checked = on, onCheckedChange = { on = it })
        ScButton("应用并开启", onClick = {}, variant = ScButtonVariant.Primary)
        ScIcon(SightCraftIcons.QrCode, contentDescription = "导入准星码")
    }
    ScTabBar(active = ScTab.Home, onSelect = { /* 导航 */ })
}
```

- 令牌唯一来源 `design/tokens.css`（D3）；页面边距 20dp（`SightCraftSpacing.pad`，PRD 写 16dp 但设计稿为 20px，按 D3 取 20）。
- 组件清单与视觉口径见 `docs/W2_开发记录.md`；图标 `SightCraftIcons` 由 `design/icons.svg` 生成（24dp 网格 Vector，`ScIcon` 以 `tint` 着色）。
- 首页原型 `com.sightcraft.app.home.HomeContent`（状态无关）+ `HomeRoute`（接线 `StateRepository` 与 `OverlayController`）为 W2 / W3 验收页（`design/home.html` → Compose），后续由 M5-01 正式首页替换；快捷预设 `QuickPresets`（`HomePresets.kt`）暂为内置，M3-01 起由数据层内置预设替代。

## 准星渲染用法（M1-01）

```kotlin
// 纯几何（dp，原点居中）：可单测、可缓存；窗口边长 = 2 × geometry.halfExtentDp + 抗锯齿留白
val geometry = CrosshairRenderer.computeGeometry(shape = ReticleShape.DOT_RING, params = reticleParams)

// 悬浮窗 View：Canvas 硬件加速；点 drawCircle / 圆环 drawArc / 线 drawLine，ANTI_ALIAS，先描边层再彩色层
CrosshairRenderer.draw(canvas, geometry, params, centerX = w / 2f, centerY = h / 2f, pxPerDp = density)

// Compose 预览（首页原型快捷预设）：映射 ReticlePrimitive → DrawScope（app 内 ReticleCanvas）
```

- `size` = 整体外接尺寸（含描边），彩色层外接半宽 `max(0.5, size/2 − outline)`；`gap` = 中心留空半径占彩色外接半宽的比例；`outline` 由彩色图元外扩（点 +o、环 / 线描边 +2o）；`rotation` 在 `draw` 中生效，`animation` 属 V1 未实现。各形状公式见 `docs/W2_开发记录.md`。

## 悬浮准星服务用法（M1-02 ~ M1-04，W3）

```kotlin
// AppContainer 中持有唯一入口（与 OverlayService 同进程）
val controller: OverlayController = OverlayController(appContext)
val status: StateFlow<OverlayStatus> = controller.status   // running / visible / paused / content / lastError / 时延 / 窗口位置

// 开启（首帧形状 + 全部参数 + 偏移比例随 Intent 传入）；更新；停止
controller.start(content = OverlayContent(ReticleShape.DOT_RING, params), offsetXRatio = 0f, offsetYRatio = 0f)
controller.update(OverlayContent(ReticleShape.CROSS, params.copy(size = 28)))   // 运行中实时生效；未运行为 no-op
controller.stop()

// 权限：SYSTEM_ALERT_WINDOW 需用户授权，缺失时跳系统页
if (!controller.canDrawOverlays()) startActivity(controller.overlayPermissionIntent())
```

- 窗口：`TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_FOCUSABLE | NOT_TOUCHABLE | LAYOUT_IN_SCREEN | HARDWARE_ACCELERATED`，`gravity = TOP or START`，边长 `ceil((2 × geometry.halfExtentDp + 4dp) × density)`（包围盒 + 抗锯齿留白，不铺满）。
- 定位（`OverlayWindowLayout`，纯 Kotlin）：默认锚点 = `WindowMetrics.bounds` 几何中心；偏移 × 最短边比例；窗口中心优先夹在安全区（系统栏 + `displayCutout` inset）内，安全区放不下时退回显示区域。`onConfigurationChanged` 重新计算尺寸与位置（不重建窗口）。
- 更新管线：边长不变只 `invalidate()`；边长变化才 `updateViewLayout`；`ACTION_SCREEN_OFF` 隐藏暂停，`SCREEN_ON`（未锁屏）/ `USER_PRESENT`（解锁）恢复；不持有 WakeLock；静止零重绘。小米机实测调度 0.1–3 ms、绘制 18–57 ms。
- 前台服务：`specialUse` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`（声明在 `:core:overlay` Manifest，`exported=false`），低优先级渠道 `crosshair_running`「准星运行中」，点击通知回 App（完整通知栏控制属 M2-03）。
- 已知平台行为：HyperOS 会把 overlay 窗口 `alpha` 写成 0.8（显式 `alpha = 1f` 无效）；MIUI「显示悬浮窗」是独立于 appops 的二道门——均见 `docs/W3_开发记录.md` §2.3 / §8。
- G2 真机验证面板仅在 debug：`adb shell am start -n com.sightcraft.app.debug/com.sightcraft.app.debug.G2DebugActivity`（7 形状与全参数巡览、窗口 / 时延回显）。

## 准星码用法（M3-03）

```kotlin
// 导出：SC1.<Base64URL(JSON，无填充)>.<CRC16-CCITT 大写 hex>；PRD 15.2 样例逐字节一致
val code: String = CrossCode.encode(name = "红点圈", shape = ReticleShape.DOT_RING, params = ReticleParams(size = 18))
// 导入：切分 → 规范 Base64URL → CRC → JSON → 字段范围；失败返回可直接展示的文案
when (val result = CrossCode.decode(pastedText)) {
    is CrossCode.Result.Success -> {
        val preset = with(CrossCode) { result.code.toPreset(id = newId, createdAt = now) }
        if (result.code.newerVersion) { /* 提示「部分新样式可能不生效」 */ }
    }
    is CrossCode.Result.Failure -> showError(result.message) // 不覆盖现有预设
}
```

- 编码端 `require` 合法名称（1–16 字）与参数范围；解码端 `p` / `pos` 可缺省取默认值、未知字段忽略、`v > 1` 标记 `newerVersion`、`v < 1` 拒绝；v1 码不含 `rotation` / `animation`。

## 红线（改代码前先读）

- 不读取 / 注入 / 修改游戏内存、文件、进程；不截屏录屏、不做图像识别；不模拟点击 / 按键 / 手势；不提供自瞄、透视、压枪宏、无后坐力；不 root / 越狱 / Hook。
- 不申请：无障碍服务、设备管理员、MediaProjection、读取应用列表、麦克风、位置、通讯录、短信、通话记录。CAMERA 仅「扫码导入准星码」时按需申请、可拒绝（D2）；相册识别用系统 Photo Picker。
- `app/src/main/AndroidManifest.xml` 当前仅声明 W3（M1-02 / M1-03）按 PRD 6.3 回写版新增的 4 项权限：`SYSTEM_ALERT_WINDOW`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`POST_NOTIFICATIONS`（悬浮准星的前台服务与常驻通知）；新增权限或 SDK 需产品 + 研发负责人双签，并同步更新 PRD 6.3 权限表、隐私政策与 AC-10（本批 4 项对应的隐私政策 / AC-10 回写待办见 `docs/W3_开发记录.md` §5）。服务 `OverlayService` 声明在 `:core:overlay` Manifest（`exported=false`，`foregroundServiceType="specialUse"` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`）。
- 说明：debug APK 的 merged manifest 会由 `androidx.core` 自动注入一条 `com.sightcraft.app.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`（应用自签名的 signature 级权限，供 `registerReceiver(RECEIVER_NOT_EXPORTED)` 在 Android 13 以下使用），**不是系统权限、不涉及用户授权**；AC-10 的 Manifest 核查以此口径为准。
- 全部能力仅限：视觉覆盖（悬浮窗）+ 独立训练（App 内小游戏）+ 本地离线计算与分享。

## 许可证

本项目为 **YimoLab 的专有财产，保留所有权利**（详见根目录 `LICENSE`）。未经书面许可，不得复制、分发、修改或用于商业用途；仓库公开展示不构成任何许可。

## W3 进度（2026-12-29）

| 任务 | 状态 | 说明 |
|---|---|---|
| M1-02 悬浮窗管理 | ✅ 完成 | `OverlayWindowLayout`（纯 Kotlin：窗口边长 = 包围盒 + 4dp 留白、bounds 中心锚点、偏移 × 最短边比例、安全区 / 越界夹取；17 条单测）+ `CrosshairOverlayView` + `OverlayService` 窗口管理；`TYPE_APPLICATION_OVERLAY` + 4 flag、`onConfigurationChanged` 重算（不重建窗口）；真机竖 / 横 / 回竖中心偏差 0px |
| M1-03 OverlayService 前台服务 | ✅ 完成 | `OverlayService`（`specialUse` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`、`types=0x40000000`；低优先级渠道 `crosshair_running`「准星运行中」；`startForeground` / 停止全清理）、`OverlayController`、`OverlayRuntime`（`StateFlow`）；`:app` Manifest 新增 4 项权限 |
| M1-04 实时更新管线 | ✅ W3 部分（0.5） | 仅 `invalidate()` / 边长变化才 `updateViewLayout`；灭屏 / 锁屏暂停、亮屏 / 解锁恢复（`KeyguardManager` 判定）；不持有 WakeLock；静止零重绘；真机实测调度 0.1–3 ms、绘制 18–57 ms（≤ 100 ms 目标） |
| M3-03 剩余 1.0 | ✅（W2 已提前完成） | 编解码与 33 条单测 W2 已交付（含 PRD 样例 CRC=9520）；G2 出口条款满足，本期无新增代码 |
| G2 真机验收 | ✅（小米机） | 首页开关 / 快捷预设 → 真实悬浮准星：7 形状与全参数实时生效、居中 / 旋转正确、通知与停止清理、强杀后冷启动状态对账；debug 专属 G2 验证面板（`G2DebugActivity`）；截图与 logcat 证据仅本地留存。多厂商 / 折叠屏仍随 PoC-4 / PoC-3 待补 |

详见 `docs/W3_开发记录.md`（窗口参数、定位数学、服务与更新管线、权限变更、G2 验证记录与遗留）。下一步 W4：M1-04 0.5、M1-05 位置调整、M2-01 悬浮小窗、M3-01 预设仓库、M3-06 草稿自动保存。

## W2 进度（2026-12-29）

| 任务 | 状态 | 说明 |
|---|---|---|
| M0-03 设计系统 + 首页原型 | ✅ 完成 | `:core:designsystem`：`tokens.css` → Compose 深浅色 Theme、字体层级、圆角 / 间距 / 动效令牌、38+1 个 Vector 图标、15 个 `Sc*` 组件；`:app` 首页原型（`design/home.html` → Compose）真机三态截图走查通过（默认 / 关闭 / 切换预设），快捷预设 3 格由 `CrosshairRenderer` 几何绘制；`lintDebug` 0 issue |
| M1-01 CrosshairRenderer | ✅ 完成 | `:core:overlay`：7 形状 × 全参数纯几何 + Canvas 绘制（描边外扩、圆环 `drawArc`、圆头线、`alpha`、`rotation`）；单测 22 条（参数网格外接尺寸、中心留空、描边外扩、极端参数钳制、颜色 / 透明度） |
| M3-03 CrossCode 编解码 | ✅ 完成（W2 部分 0.5 人日） | `:core:data` `codec`：`SC1.<Base64URL 无填充>.<CRC16-CCITT 大写 hex>` 编解码、PRD 15.2 样例逐字节一致（CRC=9520）、规范 Base64URL 校验、未知字段忽略与 `v > 1` 提示、越界字段明细；单测 33 条。剩余 1.0 人日（导出 / 导入页面接入）排 W3 |

详见 `docs/W2_开发记录.md`（令牌映射、组件清单、渲染几何口径、准星码校验规则、遗留项）。下一步 W3：M1-02 悬浮窗管理、M1-03 OverlayService、M1-04 更新管线、M3-03 剩余部分 → G2 真机验收（7 形状全参数实时生效、居中 / 旋转正确）。

## W1 进度（2026-12-29）

| 任务 | 状态 | 说明 |
|---|---|---|
| M0-02 工程脚手架 + CI + 签名与版本号 | ✅ 完成 | 7 模块骨架 + 4 个约定插件 + 版本目录 + CI workflow + 签名 / 版本号配置。已验证：`:app:assembleDebug`（com.sightcraft.app.debug，12.2 MB）、`:app:assembleRelease`（无 keystore 时为 app-release-unsigned.apk）、`lintDebug` 全模块 0 issue |
| M0-04 数据层 | ✅ 完成 | `:core:model` + `:core:data`；单测 23 条（模型 7、序列化 9、仓库 7），22 通过 + 1 条 Windows 本机跳过（见「本机单测注意」，Linux CI 会运行）。覆盖默认值、字段名与 PRD 8.3 对齐、未知字段兼容、损坏 / 空文件回退默认并提示 |
| M0-01 5 项 PoC | 🔄 进行中 | PoC 测试包 `:tools:poc` 就绪；小米机（Redmi 22081212C / HyperOS 3.0 / Android 15）已验证：触控穿透（单点）、桌面 / 应用 / 相机 / 《无畏契约手游》对局之上显示、隐藏 / 显示、旋转重居中、`specialUse` 前台服务（`types=0x40000000`）、灭屏 10 分 54 秒存活（默认设置、未加白名单）、《无畏契约手游》内实测正常（用户实测）；待补：华为 / OPPO / vivo 设备（暂缺）、折叠屏、录屏。详见 `docs/M0-01_PoC结论报告.md` |
