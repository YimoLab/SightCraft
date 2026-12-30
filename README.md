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
| W4 开发记录 | `docs/W4_开发记录.md` | M1-05 位置调整、M2-01 悬浮小窗、M3-01 预设仓库、M3-06 草稿的规则与真机验证记录 |
| W5 开发记录 | `docs/W5_开发记录.md` | M3-02 内置模板首装、M2-02 悬浮小窗菜单、M3-04 准星码导出页、M3-07 分享卡片、埋点；G3 真机验证记录与遗留 |
| W6 开发记录 | `docs/W6_开发记录.md` | M2-03 通知栏控制（开关 / 下一套 / 打开 App）、M2-04 操作反馈、M3-05 导入准星码（粘贴 / 扫码 / 相册 / 预览）、M5-07 5 Tab 占位页；CAMERA 权限（D2）、真机验证记录与遗留 |
| W7 开发记录 | `docs/W7_开发记录.md` | M4-01 启动页 + 首启引导 3 屏、M4-02 权限与保活页（服务心跳）、M4-03 回前台自检与首页「一键恢复」横幅、M5-04 我的页起步；`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 权限、G4 真机验证记录与遗留 |
| W8 开发记录 | `docs/W8_开发记录.md` | M5-04 设置页（通知快捷控制 / 悬浮小窗 / 隐私与权限说明 / 关于 / 清除本地数据）、M5-01 正式首页、M5-02 准星库（我的预设 / 官方模板 / 长按菜单 / 排序 / 筛选 / 模板详情）、M5-06 快捷控制页起步；`TemplateFilter`、`reorderCustom`、通知精简文案；真机验证记录、与设计稿偏差与遗留 |
| W9 开发记录 | `docs/W9_开发记录.md` | M5-03 准星编辑页（`ReticleEditorScreen`：四场景预览台 / 7 形状 / 主色 + 自定义 HEX / 5 参数 / 位置调整 / 草稿恢复 / 试穿 / 官方模板只读与副本 / 应用并开启）、M4-04 异常恢复（`OverlayRecovery` 原因码 E-101..E-204、`OverlayGuard` 保活记录与限频、恢复通知「一键重启」、崩溃记录器 `overlay_crash`、电池白名单行、存储损坏提示）、M5-06 快捷控制页收尾；G5 功能冻结；真机验证记录、与设计稿偏差与遗留 |
| W9 开发记录 | `docs/W9_开发记录.md` | M5-03 准星编辑页（`ReticleEditorScreen`：四场景预览台 / 7 形状 / 主色 + 自定义 HEX / 5 参数 / 位置调整 / 草稿恢复 / 试穿 / 官方模板只读与副本 / 应用并开启）、M4-04 异常恢复（`OverlayRecovery` 原因码 E-101..E-204、`OverlayGuard` 保活记录与限频、恢复通知「一键重启」、崩溃记录器 `overlay_crash`、电池白名单行、存储损坏提示）、M5-06 快捷控制页收尾；G5 功能冻结；真机验证记录、与设计稿偏差与遗留 |
| W10 开发记录 | `docs/W10_开发记录.md` | M5-05 收口（48dp 触控热区、1.3 倍字号、对比度、减少动画、空态 / 错误态 / 二次确认审计）、文案合规自查脚本与 CI（AC-13）、冷启动优化（`SplashRoute` 仅首启停留 + `first_screen_ready` 埋点）、集成测试全链路、性能基准（冷启动 / PSS / CPU / 耗电 / 时延 / APK）、灭屏 5 分钟恢复与挂机采样、P0 / P1 与遗留 → 提测版本 |
| M0-01 PoC 结论 | `docs/M0-01_PoC结论报告.md` | 5 项 PoC 结论与小米机实测记录 |

冲突裁决：视觉 / 文案 / 交互以 `design/` + `tokens.css` 为准；版本归属（MVP / V1 / V2）以 PRD v1.1 + 计划 v1.2 为准。

## 模块

| 模块 | 类型 | 职责 | 对应任务 |
|---|---|---|---|
| `:app` | Android Application | 唯一 Activity、应用级容器（手动 DI，不引入 Hilt）、路由（启动页 / 首启引导 / 权限与保活 / 首页 / 准星库 / 训练 / 工具 / 我的 / 设置 / 快捷控制 / 准星码 / 编辑当前准星）；首页（`home/`，W3 起由 `HomeRoute` 开关 / 快捷预设驱动真实悬浮准星，W4 起落盘位置与小窗配置，W5 起快捷预设来自 `PresetRepository`，W6 起接入通知权限横幅与底部 5 Tab，W7 起加入悬浮窗权限 / 服务停止横幅与一键恢复、一次性小窗使用提示，W8 / M5-01 起为正式首页 `HomeScreen` + `HomeArtwork`，`ReticleFitCanvas` 自适应预览）；`library/` 准星库（M5-02，W8：`LibraryScreen` 双 Tab + `LibrarySheets` 长按菜单 / 重命名 / 删除 / 调整顺序 / 模板详情）；`settings/` 设置页（M5-04，W8：`SettingsScreen` + 隐私 / 关于 / 清除本地数据弹层）；`quick/` 快捷控制页（M5-06，W8 起步 + W9 收尾走查：`QuickControlsScreen` 实时预览 + 4 开关 + 透明度 + 小窗尺寸）；`presets/` 预设应用动作 `PresetActions` 与模板 UI 映射 `TemplateUi`；`onboarding/` 启动页与首启引导 3 屏（M4-01；W10 起 `SplashRoute` 仅首启停留 1.4s，已完成引导的日常冷启动直接进首页）；`permission/` 权限与保活页（M4-02）；`profile/` 我的页（M5-04）；`overlay/` 映射与进程级提交落盘；`code/` 准星码导出页（M3-04）与导入页（M3-05：粘贴 / 扫码 `QrScanner` / 相册识别 `ImportImageDecoder` / 解析预览）；`share/` 分享卡片渲染与保存 / 分享（M3-07）；`editor/` 准星编辑页（M5-03，W9：`ReticleEditorScreen` 四场景预览台 / 7 形状 / 主色 + 自定义 HEX / 5 参数 / 位置调整 / 草稿恢复 / 试穿 / 官方模板只读与副本；替换并删除 W5 过渡页 `EditorStubScreen`）；`analytics/` 内存 + 日志埋点（W9 新增 `overlay_crash`；W10 新增 `first_screen_ready`）；`SightCraftApplication` 未捕获异常记录器（M4-04，服务运行中崩溃记 E-201 + 埋点）；debug 专属 G2 / W4 验证面板（`src/debug`） | M0-02、M0-03、M1-02 ~ M1-05、M2-01 ~ M2-04、M3-01、M3-02、M3-04 ~ M3-07、M4-01 ~ M4-04、M5-01 ~ M5-04、M5-06、M5-07 |
| `:core:model` | Kotlin/JVM | 领域模型：`Preset` / `ReticleParams` / `ReticleShape`（含 `label`）/ `BallSize` / `PresetDraft`（W9 新增 `matchesSaved(preset)` 草稿与已保存值比对，M5-03）/ `OverlayState` / `AppSettings`、取值范围与色板、`BuiltinTemplates`（12 套官方模板 + 3 套首装推荐 + `matchingDescription` 内容匹配描述，M3-02 / W6）、`TemplateFilter`（官方模板 8 项筛选纯函数，M5-02 / W8）（纯 Kotlin，单测最快） | M0-04、M2-01、M3-02、M3-06、M5-02、M5-03 |
| `:core:data` | Android Library | DataStore + kotlinx.serialization：`PersistedState`（含 `seedVersion`）、`StateRepository`、读取失败回退默认并提示；`PresetRepository`（CRUD / 3 套上限 / 排序 / `reorderCustom` 自定义预设排序，M3-01 / W8）、`DraftRepository`（M3-06；W9 新增 `clearIfOwnedBy(presetId)` 只清属于该预设的草稿，M5-03）、`PresetSeeder`（首装幂等写入，M3-02）；`codec`：CrossCode 编解码（M3-03）、`QrCodeEncoder`（ZXing Core 离线生成，M3-04）与 `QrCodeDecoder`（ZXing Core 离线识别，M3-05） | M0-04、M3-01、M3-02、M3-03、M3-04、M3-05、M3-06、M5-02、M5-03 |
| `:core:designsystem` | Android Library (Compose) | `tokens.css` → Compose 深浅色 Theme（颜色 / 字体 / 圆角 / 间距 / 动效）、38+1 个 Vector 图标、`Sc*` 基础组件 15 个（`ScBottomSheet` 支持 `skipPartiallyExpanded`；`ScButton` W8 新增 `Danger` 变体；W10 起可点击组件经 `minimumInteractiveComponentSize()` 保证 ≥48dp 触控热区，`ScSlider` 触控高 48dp） | M0-03 |
| `:core:overlay` | Android Library | 悬浮准星引擎：`CrosshairRenderer`（7 形状纯几何 + Canvas，M1-01）、`OverlayWindowLayout`（尺寸 / 居中 / 安全区 / 偏移 / 小窗位置与吸边 / 菜单定位数学）、`CrosshairOverlayView`（含调整模式引导环与触摸）、`FloatingBallView`（M2-01 小窗：三档尺寸 / 锁定徽标 / 静置变淡）、`BallMenuView` + `OverlayMenu`（M2-02 小窗菜单：显示准星开关 / 我的预设即点即换 / 编辑 / 位置调整 / 打开 App / 隐藏小窗 / 归中 / 停止；M2-04 动作振动反馈 + 1.6 秒状态文案；M2-03 `OverlayPresetFeed` 菜单与通知共用）、`OverlayNotification`（M2-03 通知标题 / 正文 / 开关按钮文案 / 下一套预设纯函数；W8 新增 `text(...)` 精简通知开关文案）、`OverlayHeartbeat`（M4-02 服务心跳文案与新鲜度纯函数）、`OverlayRecovery`（M4-04 / W9：退出原因码 `OverlayExitReason` E-101 / E-102 / E-201 / E-202 / E-203 / E-204、`ExitRecord`、`canAutoRestart` 限频 ≤ 1 次/分钟、`describe` 原因码文案）、`OverlayGuard`（M4-04 / W9：SharedPreferences `sightcraft_overlay_guard` 保活记录 `SavedLaunch` / 异常退出记录 / 自动重启时间戳）、`OverlayService`（specialUse 前台服务 + 准星窗口 + 小窗窗口 + 菜单窗口 + 常驻通知与三个动作 + 更新管线 + 15 秒心跳；W8 通知快捷控制开关；W9 `START_STICKY` 自重启按保活记录恢复 + 限频、`ACTION_RESTART` 手动一键重启、主动停止清理、`lastErrorCode`）、`OverlayController`（W9 `stop()` 先标记主动停止、`lastExit()`、恢复通知 id 1002「一键重启」`showRecoveryNotification / cancelRecoveryNotification`）、`OverlayRuntime` | E1 / E2（W2–W9）、M4-04 |
| `:feature:editor` | Android Library (Compose) | 准星编辑页 P05（占位模块；MVP 实现在 `:app` `editor/ReticleEditorScreen.kt`，与 `:feature:presets` 同口径） | M5-03（W9，实现位于 `:app`） |
| `:feature:presets` | Android Library (Compose) | 准星库 / 官方模板 P04（占位模块；MVP 实现在 `:app` `library/`） | M5-02（W8，实现位于 `:app`） |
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
bash tools/check_copy_compliance.sh                          # 文案合规自查（AC-13：禁用词扫描 + 必备提示文案）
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

`.github/workflows/ci.yml`：push / PR 到 `main` 时在 `ubuntu-latest` + JDK 17 上执行 编译 + 单测 + `lintDebug` + 文案合规自查（`bash tools/check_copy_compliance.sh`，AC-13：10 个禁用词扫描 + 必备提示文案核对，W10 起），并上传测试与 Lint 报告。已接入 GitHub Actions（`YimoLab/SightCraft`，公开仓库）；注意 `gradlew` 在 git 索引中必须是可执行位（`100755`），Windows 上新增脚本文件后需 `git update-index --chmod=+x <file>`。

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
- 预设 CRUD、免费 3 套上限、排序等业务规则由 `PresetRepository`（M3-01，W4）在 `StateRepository` 之上实现，见下文「预设仓库与草稿用法」；内置模板首装写入由 `PresetSeeder`（M3-02，W5）在应用启动时完成，见「内置模板与首装写入」。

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
- 首页 `com.sightcraft.app.home.HomeContent`（状态无关，`HomeScreen.kt`，W8 / M5-01 正式首页）+ `HomeRoute`（接线 `StateRepository` / `PresetRepository` 与 `OverlayController`）；W5 起快捷预设由 `PresetRepository` 中「我的预设」（首装 3 套推荐 + 用户自定义，不含官方只读模板）驱动，`HomePresets.kt` 只保留映射与 `RecommendedHomePresets` 占位（首装写入完成前使用同一组参数）。W8 起 Hero 与卡片预览统一用 `ReticleFitCanvas`（`ReticleCanvas` 的 `zoom` 参数 + 自适应缩放，见「首页、准星库、设置、快捷控制（W8）」）。
- `ScButton` 变体：`Primary / Ghost / Tint / Quiet / Danger`（W8 新增 `Danger`：危险色底 + `inkOnBrand` 字，用于删除预设 / 清除本地数据确认按钮）。
- 触控热区（W10 / M5-05，PRD 6.4）：视觉尺寸按设计稿不变，可点击 / 可触摸区域经 Material3 `minimumInteractiveComponentSize()` 扩至 ≥48dp——`ScButton`（Md 52 / Sm 40 / Xs 32）、`ScIconButton`（44）、可点击 `ScChip`（34）、`ScNumberField`（44）、`ScSectionHeader` 文字链（行 34 → 48）、`ScSwitch`（56×44 / 50×44）；`ScSlider` 触控高 44 → 48dp（轨道 / 滑块视觉不变）。各页面点位（首页 / 准星库 / 编辑页 / 快捷控制 / 准星码 / 引导 / 权限页）同口径，清单见 `docs/W10_开发记录.md` §2.1。
- 字号倍率（W10 / M5-05）：1.3 倍系统字号下不截断——列表 / 卡片标题与提示文案 `maxLines = 2`，按钮 / 数值用 `widthIn(min)` / 高度用 `heightIn(min)`，卡片元信息行用 `FlowRow` 折行（§2.2）。

## 准星渲染用法（M1-01）

```kotlin
// 纯几何（dp，原点居中）：可单测、可缓存；窗口边长 = 2 × geometry.halfExtentDp + 抗锯齿留白
val geometry = CrosshairRenderer.computeGeometry(shape = ReticleShape.DOT_RING, params = reticleParams)

