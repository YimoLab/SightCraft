# 准星工坊 SightCraft · Android 工程

本地优先的 Android 悬浮准星工具：系统悬浮窗绘制自定义准星 + 独立训练小游戏 + 本地离线计算与分享。
不做任何内存读取、注入、截屏、模拟操作。

## 文档基线（以仓库内为准）

| 文档 | 位置 | 说明 |
|---|---|---|
| PRD v1.1 | `docs/准星工坊_SightCraft_产品需求文档_v1.1.docx` | SC-PRD-001；v1.0 原稿保留对照 |
| 任务规划与开发计划 v1.2 | `docs/准星工坊_SightCraft_任务规划与开发计划_v1.2.md` | 单人基线：MVP W1–W11 / V1 W12–W22 / V2 W23–W34 |
| 高保真设计稿 | `design/` | 20 屏 HTML + `tokens.css`；D3 规定颜色 / 圆角 / 语义色**以 `tokens.css` 为准**（`design/README.md` 的「设计语言」表是旧色板，勿照抄） |

冲突裁决：视觉 / 文案 / 交互以 `design/` + `tokens.css` 为准；版本归属（MVP / V1 / V2）以 PRD v1.1 + 计划 v1.2 为准。

## 模块

| 模块 | 类型 | 职责 | 对应任务 |
|---|---|---|---|
| `:app` | Android Application | 唯一 Activity、应用级容器（手动 DI，不引入 Hilt）、导航装配 | M0-02 |
| `:core:model` | Kotlin/JVM | 领域模型：`Preset` / `ReticleParams` / `OverlayState` / `AppSettings`、取值范围与色板（纯 Kotlin，单测最快） | M0-04 |
| `:core:data` | Android Library | DataStore + kotlinx.serialization：`PersistedState`、`StateRepository`、读取失败回退默认并提示 | M0-04 |
| `:core:designsystem` | Android Library (Compose) | `tokens.css` → Compose Theme / 组件 / 图标 | M0-03（W2） |
| `:core:overlay` | Android Library | 悬浮准星引擎：渲染器、悬浮窗、前台服务、更新管线、位置调整 | E1（W2–W4） |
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
./gradlew :core:model:test :core:data:testDebugUnitTest   # 单元测试
./gradlew lintDebug                                       # Android Lint（abortOnError = true；含 :tools:poc）
# CI 同款一条命令：
./gradlew :app:assembleDebug :core:model:test :core:data:testDebugUnitTest lintDebug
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

## 红线（改代码前先读）

- 不读取 / 注入 / 修改游戏内存、文件、进程；不截屏录屏、不做图像识别；不模拟点击 / 按键 / 手势；不提供自瞄、透视、压枪宏、无后坐力；不 root / 越狱 / Hook。
- 不申请：无障碍服务、设备管理员、MediaProjection、读取应用列表、麦克风、位置、通讯录、短信、通话记录。CAMERA 仅「扫码导入准星码」时按需申请、可拒绝（D2）；相册识别用系统 Photo Picker。
- 当前 `app/src/main/AndroidManifest.xml` 不声明任何权限；新增权限或 SDK 需产品 + 研发负责人双签，并同步更新 PRD 6.3 权限表、隐私政策与 AC-10。
- 说明：debug APK 的 merged manifest 会由 `androidx.core` 自动注入一条 `com.sightcraft.app.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`（应用自签名的 signature 级权限，供 `registerReceiver(RECEIVER_NOT_EXPORTED)` 在 Android 13 以下使用），**不是系统权限、不涉及用户授权**；AC-10 的 Manifest 核查以此口径为准。
- 全部能力仅限：视觉覆盖（悬浮窗）+ 独立训练（App 内小游戏）+ 本地离线计算与分享。

## 许可证

本项目为 **YimoLab 的专有财产，保留所有权利**（详见根目录 `LICENSE`）。未经书面许可，不得复制、分发、修改或用于商业用途；仓库公开展示不构成任何许可。

## W1 进度（2026-12-29）

| 任务 | 状态 | 说明 |
|---|---|---|
| M0-02 工程脚手架 + CI + 签名与版本号 | ✅ 完成 | 7 模块骨架 + 4 个约定插件 + 版本目录 + CI workflow + 签名 / 版本号配置。已验证：`:app:assembleDebug`（com.sightcraft.app.debug，12.2 MB）、`:app:assembleRelease`（无 keystore 时为 app-release-unsigned.apk）、`lintDebug` 全模块 0 issue |
| M0-04 数据层 | ✅ 完成 | `:core:model` + `:core:data`；单测 23 条（模型 7、序列化 9、仓库 7），22 通过 + 1 条 Windows 本机跳过（见「本机单测注意」，Linux CI 会运行）。覆盖默认值、字段名与 PRD 8.3 对齐、未知字段兼容、损坏 / 空文件回退默认并提示 |
| M0-01 5 项 PoC | 🔄 进行中 | PoC 测试包 `:tools:poc` 就绪；小米机（Redmi 22081212C / HyperOS 3.0 / Android 15）已验证：触控穿透（单点）、桌面 / 应用 / 相机 / 《无畏契约手游》对局之上显示、隐藏 / 显示、旋转重居中、`specialUse` 前台服务（`types=0x40000000`）、灭屏 10 分 54 秒存活（默认设置、未加白名单）、《无畏契约手游》内实测正常（用户实测）；待补：华为 / OPPO / vivo 设备（暂缺）、折叠屏、录屏。详见 `docs/M0-01_PoC结论报告.md` |