// 悬浮窗 View：Canvas 硬件加速；点 drawCircle / 圆环 drawArc / 线 drawLine，ANTI_ALIAS，先描边层再彩色层
CrosshairRenderer.draw(canvas, geometry, params, centerX = w / 2f, centerY = h / 2f, pxPerDp = density)

// Compose 预览（首页原型快捷预设）：映射 ReticlePrimitive → DrawScope（app 内 ReticleCanvas）
```

- `size` = 整体外接尺寸（含描边），彩色层外接半宽 `max(0.5, size/2 − outline)`；`gap` = 中心留空半径占彩色外接半宽的比例；`outline` 由彩色图元外扩（点 +o、环 / 线描边 +2o）；`rotation` 在 `draw` 中生效，`animation` 属 V1 未实现。各形状公式见 `docs/W2_开发记录.md`。

## 悬浮准星服务用法（M1-02 ~ M1-05、M2-01 ~ M2-04，W3–W6；心跳 W7）

```kotlin
// AppContainer 中持有唯一入口（与 OverlayService 同进程）
val controller: OverlayController = OverlayController(appContext)
val status: StateFlow<OverlayStatus> = controller.status   // running / paused / lastError / 时延 / 窗口位置 / 偏移比例 / 小窗状态与提交序号 / reticleVisible / menuOpen

// 开启（首帧形状 + 全部参数 + 偏移比例 + 小窗配置随 Intent 传入）；更新；停止
controller.start(
    content = OverlayContent(ReticleShape.DOT_RING, params),
    offsetXRatio = 0f, offsetYRatio = 0f,
    ball = BallConfig(visible = true, size = BallSize.MEDIUM, locked = false, xRatio = 0.38f, yRatio = -0.96f),
)
controller.update(OverlayContent(ReticleShape.CROSS, params.copy(size = 28)))   // 运行中实时生效；未运行为 no-op
controller.stop()

// 位置调整（M1-05）：进入后准星窗口临时可触摸（≥48dp 触控区、虚线引导环），拖动松手提交；归中清零偏移
controller.setPositionAdjustMode(true)   // 退出时恢复不可触摸
controller.recenter()

// 悬浮小窗（M2-01）：显示 / 隐藏、三档尺寸、锁定（禁止拖动）、按比例定位（均返回 false = 服务未运行）
controller.setBallVisible(true)
controller.setBallSize(BallSize.LARGE)
controller.setBallLocked(true)
controller.setBallPosition(0.38f, -0.96f)

// 小窗菜单 + 通知栏（M2-02 / M2-03）：推送「我的预设」、当前选中项与当前预设名（服务每次启动 / 重建后需重推）
controller.setPresetFeed(OverlayPresetFeed(presets = listOf(OverlayPreset(id, name, OverlayContent(shape, params))), activePresetId = id, activePresetName = name))
controller.setReticleVisible(false)
controller.menuEvents.collect { event -> /* ReticleVisibilityChanged / PresetSelected / BallHidden / StopRequested → 写回 DataStore */ }

// 操作反馈（M2-04）：小窗菜单动作振动开关（默认开；未运行时 no-op）
controller.setHapticsEnabled(settings.hapticsEnabled)

// 常驻通知快捷控制（M5-04，W8）：关闭后常驻通知改为精简文案、不显示动作按钮（前台服务仍保留低优先级通知）
controller.setNotificationControlsEnabled(settings.notificationEnabled)

// 通知栏可用性（M2-03）：ENABLED / APP_BLOCKED / CHANNEL_BLOCKED；不可用时首页横幅 → 系统通知设置
when (controller.notificationAccess()) {
    NotificationAccess.ENABLED -> Unit
    else -> startActivity(controller.notificationSettingsIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

// 权限：SYSTEM_ALERT_WINDOW 需用户授权，缺失时跳系统页
if (!controller.canDrawOverlays()) startActivity(controller.overlayPermissionIntent())
```

- 提交落盘（M1-05 / M2-01，W5 起进程级）：`AppContainer` 启动 `appScope.launchOverlayCommitPersistence(stateRepository, controller)`，观察到 `offsetCommitSeq` / `ballCommitSeq` 变化即把量化后的比例写回 `OverlayState`（`offsetXRatio / offsetYRatio / ballX / ballY`），任意页面与后台均生效。W7 起移除原一次性冷启动对账：`OverlayState.enabled` 只表达「用户希望准星开启」的意图，服务被系统清理 / 强制停止后由首页横幅「准星服务已停止 · 一键恢复」提示并重新应用当前预设启动（M4-03 / FR-05-02）。
- 服务心跳（M4-02，W7）：`OverlayService` 每次 `applyContent` 生效即记一次心跳，并每 15 秒把 `OverlayStatus.lastHeartbeatAtMs` 刷成 `SystemClock.elapsedRealtime()`（`onDestroy` 移除回调）；`OverlayHeartbeat.isFresh(now, last)`（60 秒内为新鲜）/ `label(now, last)`（`无心跳` / `刚刚 · 无异常` / `N 秒前` / `N 分钟前` / `N 小时前`）供「权限与保活自检」页展示。心跳只写进程内 `OverlayStatus`，不落盘、不唤醒。
- 小窗菜单（M2-02）：`BallMenuView` 自绘 300dp × 318dp 半透明卡片（显示准星开关、横向「我的预设」最多 4 套即点即换、编辑当前准星、位置调整 / 退出位置调整、打开 App、隐藏悬浮小窗、位置调整中显示归中、停止准星）；独立 overlay 窗口（`FLAG_NOT_FOCUSABLE | LAYOUT_IN_SCREEN | HARDWARE_ACCELERATED | WATCH_OUTSIDE_TOUCH`，不抢焦点、点外部继续穿透下层）；`OverlayWindowLayout.menuPosition` 水平对齐小窗中心、优先放小窗上方、放不下翻到下方、夹进安全区；菜单内任意触摸重置 5 秒自动收起；点菜单外空白 = `ACTION_OUTSIDE` 收起（小窗上 300ms 防重开）；拖动小窗（超过触控 slop 且未锁定）开始即收起菜单；旋转时跟随小窗重排；灭屏 / 停止 / 销毁均收起。小窗被隐藏（`ballVisible = false`）后重启服务不再显示，恢复入口待 M5-06 快捷控制页 / M5-04 设置（内部验证可用 `W4DebugActivity` 开关）。
- `:app` `AppContainer` 的进程级协程：首装写入（`PresetSeeder`）、预设资料推送（`presetRepository.presets` + `state.overlay.activePresetId` + `status.running` false→true 重推 → `controller.setPresetFeed`，菜单与通知栏共用）、操作反馈振动开关与常驻通知快捷控制开关推送（`settings.hapticsEnabled to settings.notificationEnabled` + `status.running` → `controller.setHapticsEnabled` / `controller.setNotificationControlsEnabled`，M2-04 / W8 M5-04）、菜单事件落盘（`enabled / activePresetId / ballVisible`）、提交落盘。
- 通知栏控制（M2-03）：常驻通知标题「当前准星名 · 运行中 / 已关闭」、正文随显隐 / 锁屏暂停变化、三个动作（开关 `ACTION_TOGGLE_RETICLE` / 下一套 `ACTION_NEXT_PRESET` / 打开 App）+ 点击通知回 App；动作走 `PendingIntent.getService` 回到 `OverlayService.onStartCommand`，生效后发 `OverlayMenuEvent` 由 App 侧落盘。「开关」= 小窗菜单「显示准星」（不停止服务 / 小窗）；「下一套」在「我的预设」循环（当前为官方模板或不在列表时从第一套开始），与小窗菜单点选共用 `selectPreset`。通知权限被拒（`NotificationAccess.APP_BLOCKED`）或渠道被关（`CHANNEL_BLOCKED`）时服务照常运行，首页 `LifecycleResumeEffect` 刷新并显示横幅「去开启」跳系统通知设置（FR-02-05）。W8 起「设置 → 常驻通知快捷控制」关闭后（`OverlayNotification.text(..., controlsEnabled = false)`）通知改为「准星运行中 / 通知栏快捷控制已关闭 · 可在 App 设置中重新开启」且不带动作按钮（点击通知本体仍回 App），残留的旧动作 Intent 被忽略。
- 操作反馈（M2-04）：`BallMenuView` 动作命中时按 `hapticsEnabled` 调 `performHapticFeedback(CONTEXT_CLICK)`（免 `VIBRATE` 权限、遵守系统触感总开关），服务动作生效后在「我的预设」行右侧显示 1.6 秒品牌色状态文案（`已切换 · 名称` / `已显示准星` / `已关闭准星` / `已进入位置调整` / `已退出位置调整` / `已归中`）；通知栏动作以标题 / 按钮文案即时更新作为反馈。

- 准星窗口：`TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_FOCUSABLE | NOT_TOUCHABLE | LAYOUT_IN_SCREEN | HARDWARE_ACCELERATED`，`gravity = TOP or START`，边长 `ceil((2 × geometry.halfExtentDp + 4dp) × density)`（包围盒 + 抗锯齿留白，不铺满）。
- 定位（`OverlayWindowLayout`，纯 Kotlin）：默认锚点 = `WindowMetrics.bounds` 几何中心；偏移 × 最短边比例；窗口中心优先夹在安全区（系统栏 + `displayCutout` inset）内，安全区放不下时退回显示区域。`onConfigurationChanged` 重新计算尺寸与位置（不重建窗口）。
- 位置调整（M1-05）：调整模式去掉 `NOT_TOUCHABLE` 并保证 ≥48dp 触控区（保持中心）；拖动每帧 `positionForCenter` + `updateViewLayout`（不重建窗口）；松手 / 归中把中心偏移**量化到 1dp** 再换算比例（`ratiosForCenter`），经 `OverlayStatus.offsetCommitSeq` 通知上层落盘（`:app` `PersistOverlayCommits` 写 `OverlayState.offsetXRatio / offsetYRatio`）。旋转时按比例还原（`centerForRatios`）。
- 悬浮小窗（M2-01，D10）：边长 48 / 60 / 72dp（小 / 中 / 大，默认中），`BALL_WINDOW_FLAGS` 可触摸不抢焦点；`FloatingBallView` 绘制圆角底板 + 当前准星预览 + 拖动手柄 + 锁定徽标，静置 3s 变淡到 40%（触碰恢复）；拖动松手 `snapBall` 吸附最近安全区边并量化比例记入 `OverlayState.ballX / ballY`（`ballCommitSeq`）；`AppSettings.ballSize / ballLocked` 持久化尺寸与锁定。
- 更新管线：参数 / 位置变化走 `updateViewLayout` 只改 `lp`，参数变化边长不变只 `invalidate()`；`ACTION_SCREEN_OFF` 隐藏暂停（准星与小窗），`SCREEN_ON`（未锁屏）/ `USER_PRESENT`（解锁）恢复；不持有 WakeLock；静止零重绘（小窗仅在触摸后有一次 3s 静置定时）。小米机实测调度 0.1–3 ms、绘制 18–57 ms。
- 前台服务：`specialUse` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`（声明在 `:core:overlay` Manifest，`exported=false`），低优先级渠道 `crosshair_running`「准星运行中」（`IMPORTANCE_LOW`，无振动 / 声音 / 角标），常驻通知见上文「通知栏控制」。
- 已知平台行为：HyperOS 会把准星 overlay 窗口 `alpha` 写成 0.8（显式 `alpha = 1f` 无效；小窗窗口未见）；MIUI「显示悬浮窗」是独立于 appops 的二道门——均见 `docs/W3_开发记录.md` §2.3 / §8。
- debug 真机验证面板（仅 debug）：`G2DebugActivity`（`adb shell am start -n com.sightcraft.app.debug/com.sightcraft.app.debug.G2DebugActivity`，7 形状与全参数巡览、窗口 / 时延回显）；`W4DebugActivity`（`...com.sightcraft.app.debug.W4DebugActivity`，位置调整 / 小窗 / 预设仓库 / 草稿 / 操作振动开关 / 通知栏访问状态）。

## 预设仓库与草稿用法（M3-01 / M3-06，W4）

```kotlin
// AppContainer 中持有唯一实例（基于 StateRepository 的原子读改写）
val presets: PresetRepository = container.presetRepository
val drafts: DraftRepository = container.draftRepository
val actions: PresetActions = container.presetActions   // 应用预设到悬浮准星

presets.presets.collect { list -> /* 按 sortOrder 排序的 内置 + 自定义 预设 */ }

when (val r = presets.create(name = "我的红点", shape = ReticleShape.DOT, params = params)) {
    is PresetResult.Success -> { /* r.value 已落盘 */ }
    is PresetResult.Failure -> showMessage(r.error.message)   // 如 LIMIT_REACHED「免费版最多保存 3 套自定义预设，升级 Pro 不限」
}
presets.update(id, name, shape, params); presets.rename(id, name); presets.duplicate(id); presets.delete(id)
presets.reorder(orderedIds)   // 必须恰好是全部预设 id 的一个排列，否则 INVALID_ORDER
presets.reorderCustom(orderedCustomIds)   // W8：只重排自定义预设（官方模板不参与），sortOrder 重写为 0..n-1；否则 INVALID_ORDER
presets.setActive(id)

when (actions.apply(preset)) {   // 记录 activePresetId；运行中实时更新（UPDATED_LIVE / SELECTED_ONLY）
    actions.ApplyOutcome.UPDATED_LIVE -> {}
    else -> {}
}
actions.applyAndEnable(preset)   // 未运行则带持久化偏移与小窗配置启动；无悬浮窗权限 → NEEDS_OVERLAY_PERMISSION

// 草稿（M3-06）：与预设同一 DataStore 文件，每次 save 原子落盘，杀进程后可恢复
drafts.save(presetId = presetId, name = name, shape = shape, params = params)
drafts.clear()
```

- 规则：名称 trim 后 1–16 个 **code point**；参数须在 `ReticleLimits.isWithinRange` 内；自定义预设免费上限 `ReticleLimits.MAX_FREE_PRESETS`（3，内置模板不计入，但复制内置得到的是自定义预设、计入上限）；内置模板只读（可复制 / 应用 / 参与排序）；删除被 `activePresetId` 引用的预设会一并清空当前预设，若草稿正对应它则一并清草稿。
- 错误以 `PresetError` 枚举给出（中文 `message` 可直接展示）。内置模板首装写入属 M3-02（W5）。
- 草稿触发时机（输入停顿防抖 / 恢复提示）由编辑器 UI（M5-03）决定；`PresetDraft` 存于 `PersistedState.draft`（`schemaVersion` 仍 1，纯增量字段）。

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
- 二维码离线识别（M3-05，`:core:data` `codec/QrCodeDecoder`，同一 ZXing Core 依赖）：

```kotlin
// 相机 NV21 帧的 Y 平面（rowStride 默认 = width）；相册图片先转 ARGB 像素再识别
val text: String? = QrCodeDecoder.decodeLuminance(luma, width, height, rowStride)
val text2: String? = QrCodeDecoder.decodeArgb(pixels, width, height)   // 透明像素按白底合成
```

- `decodeLuminance` 首次失败会自动做一次 3×3 均值模糊重试（屏幕截图 / 生成图的硬边界 ZXing 偶发误判）；高版本码（`newerVersion`）在导入预览里提示「部分新样式可能不生效」；码内 `position` 不导入（位置属设备本地设置）。

## 内置模板与首装写入（M3-02，W5）

```kotlin
// :core:model —— 12 套官方模板（isBuiltin，只读）+ 3 套首装推荐（PRD 15.1）
BuiltinTemplates.official      // 手游 6 / 端游 4 / 双端 2，PRO 标记 5 套（MVP 不拦截）
BuiltinTemplates.recommended   // recommend-dot-ring / recommend-cross / recommend-ring
BuiltinTemplates.find(id) ?: BuiltinTemplates.findByName(name)   // 按 id / 名称查模板
BuiltinTemplates.matchingDescription(id, name, shape, params)    // 仅当内容（shape + params）仍与模板一致才返回模板描述，否则 null（W6）
ReticleShape.DOT_RING.label    // 点 + 环（菜单 / 卡片共用中文名）

// :core:data —— AppContainer 启动时调用（幂等：仅 seedVersion < SEED_VERSION 时写一次）
PresetSeeder(stateRepository).seedIfNeeded()
```

- `PersistedState.seedVersion`（默认 0，schemaVersion 仍 1）：写入一次后即置为 `BuiltinTemplates.SEED_VERSION`（1），之后删除 / 修改推荐预设不会在下次启动被写回；`activePresetId` 为空时默认指向「红点圈」（`recommend-dot-ring`）。
- 推荐 3 套是「我的预设」（`isBuiltin = false`，可编辑、占免费 3 套上限）；官方 12 套为只读模板（`isBuiltin = true`，不计上限）。模板名称 / 分类 / 平台 / 大小来自设计稿，粗细 / 描边 / 留空为按图形比例的占位参数（Q2 待产品正式内容替换 `BuiltinTemplates.kt`）。

## 准星码导出页、二维码与分享卡片（M3-04 / M3-07，W5）

```kotlin
// 二维码离线生成（:core:data codec/QrCodeEncoder，ZXing Core 3.4.1，纠错 M，静区 4 模块，模块整数对齐）
val qr: Matrix? = QrCodeEncoder.encode(text = crossCode, sizePx = 512)   // ARGB 像素矩阵；空串 / 超容量返回 null

// 分享卡片（:app share/ShareCardRenderer，Canvas 1080×1350）
val bitmap = ShareCardRenderer.render(
    ShareCardRenderer.Input(presetName, shape, params, subtitle = "点 + 环 · 竞技通用", code, serial = "NO. 3187", badge = "预设 01"),
)
// 保存（API 29+ MediaStore → Pictures/SightCraft，无存储 / 媒体权限；API 26–28 存应用专属 Pictures 目录）
val save = ShareCardStore.saveToGallery(context, bitmap, ShareCardStore.fileName(name, now))
// 系统分享（FileProvider cacheDir/share → ACTION_SEND + createChooser）
context.startActivity(ShareCardStore.shareIntent(context, ShareCardStore.writeShareFile(context, bitmap, fileName)))
```

- 导出页（`com.sightcraft.app.code.CodeExportRoute`）：首页右上角二维码按钮进入；票券式准星码卡片（渐变 + 橙色柔光 + 虚线缺口票根）+ 188dp 二维码 + `CrossCode` 文本 + 「复制准星码」（ClipboardManager）+ 「分享卡片」（后台生成 → `ScBottomSheet(skipPartiallyExpanded = true)` 预览 → 保存图片 / 系统分享）；第二 Tab「导入准星码」为 M3-05（W6）`CodeImportTab`（见下）。票券编号 `NO. xxxx` = `CRC16-CCITT(code UTF-8) % 10000`，同一码值稳定。
- 分享卡片水印固定开启（`watermark = false` 为 V1 Pro 去水印预留）。Android 8–9 无存储权限，卡片存到 `getExternalFilesDir(Pictures)/SightCraft`，弹层提示实际路径。
- 新增依赖 `com.google.zxing:core:3.4.1`（PRD 8.1 指定「二维码 ZXing Core（离线生成与识别）」；纯 Java、离线、无权限）；Manifest 新增 `androidx.core.content.FileProvider`（`${applicationId}.fileprovider`，`exported=false`，`res/xml/file_paths.xml` 仅暴露 `cache/share/`）。W5 不新增权限。
- 埋点（`com.sightcraft.app.analytics.Analytics`，D8 待拍板）：仅内存环形缓冲（50 条）+ logcat `SightCraftAnalytics`，不落盘不联网。`preset_export { method = qr | copy | share, result = ok | fail }`；`crosscode_import { method = paste | scan | album, result = ok | fail }`（W6）。

## 导入准星码（M3-05，W6）

- 入口：准星码页「导入准星码」Tab（`com.sightcraft.app.code.CodeImportScreen` 的 `CodeImportTab`）。三条来源统一走 `CrossCode.decode` → **先预览确认，不直接落库**：
  1. **粘贴**：等宽输入框（上限 1024，计数 `n / 1024`）+「粘贴」读 `ClipboardManager` 文本 + 底部「解析并预览」；剪贴板为空提示「剪贴板里没有可粘贴的文本」；失败显示 `CrossCode` 给出的明确原因（非准星码 / 截断 / 校验失败 / 参数越界等）。
  2. **扫码**：点「也可以直接扫码」→ 运行时申请 `CAMERA`（仅此时，D2）→ 全屏 `QrScannerDialog`（平台 `android.hardware.Camera` + `SurfaceView`，NV21 只取 Y 平面在 `HandlerThread` 上识别，1280×960 / 连续对焦 / 未识别隔 120ms 再取帧；关闭即释放相机）。拒绝权限仍可用粘贴 / 相册；二次拒绝提示去系统设置。
  3. **相册识别**：系统 Photo Picker（`PickVisualMedia`，**免存储 / 媒体权限**）→ `ImportImageDecoder.decodeQr`（`inSampleSize` + 最长边 ≤1600 → `QrCodeDecoder.decodeArgb`）；未识别到提示换一张更清晰的准星码截图。
- **解析预览弹层**：124dp 真实几何预览 + 名称 + 形状 / 大小 / 粗细 / 描边 / 间隙 / 不透明度 / 颜色标签；`v > 1` 提示「该准星码版本较新（vN）…部分新样式可能不生效」；码内位置偏移不导入并说明；按钮「仅保存」（新建自定义预设，不切换当前）/「保存并启用」（`PresetActions.applyAndEnable`，按 `UPDATED_LIVE / STARTED / SELECTED_ONLY / NEEDS_OVERLAY_PERMISSION` 给出结果横幅；无悬浮窗权限时跳授权页）。
- **不覆盖现有预设**：新建自定义预设；免费 3 套上限已满（`PresetError.LIMIT_REACHED`）时进入覆盖模式，列出已有自定义预设（官方只读模板不在列表）由用户点选「覆盖此预设」（`PresetRepository.update`）或取消。
- 副标题 / 描述使用 `BuiltinTemplates.matchingDescription`（内容与模板一致才沿用模板描述，覆盖 / 改名后显示「形状 · 自定义预设」）。

## 导航、占位页与编辑页路由（W5–W9）

- `MainActivity` 路由（W8 起 12 项）：`AppRoute.Splash / Onboarding / Permission / Home / Presets / Training / Tools / Profile / Settings / QuickControls / Code / Editor`（`MutableStateFlow`，`onSaveInstanceState` 保存，旋转等配置变更后保持当前页）；冷启动 `route = routeFromIntent(intent) ?: AppRoute.Splash`（小窗菜单 / 通知的 `OverlayService.EXTRA_OPEN_ROUTE` 直达仍优先于启动页）；`onNewIntent`（`singleTop`）`route = routeFromIntent(intent) ?: AppRoute.Home` 并记暖启动 `app_open`。W9 起编辑页目标 `editorTarget`（目标预设 id，null = 当前生效预设）与返回目标 `editorBackTo` 为 Activity 级 `StateFlow`（`sightcraft.editor.target / sightcraft.editor.back` 随实例状态保存恢复）；冷启动 / `onNewIntent` 的 `AppRoute.Editor`（小窗菜单「编辑当前准星」）置 `editorTarget = null, editorBackTo = Home`。
- 返回键：启动页不拦截；引导页内回到上一屏；权限页由页内 `BackHandler` 回到引导第 3 屏或「我的」；准星库「官方模板」分段由页内 `BackHandler` 先回到「我的预设」；设置 / 快捷控制由页内 `BackHandler` 回到「我的」（快捷控制「完成」回首页）；编辑页内 `BackHandler` 先执行退出逻辑（保存草稿 / 撤销试穿 / 退出位置调整）再回 `editorBackTo`（首页 / 准星库）；`MainActivity` 兜底：准星码页按 `codeBackTo`（首页 / 我的 / 准星库）、编辑页按 `editorBackTo`，其余非首页页面回首页。
- 首启判断与引导：`SplashRoute` 进入即读 `AppSettings.onboardingCompleted` → **已完成进首页（W10 起不再等待启动页停留，AC-01 冷启动 ≤1.5s）**；未完成（首启）→ 停留在品牌启动页 1.4 秒或轻触任意处 → `OnboardingRoute` 3 屏 → 第 3 屏「开启悬浮层」进 `PermissionRoute(fromOnboarding = true)`。置 `onboardingCompleted = true` 的出口：引导「跳过」、权限页「稍后再说 / 完成」、权限页「开启悬浮层」成功启动服务；清除数据（`pm clear` 或「设置 → 清除本地数据」）后回到启动页 / 首启引导（AC-12）。`AppSettings` W7 新增 `onboardingCompleted` / `ballCoachSeen`（默认 false）。第 3 屏正文下方 W8 新增游戏协议提示（AC-13：「部分游戏可能对第三方悬浮窗有检测或限制，请遵守所游玩游戏的用户协议；本产品不保证任何游戏内的显示效果。」）。
- 底部 5 Tab（M5-07，W6；W7 起「我的」为正式页；W8 起首页 / 准星库为正式页）：`ScTab.toRoute()`；首页 = `HomeRoute`；准星库 = `LibraryRoute`（`library/LibraryScreen.kt`，分段「我的预设 / 官方模板」，分段状态 `libraryTabName` 在 `MainActivity` 保存；首页「管理 / 新建预设」→ 我的预设，「精选模板 / 全部 12 套」→ 官方模板；底部 Tab 点击先回到「我的预设」）；我的 = `ProfileRoute`（`profile/ProfileScreen.kt`：离线玩家卡 + 我的准星套数、Pro 横幅（V2）、偏好与工具（游戏库 / 深色模式 / 模板广场为 Toast 占位，快捷控制 → `QuickControlsRoute`，权限与保活自检 → `PermissionRoute(fromOnboarding = false)`，准星码导入导出 → 准星码页）、设置齿轮 → `SettingsRoute`、页脚、`ScTabBar`）；训练 / 工具仍为 `ComingSoonScreen`（`ComingSoonPages.specFor(tab)`：按 D7 标「即将上线 · V1 版本」）。
- 准星码页「导入准星码」Tab 可从准星库 `ImportCard` 直达（`CodeExportRoute(initialTab = 1)`）；首页 /「我的」进入落「导出分享」Tab。
- 编辑页（W9 / M5-03）：`com.sightcraft.app.editor.ReticleEditorRoute(container, presetId, onBack, onApplied)` 正式替换 W5 过渡页 `EditorStubScreen`（已删除）；首页「编辑」、准星库「编辑 / 新建 / 复制 / 复制并编辑」传目标预设 id，小窗菜单「编辑当前准星」传 null（当前生效预设）；「应用并开启」成功直接回首页（见下节「准星编辑页、异常恢复与存储提示」）。

## 启动页、首启引导、权限与保活、我的（M4-01 / M4-02 / M4-03 / M5-04，W7）

- **启动页**（`com.sightcraft.app.onboarding.SplashRoute` / `SplashScreen`，`design/splash.html`）：渐变底 + 遮罩网格 + 橙色柔光 + 双向旋转虚线轨道 + 橙色准星标 + 「准星工坊 / SIGHTCRAFT / 把准星，调成你的样子。」；`SPLASH_DURATION_MS = 1_400L` 或轻触任意处 → `onDecided(onboardingCompleted)`；W10 起该停留**仅首启**生效（未完成引导才等待），已完成引导的日常冷启动读完本地状态直接进首页（启动页仅作冷启动首帧占位），并记 `first_screen_ready { screen = home | onboarding, since_process_start_ms }`（距进程启动毫秒数，每进程一次）。冷启动 `onCreate` 记 `app_open { launch_type = cold, first_open, version }`（每进程一次；旋转重建不重记）。
- **首启引导 3 屏**（`OnboardingRoute` / `OnboardingScreen`，`design/onboarding*.html`）：第 1 屏 `ObArtA` 准星构成插画；第 2 屏 `ObArtB` 实时可调预览（大小 12–48 dp、粗细 1–8 dp 整数、4 色板，`ReticleCanvas` 122dp，`rememberSaveable`）；第 3 屏 `ObArtC` 悬浮场景（「仅显示准星 · 不读取画面」）。每屏曝光 / 下一步 / 跳过记 `onboarding_step { step, action }`；「跳过」与第 3 屏「稍后再说」→ `onboardingCompleted = true` → 首页；「开启悬浮层」→ 权限与保活页。
- **权限与保活页**（`com.sightcraft.app.permission.PermissionRoute` / `PermissionScreen` + `PermissionChecks`，`design/permission.html`）：
  1. 顶部状态卡「悬浮层已就绪 / 悬浮层已暂停」；
  2. 「核心权限」3 项开关：显示在其他应用上层（只读展示 `canDrawOverlays`，点开关跳系统授权页）、忽略电池优化（`PermissionChecks.isIgnoringBatteryOptimizations`；开 → `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` + `package:`，失败回退电池优化列表；关 → 电池优化列表；**仅用户点开关时触发，无循环弹窗**）、通知权限（Android 13+ 首次点开 → `RequestPermission(POST_NOTIFICATIONS)` 运行时弹窗；其余跳系统通知设置）；
  3. 「后台保活自检」4 行：前台服务（运行中 / 未运行）、悬浮窗通道（已连接 / 未授权）、最近一次心跳（`OverlayHeartbeat.label` 每秒刷新）、自启动权限（`未设置 · 可选` 常量说明）；「重新检测」约 0.9 秒后给出「检测完成：3 项正常，自启动为可选项 / 悬浮层开关已关闭，请重新打开 / 还有 N 项未开启」；
  4. 隐私说明卡 + 引导进入时的底部栏「稍后再说 / 开启悬浮层」（已授权直接 `applyAndEnable` 默认预设「红点圈」并回首页；未授权去系统授权页，返回已授权则自动开启）。
  从系统授权页返回前台（`LifecycleResumeEffect` + `pending`）记 `permission_grant_result { permission = overlay | battery | notification, granted }`。
- **回前台自检与首页横幅**（`HomeRoute` + `HomeScreen.HomeNotice`，M4-03；W8 迁入正式首页 `HomeScreen.kt`）：`LifecycleResumeEffect` 刷新 `canDrawOverlays` / `notificationAccess`；Hero 上方按序显示：悬浮窗权限被回收 →「悬浮窗权限已关闭 · 去授权」；服务已停止（`enabled && !running`）→「准星服务已停止 · 一键恢复」（重新应用当前预设 → 推荐红点圈 → 第一套自定义 → 第一套并 `applyAndEnable`）；通知不可用（W6）→「去开启」。
- **小窗首次使用提示**（`AppSettings.ballCoachSeen`）：服务首次运行且未看过 → `ScBottomSheet`「悬浮小窗使用提示 / 拖动悬浮小窗可移动，点击可快速开关 / 知道了」，关闭即写 `ballCoachSeen = true`，只显示一次。
- 埋点（`Analytics`，D8 待拍板；仍仅内存 50 条 + logcat）：`app_open { launch_type = cold | warm, first_open, version }`、`onboarding_step { step = 1..3, action = view | next | skip }`、`permission_grant_result { permission = overlay | battery | notification, granted = true | false }`（W7 新增）。

## 首页、准星库、设置、快捷控制（M5-01 / M5-02 / M5-04 / M5-06，W8）

- **正式首页**（`com.sightcraft.app.home.HomeScreen` `HomeContent` + `HomeRoute`，`design/home.html`；替换 W2 原型 `HomePrototypeScreen.kt`）：品牌栏（`BrandMark` + 准星码按钮）→（可选）W6 / W7 横幅 → Hero（状态点 + 名称 `Ellipsis` + 副标题 + 开关 / 已开启 · 已关闭；光学测试台 `HeroStageCorners` + `HeroStageInstrument` + `ReticleFitCanvas` 92dp maxZoom 5×，柔光取预设颜色；「和平精英 · 手游」胶囊 → Toast「游戏库将在 V1 版本提供」；「编辑」→ 编辑过渡页；读数 大小 / 粗细 / 描边）→ 快捷预设 3 格（仅「我的预设」`isBuiltin = false` 取前 3；选中格高亮；不足 3 格补「新建预设」虚线格 → 准星库「我的预设」；「管理」同）→ 精选模板 2 卡（`BuiltinTemplates.official` 的「极光双环」编辑精选 Brand /「夜航四角」PRO Warn + 平台标签与真实几何预览；「全部 12 套」→ 准星库「官方模板」）→ `ScTabBar`。`HomeUiState.activePreset` 为当前生效预设（可为官方模板，按 `activePresetId` → 红点圈 → 第一套自定义 → 第一套解析）。`home/HomeArtwork.kt` 提供 `BrandMark` / `HeroStageCorners` / `HeroStageInstrument` / `Modifier.reticleCanvasBackdrop(gridStep, gridAlpha)`；`ReticleCanvas(..., zoom)` + `ReticleFitCanvas(shape, params, outerDiameter, modifier, maxZoom = 3.2f)`（`RETICLE_FIT_MIN_ZOOM = 0.1f`）自适应缩放预览。
- **准星库**（`com.sightcraft.app.library.LibraryRoute` / `LibraryScreen` + `LibrarySheets`，`design/presets.html` / `design/templates.html`）：分段 `LibraryTab.My`（「我的预设」）/ `LibraryTab.Official`（「官方模板」，全屏子页，返回先回「我的预设」）。
  - 我的预设：页头「准星库」+ 副标 + 橙色「+」（新建准星）；2 列 `MyPresetCard`（`reticleCanvasBackdrop` 网格底 + `ReticleFitCanvas` 104dp + 中线 + 名称 /「形状 · N dp」+ 铅笔 → 编辑页；使用中品牌色描边 + `ActiveBadge`；平台标签取 `BuiltinTemplates.find(preset.id)?.platform`，仅首装三套显示）+ `NewPresetCard` + `ImportCard`（→ 准星码页导入 Tab）+ 说明「免费版可保存 3 套自定义预设 · 长按卡片可重命名与复制」；空态文案。
  - 交互：点按 `presetActions.apply`（Toast「已应用「X」」/「已选中「X」，开启准星后生效」）；长按 `PresetActionsSheet`（应用 / 应用并开启 / 编辑 / 重命名 / 复制 / 调整顺序 / 删除）；`RenamePresetSheet`（16 字符计数、行内错误）；`DeletePresetSheet`（使用中追加提示；删当前预设后 `apply` 列表第一套并 Toast「已删除「X」，已切换到「Y」」）；`duplicate` 满额 Toast「免费版最多保存 3 套自定义预设，升级 Pro 不限」；新建 `nextNewPresetName`（「新准星 / 新准星 N」）+ `DOT_RING` 默认参数 → 应用 → 进编辑页；`ReorderPresetsSheet` 上移 / 下移 → `repo.reorderCustom(ids)` 即时落盘（首页快捷预设同步）。
  - 官方模板：说明「12 套官方调校 · 手游 6 / 端游 4 / 双端 2」+ `filter.countLabel`（「ALL 12」/「手游 8」…）；`TemplateFilter` 8 项筛选条（全部 / 手游 / 端游 / 竞技 / 狙击 / 大逃杀 / 主播 / 高对比；平台筛选含双端：手游 8 / 端游 6）；`TemplateCard`（免费 / 可试用 + PRO 徽标，`ReticleFitCanvas` 92dp，「分类 · 平台 · N dp」）；空态「这个筛选下暂时没有模板。」；页脚 3 行（第 3 行「PRO 模板在 MVP 阶段免费试用」）；`TemplateDetailSheet`（预览 + 参数 + 应用 / 应用并开启 / 保存到我的预设 / 复制并编辑 + 只读说明）。
- **设置**（`com.sightcraft.app.settings.SettingsRoute` / `SettingsScreen`，从「我的」齿轮进入）：通知与反馈（常驻通知快捷控制 `notificationEnabled` → `controller.setNotificationControlsEnabled`，开启但通知不可用时显示告警行跳系统通知设置；操作反馈振动 `hapticsEnabled`）、悬浮层（悬浮小窗 `ballVisible` + 运行中 `setBallVisible`；快捷控制 → `QuickControlsRoute`）、隐私与关于（`PrivacySheet` 隐私政策与权限说明：本地优先声明 / 权限用途 5 项（覆盖 6 项权限）/ 我们不使用的能力 / 撤回同意；`AboutSheet` 版本 + 游戏协议提示（PRD 11.2）+ ZXing Core 声明；`ClearDataSheet` 清除本地数据：`controller.stop()` → `stateRepository.update { PersistedState() }` → 删 `cache/share` → `presetSeeder.seedIfNeeded()` → Toast「已清除本地数据」→ 回首启引导）。
- **快捷控制**（`com.sightcraft.app.quick.QuickControlsRoute` / `QuickControlsScreen`，`design/quick-controls.html`，从「我的 → 快捷控制」或「设置 → 快捷控制」进入；「完成」回首页）：页内实时预览 `QuickPreview`（`SunsetWorld` 暮色场景 Canvas + 网格 + `LIVE · 实时预览` + 世界层准星 `ReticleFitCanvas` 42dp（`!hidden && 运行中且准星开`）+ 悬浮小窗预览（按 `ballSize` 48 / 60 / 72dp，锁定橙色描边 + 锁徽标；未锁定可 `detectDragGestures` 拖动，仅预览层））；状态条五态（`悬浮层正在运行 · 固定位置|可自由拖动 / OVERLAY · ON`、`仅显示准星 · 悬浮小窗已关闭 / OVERLAY · RETICLE ONLY`、`悬浮层已隐藏 · 可在通知栏恢复 / OVERLAY · OFF`、`悬浮层未运行 · 打开「显示准星」启动 / OVERLAY · OFF`、`小窗与准星均已关闭 / OVERLAY · STANDBY`）；4 开关：悬浮小窗（`ballVisible` + `setBallVisible`）、显示准星（运行中 `setReticleVisible` + 落盘 `enabled`；未运行 `applyAndEnable`）、固定小窗位置（`ballLocked` + `setBallLocked`）、置顶显示（恒开，点按 Toast「悬浮层始终位于最上层，无法关闭」）；准星透明度 `ScSlider(20f..100f, steps = 79)`（仅自定义预设可调：拖动中 `controller.update` 实时生效、松手 `presetRepository.update` 落盘；官方模板 / 无预设禁用 + 「官方模板只读 · 复制为我的预设后可调透明度」）；小窗尺寸 小 / 中 / 大（`ballSize` + `setBallSize`）；底部「显示悬浮窗 / 隐藏悬浮窗」（隐藏 = `setReticleVisible(false) + setBallVisible(false)` 并落盘 `enabled = false, ballVisible = false`）+「完成」。

## 准星编辑页、异常恢复与存储提示（M5-03 / M4-04，W9）

- **准星编辑页**（`com.sightcraft.app.editor.ReticleEditorRoute` / `ReticleEditorScreen`，`design/editor.html`；替换并删除 `EditorStubScreen`）：
  - `ReticleEditorRoute(container, presetId, onBack, onApplied)`：目标解析 = 指定 id → `activePresetId` → `defaultRecommendedId` → 第一套自定义 → 第一套；`key(target.id)` 重建编辑状态；`EditorScreen(container, initialPreset, initialDraft, onBack, onApplied)`。
  - 状态：`baseline` / `targetId` / `name` / `shape` / `params` / `sceneName`（`rememberSaveable`）/ `pendingDraft`；`edited = name != baseline.name || shape != baseline.shape || params != baseline.params`；名称 `limitNameLength` 按码点截 16；`EditorScene { Dark 暗场, Light 明场, Busy 杂景, Solid 纯色 }`；`EditorParam`（大小 8..200 / 粗细 1..20 / 描边 0..6 / 中心留空 0..50 / 透明度 20..100 → `ReticleLimits`，`ReticleParams.valueOf / withValue`）。
  - 副作用：进入时清「属于本预设且 `draft.matchesSaved(baseline)`」的旧草稿（`DraftRepository.clearIfOwnedBy`）；运行中**试穿** `LaunchedEffect(shape, params, running) → controller.update(OverlayContent(shape, params))`；**自动草稿** `LaunchedEffect(edited, name, shape, params, pendingDraft, targetId)`：`pendingDraft != null` 不写，`edited` → `delay(500)` → `draftRepository.save(...)`，否则 `clearIfOwnedBy(targetId)`；**退出 `exitEditor()`**：退出位置调整 → 存 / 清草稿 → 运行中把 `activePresetId` 对应预设重新 `controller.update`（撤销试穿）→ `onBack()`；**重置**回 `baseline` 已保存值 + Toast「已重置为「X」的已保存值」。
  - 保存：`saveCurrent()` = 官方模板 `create`（副本，受 3 套上限）/ 自定义 `update` → 成功切 `targetId / baseline / name`、清草稿；失败长 Toast 仓库文案并停留。「保存预设」：官方模板「官方模板只读，已存为我的预设「X」」/ 自定义「已保存「X」」。「应用并开启」：`baseline.isBuiltin && !edited` 直接应用模板本身；否则先保存再 `presetActions.applyAndEnable` → `STARTED / UPDATED_LIVE` Toast「已应用并开启「X」」→ `onApplied()` 回首页；`NEEDS_OVERLAY_PERMISSION` → 提示 + 跳授权页 → 回首页。
  - 界面：`PreviewStage`（206dp，四场景 `editorStageBackground` + 椭圆网格 `EllipticalGradient` + `cssLinearBrush` + `ReticlePreview` 188dp `ReticleFitCanvas` maxZoom 2.2×（`Modifier.blur(9.dp)` 柔光层 API 31+）+ `SceneSwitcher` 44dp 四段 + 「● 放大预览 2.2×」）、`NameRow`（16 码点 + `ScPlatformTag` + 只读说明）、`ShapeSection`（7 块 `ShapeButton` + `ShapeGlyph` Canvas，序号 ≥ 3 自动滚动）、`ColorSection`（8 色板 + 自定义色块）、`CustomColorSheet`（6 位 HEX 过滤 / 校验 / 危险提示 / 确定禁用）、`ParamsCard`（`ParamRow` = `ScNumberField` + `ScSlider`）、`PositionAdjustCard`（进入 / 退出 / 归中；未运行 / 未授权提示）、`EditorBottomBar`（渐变底，「保存预设」116dp +「应用并开启」，`saving / exiting` 禁用）、`DraftRestoreSheet`（恢复 / 丢弃）。
- **异常恢复**（`:core:overlay` `OverlayRecovery` + `OverlayGuard` + `OverlayService` + `OverlayController`；`:app` `SightCraftApplication` + `AppContainer`）：
  - `OverlayExitReason`：E-101 `OVERLAY_ADD_FAILED` / E-102 `BALL_ADD_FAILED` / E-201 `CRASH` / E-202 `KILLED`（无记录推断）/ E-203 `RATE_LIMITED` / E-204 `DESTROYED`，`fromCode(code)` 反查；`ExitRecord(reason, atMs, shape)`；`OverlayRecovery.canAutoRestart(nowMs, lastAutoRestartMs)`（`AUTO_RESTART_WINDOW_MS = 60_000L`，首次 / 时钟回拨允许，其余须满 60s）、`describe(reason)` =「原因码 E-xxx · 文案」（null 按 E-202）、`RECOVERY_TITLE = "准星服务已停止"`、`RECOVERY_ACTION_LABEL = "一键重启"`。
  - `OverlayGuard`（SharedPreferences `sightcraft_overlay_guard`，崩溃记录器需同步写：`recordExit` 用 `commit()`）：`saveLaunch(content, offsetXRatio, offsetYRatio, ball): SavedLaunch`、`launch()`、`clearLaunch()`、`recordExit / lastExit / clearExit`、`lastAutoRestartAtMs / markAutoRestart`。
  - `OverlayService`：`applyContent` 每次写 `saveLaunch`；`ACTION_START` / `applySavedLaunch` 清退出记录；`ACTION_RESTART`（恢复通知动作）按 `guard.launch()` 恢复（不限频；无记录则停止）；`START_STICKY` 空 intent 全新进程 → `guard.launch()`：无限频超限检查失败时 `recordExit(RATE_LIMITED)` + 停止，否则 `markAutoRestart` + 恢复；`prepareExplicitStop()`（`OverlayController.stop()` 先调）或小窗菜单「停止准星」→ `onDestroy` `clearLaunch() + clearExit()`；否则 `lastContent != null` → `recordExit(DESTROYED)`；`addView` 失败 → `recordExit(E-101 / E-102)` + `OverlayStatus.lastErrorCode`；`ensureChannel(context)` companion。
  - `OverlayController`：`lastExit()`；`showRecoveryNotification(reason?)`（通知 id **1002**，渠道 `CHANNEL_ID`，动作「一键重启」→ `PendingIntent.getForegroundService(ACTION_RESTART)`，点击回 App）；`cancelRecoveryNotification()`。
  - `SightCraftApplication`：未捕获异常处理器包装（`installOverlayCrashRecorder`）→ 服务运行中记 E-201 + `Analytics.record("overlay_crash", { error_code, preset_shape })` 后交还原处理器。`AppContainer` 恢复通知观察：`combine(overlay.enabled, status.running)` → `running || !enabled` 撤销通知；否则 `delay(600ms)` 后 `showRecoveryNotification(lastExit()?.reason)`（`RECOVERY_NOTIFY_DEBOUNCE_MS = 600L`）。`HomeRoute` 服务停止横幅 `detail = OverlayRecovery.describe(exitReason)`（按钮「一键恢复」）。
- **存储提示与电池白名单行**：`MainActivity` 观察 `stateRepository.storageNotice` → Toast「本地数据读取失败，已恢复默认配置」（LONG）+ `acknowledgeStorageNotice()`（根因 / 默认回退见「数据层用法」）；`SettingsScreen` 悬浮层组「电池优化白名单」行（`PermissionChecks.isIgnoringBatteryOptimizations` + `LifecycleResumeEffect` 刷新；已加入 → `batteryOptimizationSettingsIntent()`；未加入（`colors.warn`）→ `batteryOptimizationRequestIntent()`，失败回退列表；均失败 Toast「无法打开电池优化设置，请手动设置」）。
- **快捷控制页（W9 收尾）**：`QuickControlsScreen.kt` 无代码变更；W9 走查未运行态「显示准星 / 显示悬浮窗」→ `applyAndEnable` 启动、透明度 / 尺寸 / 锁定 / 显隐与编辑页、异常恢复的联调（见 `docs/W9_开发记录.md` §4、§10.2）。

## 红线（改代码前先读）

- 不读取 / 注入 / 修改游戏内存、文件、进程；不截屏录屏、不对屏幕画面做图像识别；不模拟点击 / 按键 / 手势；不提供自瞄、透视、压枪宏、无后坐力；不 root / 越狱 / Hook。唯一的图像识别是 M3-05 导入准星码：只处理用户主动粘贴的文本、Photo Picker 选中的图片，或扫码页相机实时取景帧中的 **QR 二维码**，只取准星码文本，不截屏、不常驻相机（扫码页关闭即释放）。
- 不申请：无障碍服务、设备管理员、MediaProjection、读取应用列表、麦克风、位置、通讯录、短信、通话记录、存储 / 媒体。CAMERA 仅「扫码导入准星码」时按需申请、可拒绝（D2）；相册识别用系统 Photo Picker；操作反馈振动用 `View.performHapticFeedback`（不需要 `VIBRATE`）；扫码用平台 `android.hardware.Camera`（不引入 CameraX）；`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 仅在「权限与保活自检」页由用户点开关时请求加入电池优化白名单（W7，PRD 6.3 可选；不强制、不循环弹窗，不申请网络 / 自启动等任何其它能力）。
- `app/src/main/AndroidManifest.xml` 当前声明 **6 项**权限：W3（M1-02 / M1-03）按 PRD 6.3 回写版新增的 4 项 `SYSTEM_ALERT_WINDOW`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`POST_NOTIFICATIONS`（悬浮准星的前台服务与常驻通知）+ W6（M3-05）按 PRD 6.3 / D2 新增 `CAMERA`（仅扫码时按需申请；`uses-feature android.hardware.camera / camera.autofocus` 均 `required=false`）+ W7（M4-02）按 PRD 6.3 新增 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`（仅「权限与保活自检」页电池优化开关触发）。W5 新增 `androidx.core.content.FileProvider`（`exported=false`，`cache/share/`）与依赖 `com.google.zxing:core:3.4.1`（PRD 8.1 指定，纯 Java / 离线 / 无权限）；W6、W7、W8、W9 无新增依赖、无新增权限（W9 新增应用私有 SharedPreferences `sightcraft_overlay_guard`，保存启动内容 / 最近退出原因 / 自动重启时间，用于 M4-04 异常恢复，不涉及任何权限）。新增权限或 SDK 需产品 + 研发负责人双签，并同步更新 PRD 6.3 权限表、隐私政策与 AC-10（W3 4 项回写待办见 `docs/W3_开发记录.md` §5；zxing-core 与 CAMERA 的双签补记见 `docs/W6_开发记录.md` §9；`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 见 `docs/W7_开发记录.md` §12）。服务 `OverlayService` 声明在 `:core:overlay` Manifest（`exported=false`，`foregroundServiceType="specialUse"` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`）。
- 说明：debug APK 的 merged manifest 会由 `androidx.core` 自动注入一条 `com.sightcraft.app.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`（应用自签名的 signature 级权限，供 `registerReceiver(RECEIVER_NOT_EXPORTED)` 在 Android 13 以下使用），**不是系统权限、不涉及用户授权**；AC-10 的 Manifest 核查以此口径为准。
- 全部能力仅限：视觉覆盖（悬浮窗）+ 独立训练（App 内小游戏）+ 本地离线计算与分享。

## 许可证

本项目为 **YimoLab 的专有财产，保留所有权利**（详见根目录 `LICENSE`）。未经书面许可，不得复制、分发、修改或用于商业用途；仓库公开展示不构成任何许可。

## W10 进度（2026-12-30）

| 项 | 状态 | 说明 |
|---|---|---|
| M5-05 收口 | ✅ 完成 | **48dp 触控热区**（PRD 6.4）：视觉尺寸按设计稿不变，`minimumInteractiveComponentSize()` 扩热区——`:core:designsystem` `ScButton`（Md 52 / Sm 40 / Xs 32）/ `ScIconButton`（44）/ 可点击 `ScChip`（34）/ `ScNumberField`（44）/ `ScSectionHeader` 文字链（行 34 → 48）/ `ScSwitch`（56×44 / 50×44），`ScSlider` 触控高 44 → 48dp；`:app` 首页 Hero 胶囊、准星库分段 / 筛选 / 铅笔（28dp 视觉放进 48dp 盒）/ 排序箭头、编辑页重置 / 场景切换 / 色板、快捷控制完成 / 小窗尺寸、准星码分段（`minimumInteractiveComponentSize()` 外层 + `.height(44.dp)` 视觉，与准星库分段同构）、导入粘贴行、引导跳过 / 上一步、权限页完成。**1.3 倍字号** 10 处修复：首页横幅与快捷预设格（`maxLines = 2`、`heightIn(min = 82)`）、准星库我的预设 / 官方模板卡片（名称 2 行、元信息 `FlowRow`）、我的玩家卡副标题、编辑页「保存预设」与导入页「相册识别」（`widthIn(min)`）、引导第 2 屏数值、快捷控制状态条。**对比度**：深色主题文本组合全部 ≥4.5（最低 4.60；1 个 10sp 计数角标 4.47 为设计稿原色不改），浅色主题不启用（V1）。**减少动画**：系统动画缩放 0 下冷启动 / 启动页正常，唯一无限动画在启动页。**空态 / 错误态 / 二次确认**审计通过（`docs/W10_开发记录.md` §2.5） |
| 文案合规自查（AC-13） | ✅ 完成 | `tools/check_copy_compliance.sh`（10 个禁用词扫描 + 4 条必备提示文案核对）+ CI 步骤；本机全部通过 |
| 冷启动优化（AC-01） | ✅ 完成 | `SplashRoute`：进入即读 `onboardingCompleted`，仅首启停留 1.4s（可轻触跳过），已完成引导的日常冷启动直接进首页；`Analytics` 新增 `first_screen_ready { screen, since_process_start_ms }`；实测 首页可交互 `first_screen_ready` 中位 1346 ms（6 次 1335–1392 ms，≤1.5s ✅；首帧 TotalTime 1072–1108 ms） |
| 集成测试 | ✅ 完成 | 全新安装全链路真机走查（首启 3 屏 → 权限与保活 → 首页 → 通知三动作 → 编辑 → 准星库 → 官方模板 → 准星码导出 / 导入 / 扫码 → 快捷控制 → 设置 / 分享卡片 → 清除数据 → 重新开启）；无 P0 缺陷 |
| 性能基准 | ⚠️ 已测 | debug 构建：冷启动 首页可交互 `first_screen_ready` 中位 1346 ms（6 次 1335–1392 ms，≤1.5s ✅；首帧 TotalTime 1072–1108 ms）；静止 CPU 0.05–0.18%（≤2% ✅）；响应时延 8.5–81ms（≤200ms ✅）；APK 13.35 MiB debug / 9.21 MiB release 未签名（≤25MB ✅）；耗电 ⚠️ 整机 ≈6.0%/h、应用归属（剔除屏幕）≈2.4 mAh/h ≈ 0.09%/h（口径待对齐）；**PSS 143.7–148.3MB vs ≤30MB ❌**（Compose debug 基线，口径待拍板） |
| 稳定性（AC-11） | ⚠️ 部分 | 灭屏 5 分钟自动恢复 ✅；约 20 分钟亮屏挂机无崩溃 / 无 ANR / PSS 稳定；8h 挂机 → W11 |
| 真机验收（W10） | ✅（小米机） | 红米 22081212C / HyperOS 3.0 / Android 15：记录见 `docs/W10_开发记录.md` §5–§7；验证后设备已清除应用数据并复位权限 / 白名单 / 系统设置（数据与权限为空的全新安装态） |

详见 `docs/W10_开发记录.md`（单测 192 条：模型 25 / 数据 89（1 条 Windows 跳过）/ overlay 78；`lintDebug` 0 error / 5 warning / 1 hint；6 权限不变、无新增依赖）。**提测版本就绪**；下一步 W11：兼容矩阵回归 + 上架合规自查 + P0 / P1 修复 + 内测分发 → G6（RC 包）。

> 提测后回归修复（2026-12-30，`5791cbc`）：准星码页分段 Tab「导出分享 / 导入准星码」选中胶囊被 W10 热区改错为细条——已恢复为 44dp 视觉胶囊 + 48dp 触控热区（`minimumInteractiveComponentSize()` 外层 + `.height(44.dp)`，与准星库分段一致），详见 `docs/W10_开发记录.md` §8.3；已真机复测（1.0 / 1.3 倍字号截图 `build/w10_fix2_*.png`，热区 532×144 不变）并再次清理设备回全新安装态。

## W9 进度（2026-12-30）

| 任务 | 状态 | 说明 |
|---|---|---|
| M5-03 准星编辑页 | ✅ 完成 | `:app` `editor/ReticleEditorScreen.kt`（替换并删除 `EditorStubScreen.kt`）：`ReticleEditorRoute` / `EditorScreen` — 暗场 / 明场 / 杂景 / 纯色 四场景放大预览（2.2× 柔光层 API 31+）、名称输入（16 码点 + 平台标签 + 只读说明）、7 形状、8 色板 + 自定义 HEX 弹层、参数卡（大小 / 粗细 / 描边 / 中心留空 / 透明度，数字框 + 滑杆）、位置调整卡（进入 / 退出 / 归中）、底部「保存预设」+「应用并开启」（`applyAndEnable`：STARTED / UPDATED_LIVE 回首页，NEEDS_OVERLAY_PERMISSION 跳授权页）；运行中**试穿**、退出还原、500ms **自动草稿** + 再入草稿恢复弹层（恢复 / 丢弃）、重置回已保存值；官方模板只读（保存 / 应用并开启存为「我的预设」副本，3 套上限时提示）；`:core:model` `PresetDraft.matchesSaved`、`:core:data` `DraftRepository.clearIfOwnedBy`；单测 model +3 / data +1；真机验证通过（见 `docs/W9_开发记录.md` §10.1） |
| M4-04 异常恢复与清理 | ✅ 完成 | `:core:overlay` 新增 `OverlayRecovery.kt`（`OverlayExitReason` E-101 / E-102 / E-201 / E-202 / E-203 / E-204、`ExitRecord`、`canAutoRestart` 60s 限频、`describe`）、`OverlayGuard.kt`（`sightcraft_overlay_guard`：`saveLaunch / launch / clearLaunch / recordExit / lastExit / clearExit / lastAutoRestartAtMs / markAutoRestart`）；`OverlayService` 启动时保存启动内容、`ACTION_RESTART` 手动重启、`START_STICKY` 空 intent 自动重启（60s 限频，超限记 E-203 并停止）、显式停止与 `onDestroy` 区分 E-204、`addView` 失败记 E-101 / E-102、`OverlayStatus.lastErrorCode`；`OverlayController` `lastExit()` + 恢复通知 1002「准星服务已停止 / 一键重启」；`:app` `SightCraftApplication` 未捕获异常记录器（E-201 + 埋点 `overlay_crash`）、`AppContainer` 恢复通知观察（600ms 去抖）、`HomeRoute` 横幅详情带原因码；`OverlayRecoveryTest` 6 条单测；真机验证通过（force-stop → E-202 横幅、手动停止清理、恢复通知动作，见 `docs/W9_开发记录.md` §10.3） |
| M5-06 快捷控制页（收尾） | ✅ 完成 | 无代码变更；与编辑页 / 异常恢复联调走查通过（未运行态「显示准星」启动、透明度 / 尺寸 / 锁定 / 显隐实时生效与落盘、悬浮窗隐藏与恢复），记录见 `docs/W9_开发记录.md` §4、§10.2 |
| 路由与返回键 | ✅ | `MainActivity` 编辑页目标 `editorTarget` / 返回目标 `editorBackTo`（进程重建恢复）；首页、准星库（新建 / 复制 / 模板详情）→ 编辑页；编辑页系统返回 / 左上返回带保存草稿与试穿还原；存储失败 Toast + `acknowledgeStorageNotice`；设置页「电池优化白名单」行 |
| 真机验收（W9） | ✅（小米机） | 红米 22081212C / HyperOS 3.0 / Android 15：编辑页（自定义保存 / 应用并开启 / 官方模板只读与副本 / 3 套上限 / 草稿恢复与丢弃 / 重置 / 名称输入）、异常恢复（force-stop 后 E-202 横幅与草稿保留、手动停止清理无通知、服务记录 / 窗口 / 通知清零）、快捷控制收尾、电池白名单行（已加入 / 未加入与跳转）、数据损坏默认回退；记录见 `docs/W9_开发记录.md` §10；验证后设备已卸载重装回全新安装态 |

详见 `docs/W9_开发记录.md`（单测 192 条：模型 25 / 数据 89（1 条 Windows 跳过）/ overlay 78；真机验证记录、与设计稿偏差、发现并修复的问题与遗留）。**G5（W9 末）· 功能冻结**：编辑页、异常恢复、快捷控制页完成；下一步 W10：M5-05 收口 + 集成测试 + 性能基准 + P0 / P1 修复 → 提测版本。

## W8 进度（2026-12-30）

| 任务 | 状态 | 说明 |
|---|---|---|
| M5-04 我的 / 设置 | ✅ 完成 | `:app` `settings/SettingsScreen.kt` `SettingsRoute`：通知与反馈（常驻通知快捷控制 `notificationEnabled` → `:core:overlay` `OverlayNotification.text` 精简文案 + `OverlayService / OverlayController.setNotificationControlsEnabled` + `AppContainer` 推送；通知不可用告警行；操作反馈振动）、悬浮层（悬浮小窗 `ballVisible` + `setBallVisible`；快捷控制入口）、隐私与关于（`PrivacySheet` / `AboutSheet`（版本、游戏协议提示、ZXing 声明）/ `ClearDataSheet`（停服务 → 重置状态 → 清缓存 → 重新首装写入 → 回首启引导））；`ProfileRoute` 齿轮 → 设置、快捷控制行 → 快捷控制页；`ScButtonVariant.Danger`；真机验证通知精简 / 恢复、小窗开关、振动、三弹层、清除数据全链路 |
| M5-01 正式首页 | ✅ 完成 | `:app` `home/HomeScreen.kt`（替换 `HomePrototypeScreen.kt`）+ `HomeArtwork.kt`（`BrandMark` / `HeroStageCorners` / `HeroStageInstrument` / `reticleCanvasBackdrop`）+ `ReticleCanvas.kt` `ReticleFitCanvas`（自适应缩放预览）；全部预览用真实几何绘制，快捷预设只取「我的预设」（不足 3 格补「新建预设」）、精选模板 2 卡、游戏胶囊 Toast 占位；修复 16 字长名称省略号；真机走查通过 |
| M5-02 准星库 | ✅ 完成 | `:app` `library/LibraryScreen.kt` + `LibrarySheets.kt`：我的预设 / 官方模板双 Tab、卡片网格、新建 / 复制 / 重命名 / 删除（使用中自动切换）/ 长按菜单 / 调整顺序（上移下移，`PresetRepository.reorderCustom` 落盘）、导入准星码入口（直达导入 Tab）、模板筛选 8 项（`:core:model` `TemplateFilter` + 5 条单测）、模板详情弹层（应用 / 应用并开启 / 保存到我的预设 / 复制并编辑）；真机走查通过 |
| M5-06 快捷控制页（起步） | ✅ 起步 | `:app` `quick/QuickControlsScreen.kt` `QuickControlsRoute`：暮色场景实时预览 + 可拖动小窗预览、五态状态条、4 开关（悬浮小窗 / 显示准星 / 固定小窗位置 / 置顶显示恒开）、透明度滑杆 20–100%（仅自定义预设，实时生效 + 松手落盘）、小窗尺寸三档、「显示 / 隐藏悬浮窗」与「完成」；真机走查通过；W9 收尾（与编辑页 / 异常恢复联调与细节打磨） |
| 路由与返回键 | ✅ | `AppRoute` 扩为 12 项（新增 `Settings / QuickControls`）；准星库分段 `libraryTabName`、准星码 `codeInitialTab`、编辑页 `editorBackTo`；准星库官方模板分段 / 设置 / 快捷控制页内返回；引导第 3 屏游戏协议提示（AC-13） |
| 真机验收（W8） | ✅（小米机） | 红米 22081212C / HyperOS 3.0 / Android 15：首页、准星库（应用 / 长按菜单 / 复制上限 / 重命名 / 删除与兜底切换 / 新建 / 调整顺序 / 官方模板筛选与详情 / 应用并开启）、设置（通知快捷控制开 / 关与通知栏实测、小窗开关、振动、隐私 / 关于 / 清除数据）、快捷控制（预览拖动、锁定、尺寸、显隐、透明度落盘）、清除数据后首启引导 3 屏 → 权限页 → 首页与重新首装；记录见 `docs/W8_开发记录.md` §10；验证后设备已卸载重装回全新安装态（无数据、无授权、无服务记录、电池白名单无记录） |

详见 `docs/W8_开发记录.md`（单测 182 条：模型 22 / 数据 88（1 条 Windows 跳过）/ overlay 72；真机验证记录、与设计稿偏差、发现并修复的问题与遗留）。下一步 W9：M5-03 准星编辑页（3.0）、M4-04 异常恢复（1.0）、M5-06 快捷控制页收尾（1.0）→ G5 功能冻结。

## W7 进度（2026-12-30）

| 任务 | 状态 | 说明 |
|---|---|---|
| M4-01 启动页 + 首启引导 3 屏 | ✅ 完成 | `:app` `onboarding/OnboardingScreen.kt`：`SplashRoute` / `SplashScreen`（渐变底 + 遮罩网格 + 双轨旋转 + 准星标；1.4 秒或轻触继续 → 按 `onboardingCompleted` 进首页 / 引导）、`OnboardingRoute` / `OnboardingScreen`（3 屏：准星构成 `ObArtA` / 实时可调预览 `ObArtB`（大小 12–48 dp、粗细 1–8 dp、4 色板）/ 悬浮场景 `ObArtC`；跳过、上一步 / 下一步、第 3 屏「开启悬浮层」）；`AppSettings.onboardingCompleted / ballCoachSeen` + 序列化测试键；首次开启后一次性小窗使用提示（`ScBottomSheet`「悬浮小窗使用提示 / 知道了」）；埋点 `app_open` / `onboarding_step` |
| M4-02 权限与保活页 | ✅ 完成 | `:app` `permission/PermissionChecks.kt` + `PermissionScreen.kt` `PermissionRoute`（顶部状态卡、核心权限 3 项开关（悬浮窗 / 忽略电池优化 / 通知权限，运行时通知弹窗首次点开关触发）、后台保活自检 4 行（前台服务 / 悬浮窗通道 / 最近一次心跳 / 自启动权限）每秒刷新、重新检测 0.9 秒 + 三态文案、隐私说明、引导进入的底部栏「稍后再说 / 开启悬浮层」及授权返回自动开启默认「红点圈」）；`:core:overlay` `OverlayHeartbeat`（5 条单测）+ `OverlayStatus.lastHeartbeatAtMs` + `OverlayService` 15 秒心跳；Manifest 新增 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`（PRD 6.3，可选，仅开关触发）；埋点 `permission_grant_result` |
| M4-03 回前台自检 + 一键恢复 | ✅ 完成 | `:app` `HomeRoute` `LifecycleResumeEffect` 刷新 `canDrawOverlays` / `notificationAccess`；`HomeNotice` 横幅按序：悬浮窗权限已关闭（去授权）→ 准星服务已停止（一键恢复：重新应用当前预设并启动）→ 通知不可用（W6，去开启）；`AppContainer` 移除冷启动 `enabled` 对账（`enabled` 只表达用户意图） |
| M5-04 我的 / 设置起步 | ✅ 起步 | `:app` `profile/ProfileScreen.kt` `ProfileRoute`（离线玩家卡 + 我的准星套数、Pro 横幅（V2 占位）、偏好与工具 5 行：游戏库 / 深色模式 / 快捷控制（Toast 占位）、权限与保活自检（实时状态点，→ 权限页）、准星码导入导出（→ 准星码页）、更多（模板广场占位）、页脚、`ScTabBar`）；`ComingSoonScreen` 移除「我的」占位；`MainActivity` `codeBackTo` |
| 路由与返回键 | ✅ | `AppRoute` 扩为 10 项（新增 `Splash / Onboarding / Permission`）；冷启动先启动页（`EXTRA_OPEN_ROUTE` 直达优先）；引导 / 权限 / 准星码返回目标；旋转恢复保持路由与引导步骤 |
| 真机验收（W7 / G4） | ✅（小米机） | 全新态走通「启动页 → 引导 3 屏 → 权限与保活页 → 悬浮窗授权 → 自动开启红点圈 → 首页 → 小窗使用提示」；`force-stop` 后重启显示「准星服务已停止 · 一键恢复」并恢复；悬浮窗权限回收横幅；电池优化 / 运行时通知授权与埋点；心跳读数与重新检测；我的页与准星码返回；记录见 `docs/W7_开发记录.md` §11；验证后设备已清理回全新安装态（`pm clear`、悬浮窗 appops 复位、电池白名单未加入、无服务记录） |

详见 `docs/W7_开发记录.md`（单测 172 条：模型 17 / 数据 85（1 条 Windows 跳过）/ overlay 70；真机验证记录、发现并修复的问题与遗留）。下一步 W8：M5-04 我的 / 设置（1.0）、M5-01 正式首页（1.5）、M5-02 准星库（2.0）、M5-06 快捷控制页开始（0.5）。

## W6 进度（2026-12-29）

| 任务 | 状态 | 说明 |
|---|---|---|
| M2-03 通知栏控制 | ✅ 完成 | `:core:overlay` `OverlayNotification`（标题「当前准星名 · 运行中 / 已关闭」、正文三态、开关按钮文案、下一套循环；8 条单测）+ `OverlayService` 常驻通知（开关 / 下一套 / 打开 App 三动作 + 点击通知回 App，`VISIBILITY_PUBLIC`，`refreshNotification`）+ `OverlayPresetFeed`（菜单与通知共用，`setPresetFeed`）+ `NotificationAccess`（`ENABLED / APP_BLOCKED / CHANNEL_BLOCKED`）+ `notificationSettingsIntent`；`:app` `HomeRoute` 横幅「通知栏控制未开启 · 去开启」（`LifecycleResumeEffect`）；真机验证横幅、三动作、落盘、通知权限被拒降级全部通过 |
| M2-04 操作反馈 | ✅ 完成 | `:core:overlay` `BallMenuView` 动作命中 `performHapticFeedback(CONTEXT_CLICK)`（受 `hapticsEnabled` 控制，免 `VIBRATE` 权限）+ 1.6 秒状态文案（已切换 / 已显示 / 已关闭 / 位置调整 / 已归中）；`OverlayController.setHapticsEnabled` + `AppContainer` 推送 `AppSettings.hapticsEnabled`；`W4DebugActivity` 开关；真机以日志验证开 / 关两态与状态文案（物理振动 adb 不可观测） |
| M3-05 导入准星码 | ✅ 完成 | `:core:data` `QrCodeDecoder`（ZXing Core `MultiFormatReader`，`decodeLuminance / decodeArgb`，3×3 模糊兜底；7 条单测）；`:app` `ImportImageDecoder`（Photo Picker → `inSampleSize` + ≤1600 → 识别，免存储 / 媒体权限）、`QrScanner`（平台 Camera API 全屏扫码，NV21 Y 平面 + `HandlerThread`，120ms 间隔，关闭即释放）、`CodeImportScreen`（粘贴 / 剪贴板 / 扫码 / 相册 / 解析预览弹层 / 仅保存 / 保存并启用 / 满额覆盖列表）；Manifest 新增 `CAMERA`（D2）；埋点 `crosscode_import`；真机三条路径、满额覆盖、实时更新、未运开启用、权限拒绝全部通过 |
| M5-07 5 Tab 占位页 | ✅ 完成 | `:app` `ComingSoonScreen` + `ComingSoonPages`（训练 / 工具 = V1 即将上线，准星库 / 我的 = 后续迭代占位）；`MainActivity` `AppRoute` 扩为 7 个 + 旋转保存恢复 + 返回回首页；首页「管理」「全部 12 套」→ 准星库；真机走查 4 个占位页、返回、旋转 |
| 顺带修复 | ✅ | `BuiltinTemplates.matchingDescription`：模板副标题仅当 `shape + params` 仍与模板一致时沿用（覆盖 / 改名后不再显示旧描述），导出 / 首页 / 编辑页统一 + 1 条单测 |
| 真机验收（W6） | ✅（小米机） | 通知栏三动作 / 权限横幅 / 降级；操作反馈日志与状态文案；粘贴 / 相册 / 扫码导入与预览、保存并启用（实时更新 / 启动服务）、满额覆盖；5 Tab 占位页；记录见 `docs/W6_开发记录.md` §8；验证后设备已清理回空白状态（保留悬浮窗与通知授权，CAMERA 恢复未授予） |

详见 `docs/W6_开发记录.md`（单测 167 条：模型 17 / 数据 85（1 条 Windows 跳过）/ overlay 65；真机验证记录、发现并修复的问题与遗留）。下一步 W7：M4-02 权限与保活页、M4-03 回前台自检与首页恢复横幅、M4-01 启动页 + 首启引导 3 屏、M5-04 我的 / 设置起步 → G4 全流程。

## W5 进度（2026-12-29）

| 任务 | 状态 | 说明 |
|---|---|---|
| M3-02 官方模板与首装写入 | ✅ 完成 | `:core:model` `BuiltinTemplates`（12 套官方：手游 6 / 端游 4 / 双端 2、PRO 5；3 套推荐 = PRD 15.1）+ `ReticleShape.label`；`:core:data` `PresetSeeder` + `PersistedState.seedVersion`（一次原子、幂等写入，活跃预设为空时指向红点圈）；首页快捷预设改由 `PresetRepository` 驱动；真机冷启动验证 3 + 12 写入 |
| M2-02 悬浮小窗菜单 | ✅ 完成 | `:core:overlay` `OverlayMenu` / `BallMenuView`（300×318dp 自绘半透明卡片：显示准星开关、我的预设 ≤4 套即点即换、编辑当前准星、位置调整 / 退出、打开 App、隐藏悬浮小窗、归中、停止准星）/ `OverlayService` 菜单窗口（不抢焦点、外部点击穿透并收起、5 秒无操作收起、旋转重排）/ `OverlayWindowLayout.menuPosition`（6 条单测）/ `OverlayController.setMenuPresets（W6 起更名 setPresetFeed）/ setReticleVisible / menuEvents`；`:app` `AppContainer` 预设推送 + 事件落盘 + 定位调整 / 小窗提交落盘与冷启动对账改进程级；真机验证展开放置、切换、显隐、各动作、收起、锁定、旋转全部通过 |
| M3-04 准星码导出页 | ✅ 完成 | `:core:data` `QrCodeEncoder`（ZXing Core 3.4.1，纠错 M、静区 4 模块、整数倍模块两遍渲染；5 条单测含 PRD 样例与中文名往返）；`:app` `CodeExportScreen`（票券式卡片 + 二维码 + CrossCode + 复制 + 分享卡片入口；导入 Tab 占位）；真机走查 + 埋点 `qr / copy / share` |
| M3-07 分享卡片 | ✅ 完成 | `:app` `ShareCardRenderer`（Canvas 1080×1350：品牌头 / 编号 / 预设徽标 / 准星舞台 / 名称副标题 / 标签 / 二维码 / 文案 / 折行 CrossCode / 水印）；`ShareCardStore`（API 29+ MediaStore 保存无权限、API 26–28 应用专属目录；FileProvider 系统分享）+ `file_paths.xml` + Manifest `<provider>`；真机验证保存 1080×1350 到 `Pictures/SightCraft`、系统分享面板打开 |
| 导航 / 编辑过渡页 / 埋点 | ✅ 完成 | `MainActivity` 路由（首页 / 准星码 / 编辑当前准星）+ `singleTop` + `EXTRA_OPEN_ROUTE`；`EditorStubScreen`（1:1 预览 + 位置调整 / 归中）；`Analytics`（内存 + logcat，D8 待拍板） |
| G3 真机验收 | ✅（小米机） | 小窗菜单切换预设 / 准星码导出（文本 + 二维码）/ 分享卡片保存与系统分享全部通过，记录见 `docs/W5_开发记录.md` §8；验证后设备已清理回空白状态。遗留：「隐藏悬浮小窗」恢复入口待 M5-06 / M5-04；模板正式参数 Q2 待产品 |

详见 `docs/W5_开发记录.md`（单测 151 条：模型 16 / 数据 78（1 条 Windows 跳过）/ overlay 57；真机验证记录、发现并修复的问题与遗留）。下一步 W6：M2-03 通知栏常驻通知与操作、M2-04 操作反馈、M3-05 导入准星码（粘贴 / 扫码 / 相册 / 预览）、M5-07 5 Tab 占位页。

## W4 进度（2026-12-29）

| 任务 | 状态 | 说明 |
|---|---|---|
| M1-04 实时更新管线（剩余 0.5） | ✅ 完成 | 位置调整拖动 / 小窗拖动吸附全部走 `updateViewLayout` 仅改 `lp`（不重建窗口）；`PresetActions.apply` 同进程同步更新，真机 14.1 ms（≤ 200 ms 目标）；`OverlayStatus` 增加 `offsetCommitSeq` / `ballCommitSeq` 等 |
| M1-05 位置调整 | ✅ 完成 | 调整模式临时可触摸（仅去掉 `NOT_TOUCHABLE`、≥48dp 触控区 48→144px、保持中心、虚线引导环）、拖动 `positionForCenter` + `updateViewLayout`、松手 / 归中 1dp 量化比例提交、退出立即恢复不可触摸；`PersistOverlayCommits` 落盘 `offsetXRatio / offsetYRatio`；旋转按比例还原；真机拖动 / 提交 / 归中 / 旋转 / 穿透全部通过 |
| M2-01 悬浮小窗 | ✅ 完成 | `BallSize` 小 48 / 中 60 / 大 72dp（D10，默认中）+ `FloatingBallView`（准星预览、拖动手柄、锁定徽标与描边、静置 3s → 0.4 透明 180ms）+ `OverlayService` 小窗窗口（可触摸不抢焦点、拖动跟随、松手吸最近安全区边、锁定禁止拖动、灭屏暂停、旋转重排）；`AppSettings.ballSize / ballLocked` + `OverlayState.ballX / ballY` 持久化；真机验证吸边 / 三档 / 锁定 / 隐藏记忆 / 静置变淡 / 重启恢复 |
| M3-01 预设仓库 | ✅ 完成（内置写入属 M3-02，W5） | `:core:data` `PresetRepository`（列表 / 新建 / 编辑 / 重命名 / 复制 / 删除 / 排序 / 设当前；名称 1–16 code point、参数范围、免费 3 套上限、内置只读、复制自动去重命名、删除清 active 与匹配草稿、排序全排列校验）+ `PresetError` / `PresetResult`；`:app` `PresetActions`（应用 / 应用并开启）；真机验证 3 套上限、应用 14.1 ms、冷启动应用并开启 103.6 ms、改名 / 删除 / 复制 / 排序落盘；首页快捷预设仍为 W3 硬编码，M3-02 替换 |
| M3-06 草稿自动保存 | ✅ 完成（持久化层） | `PresetDraft` + `PersistedState.draft`（schema 仍 1，增量字段）+ `StateRepository.updateDraft / clearDraft` + `DraftRepository`（save / clear / draft 流）；真机保存后 `am force-stop` 重开面板草稿仍在；编辑器防抖触发与恢复提示属 M5-03（W9） |
| W4 真机验收 | ✅（小米机） | debug 专属 `W4DebugActivity` 逐项走查（位置调整、小窗、预设仓库、草稿、首页路径），记录见 `docs/W4_开发记录.md` §7；验证后设备已清理回空白状态。折叠屏 / 多厂商仍随 PoC-4 待补 |

详见 `docs/W4_开发记录.md`（位置调整 / 小窗 / 预设仓库 / 草稿的规则、单测 127 条、真机验证记录与遗留）。下一步 W5：M3-02 内置模板首装写入、M2-02 小窗菜单、M3-04、M3-07 → G3 内部可用包。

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
