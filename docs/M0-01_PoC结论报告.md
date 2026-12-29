# M0-01 · 5 项 PoC 结论报告

> 对应任务：M0-01（W1）｜依据：PRD v1.1 §8.4、任务规划 v1.2 M0-01｜状态：**进行中**（小米机型 5 项 PoC 主路径验证完成，含《无畏契约手游》内实测；其余厂商设备、折叠屏与录屏待补）
>
> 测试包：`tools/poc`（applicationId `com.sightcraft.poc`，独立于 `:app`，不进入正式包与正式 Manifest）

## 1. 测试环境

| 项 | 值 |
|---|---|
| 设备 | Redmi 22081212C（代号 `diting`），小米 / HyperOS 3.0 |
| 系统 | Android 15（API 35） |
| 屏幕 | 1220 × 2712 px，480 dpi（3.0x） |
| 连接 | 无线调试（`adb-tls-connect`），adb 版本同本机 Android SDK platform-tools |
| 日期 | 2026-12-29 |
| 测试包 | `tools/poc`：`CrosshairOverlayView` + `PocOverlayService`（`specialUse` 前台服务 + `TYPE_APPLICATION_OVERLAY` 窗口）+ `PocLabActivity`（状态面板 / 触摸计数区 / 日志） |

PoC 测试包只声明 PRD 6.3 回写版允许的 4 项权限（`SYSTEM_ALERT_WINDOW`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`POST_NOTIFICATIONS`），`:app` 正式 Manifest 仍为 0 权限。

## 2. 结论汇总

| PoC | 验证目标 | 本机结果（小米 / Android 15） | 是否闭环 |
|---|---|---|---|
| PoC-1 触控穿透与游戏兼容 | 覆盖区按钮 / 滑动 / 多点触控正常，游戏帧率无明显下降 | 触控穿透通过（单点自动化）；《无畏契约手游》内实测正常（用户实测）：覆盖区操作不受影响、无可感知卡顿；多点连续 10 次 / 帧率量化未测 | ✅ 本机通过（详见 §3.1） |
| PoC-2 沉浸式全屏 | 全屏沉浸（隐藏状态栏 / 导航栏）下显示层级与位置正确 | 桌面 / 本应用 / 相机之上正常；《无畏契约手游》全屏对局中准星正常显示（用户实测） | ✅ 本机通过 |
| PoC-3 旋转与折叠屏 | 旋转 / 折叠开合后自动重新居中且不闪烁 | 竖→横→竖旋转后自动居中，不重启服务（本机通过）；折叠屏未测 | ✅ 本机通过（折叠屏待测） |
| PoC-4 厂商后台限制 | 华为 / 小米 / OPPO / vivo 各 1 台，灭屏 10 分钟存活与恢复 | 小米机通过：连续灭屏 10 分 54 秒存活（未加电池白名单，见 §3.4）；华为 / OPPO / vivo 无设备未测 | ⏳ 待补（3 家厂商） |
| PoC-5 Android 14+ specialUse | `specialUse` 声明 + 启动 + 商店审核材料 | 本机通过（见 §3.5）；商店审核材料待正式上架时按清单准备 | ✅ 本机通过 |

> 结论：**主路径技术可行，未发现需要否决方案的阻断项**。小米机 5 项 PoC 主路径闭环（含《无畏契约手游》内实测）。待补：华为 / OPPO / vivo 设备（PoC-4）、折叠屏（PoC-3）、含录屏的最终结论归档。

## 3. 逐项验证记录

### 3.1 PoC-1 触控穿透（本机通过）

- 窗口参数：`TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_HARDWARE_ACCELERATED`，`PixelFormat.TRANSLUCENT`，窗口 120dp × 120dp（360 × 360 px，仅包围盒不铺满），`gravity = TOP|START`。
- 方法：把 `PocLabActivity` 的 `TouchTestArea` 滚动到准星窗口正下方，在屏幕中心（= 准星窗口中心，610, 1356）执行 `input tap`。
- 结果：触摸计数 `13 → 15`（一次 down + 一次 up 均到达下层应用），事件未被悬浮窗吞掉——**触控穿透通过（单点）**。
- 游戏内实测（用户本人，2026-12-29 午间，小米机，《无畏契约手游》）：准星显示正常，覆盖区域内移动摇杆 / 按钮 / 滑动操作不受影响，未感到可感知卡顿（主观结论，未做帧率采样）。日志佐证：13:33:16 起服务在对局期间持续运行约 33 分钟（横屏为主、横竖屏切换多次），心跳无中断，直到 14:06:12 被最近任务上滑清理才停止（见 §3.4）。
- 未覆盖：多点（双指缩放）连续 10 次（AC-04 口径）、帧率量化（随 AC-04 在 MVP-W11 回归复核）。
- 备注：测试日志中 `dumpsys window` 显示 overlay 窗口 `mAttrs.alpha=0.8`（代码未设置 alpha，由系统写入；疑为系统对 `TYPE_APPLICATION_OVERLAY` 的不透明度上限），M1-02 实现时需实测确认并决定是显式 `alpha = 1f` 还是按 80% 上限设计；准星颜色/透明度参数最终以真机取色为准。

### 3.2 PoC-2 沉浸式全屏层级（本机通过）

- 已验证：桌面（Launcher）、`PocLabActivity`、系统相机（全屏取景类界面）之上，准星均正常显示且位于屏幕中心，未被应用界面遮挡。
- 隐藏 / 显示动作：服务 `HIDE` → 窗口移除、状态变「否」；`SHOW` → 窗口重新添加、准星恢复（日志 `overlay hidden` / `overlay shown`），无需重启服务。
- 游戏内实测（用户本人，小米机，《无畏契约手游》全屏对局）：准星正常显示在游戏画面之上、位置居中，层级正确；横竖屏切换由服务自动重居中（§3.3）。
- 未验证：其他游戏引擎 / 其他厂商 ROM 的沉浸式行为（随多机型回归）。
- 风险与降级：若个别游戏拒绝 overlay 或层级异常，按计划 R4 先发布「仅桌面 / 非全屏」降级并在期限修复。

### 3.3 PoC-3 旋转重居中（本机通过；折叠屏待测）

- 竖屏（1220 × 2712）：窗口 `[x,y,w,h] = [430, 1176, 360, 360]` → 中心 (610, 1356) = 屏幕中心。
- `settings put system user_rotation 1` 切横屏（2712 × 1220）：服务收到 `onConfigurationChanged`，窗口变为 `[1176, 430, 360, 360]` → 中心 (1356, 610) = 屏幕中心；前台服务未重启，心跳连续。
- 切回竖屏后再次居中。截图确认竖 / 横屏准星均在屏幕几何中心。
- 未覆盖：折叠屏开合（无折叠屏设备）；分辨率变化 / 小窗模式。

### 3.4 PoC-4 厂商保活（小米机通过；其余 3 家待补）

- 方法：启动 `specialUse` 前台服务 + 悬浮窗后清除 `files/poc_heartbeat.log` → `KEYCODE_POWER` 灭屏（`mWakefulness=Dozing`）→ 前台服务每 30 s 写一条心跳到私有文件 → 10 分钟后 `KEYCODE_WAKEUP` 唤醒读取日志。**应用未加入电池优化白名单，系统设置均为默认。**
- 结果（第 4 次尝试，取得完整窗口）：
  - 灭屏 `14:35:29.342` → 亮屏 `14:46:23.087`，连续 **10 分 54 秒**无任何亮屏 / 解锁事件（日志中无 `SCREEN_ON` / `USER_PRESENT`）。
  - 灭屏期间心跳 `#2`～`#15` 共 14 条全部落盘，无缺失；间隔由 30 s 拉长到 32～63 s（最大 62.8 s，CPU 进入深休眠时 Handler 延迟，属预期），随后唤醒后继续每 30 s 正常心跳。
  - 唤醒后 `dumpsys activity services`：`isForeground=true foregroundId=1001 types=0x40000000`；`PocLabActivity` 状态「前台服务运行中：是 / 准星悬浮窗显示中：是」，准星在屏幕中心正常显示（蓝牙设备自动解锁）。
  - 结论：**HyperOS 3.0（Android 15）默认设置下，`specialUse` 前台服务 + overlay 灭屏 10 分钟存活通过。**
- 补充观察（前 3 次尝试，13:00–14:06）：手机被多次指纹 / 按键解锁而中断，但所有灭屏片段（含 5 分 25 秒连续片段）心跳均无丢失，FGS 一直在运行。
- 游戏时段佐证（用户反馈同日午间在《无畏契约手游》实测）：13:33:16–14:06:10 服务持续运行（横屏为主），前台服务在对局期间约 33 分钟心跳连续，对局中未被打断。
- 强制停止观察（`dumpsys activity exit-info com.sightcraft.poc`）：HyperOS 上「游戏清理（GameClean）」与「最近任务上滑清理（SwipeUpClean）」都会以 `reason=USER REQUESTED / FORCE STOP` 杀掉进程——悬浮窗与前台服务立即消失，应用进入 `stopped=true` 状态不会自动重启。实测时间线：13:32:40 启动服务 → 13:32:50 首次拉起游戏时触发一次 GameClean 强制停止 → 重开服务后进入游戏，对局全程约 33 分钟存活 → 14:06:12 退出游戏后从最近任务上滑清理（SwipeUpClean）停止。这是 Android 强制停止语义（任何前台服务都无法对抗），**不是厂商保活缺陷**；但「游戏启动瞬间」的清理有现实影响：产品引导应提示把 SightCraft 加入 HyperOS 游戏加速 / 电池白名单，并在检测到服务消失时提供一键恢复（对应计划 R2 缓解措施）。
- 未覆盖：华为 / OPPO / vivo 各 1 台（设备暂缺）、30 分钟以上深度 Doze、低电量模式。

### 3.5 PoC-5 Android 14+ specialUse（本机通过）

- Manifest：`<service android:foregroundServiceType="specialUse">` + `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Floating crosshair overlay for sight alignment while gaming (M0-01 PoC build)"/>`。
- 启动：`ServiceCompat`/API 34+ 分支调用 `startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)`。
- 验证：`dumpsys activity services com.sightcraft.poc` 显示 `isForeground=true foregroundId=1001 types=0x40000000`（= `FOREGROUND_SERVICE_TYPE_SPECIAL_USE`）；通知渠道 `poc_overlay`（IMPORTANCE_LOW）。
- 备注：`POST_NOTIFICATIONS` 未授予时前台服务仍可启动并运行（通知不出现在下拉栏，系统任务管理器可见）；正式产品需在引导中引导用户授予通知权限（M5-04）。上架审核材料：Google Play 需在 Play Console 声明 `specialUse` 用例说明；国内商店按各家上架清单补充隐私与权限说明（随上架任务准备）。

## 4. 关键发现

1. **HyperOS / MIUI 的「显示悬浮窗」是独立于 `appops` 的二道门。** 仅执行 `adb shell cmd appops set com.sightcraft.poc SYSTEM_ALERT_WINDOW allow` 后：
   - `addView()` 不抛异常、`dumpsys window` 中窗口存在且 `mHasSurface=true`，但 `isVisibleByPolicy=false`、`isVisible=false`，屏幕上看不到准星；
   - 很快 `appops get` 会被回写为 `ignore`（`rejectTime` 更新）；
   - 必须走 MIUI 权限管理授权：设置 → 应用设置 → 授权管理 → 权限管理 → 应用（SightCraft PoC）→ 其他权限 → 显示悬浮窗 → 始终允许（或等价页面 `com.miui.securitycenter/com.miui.permcenter.permissions.PermissionsEditorActivity --es extra_pkgname <pkg>`）；授权后 `appops` 变为 `allow`，窗口立即可见。
   - **对产品的含义**：`Settings.canDrawOverlays()` 返回 true / `addView()` 成功 **不足以** 证明悬浮窗真的可见；M5-04 权限引导与悬浮窗自检需要以「窗口实际可见」为准（例如首帧绘制回调 / 可见性检测），并在被拒时引导用户到厂商权限页；国产 ROM 可能有类似机制，需在华为 / OPPO / vivo 设备上逐一验证。
2. **overlay 窗口默认 alpha 被系统写为 0.8**（见 §3.1 备注），影响最终颜色还原，M1-01/M1-02 需处理。
3. `TYPE_APPLICATION_OVERLAY` 窗口在 `onConfigurationChanged` 后重设 `x/y` 即可在新屏幕尺寸下精确居中，无需移除重建窗口（无闪烁）。
4. **HyperOS 上从最近任务上滑清理 / 游戏清理等价于强制停止**：`ApplicationExitInfo` 显示 `reason=USER_REQUESTED (FORCE STOP)`，前台服务与悬浮窗立即消失且应用进入 stopped 状态；灭屏 / 后台 10 分钟不杀（见 §3.4）。实测首次拉起游戏时曾触发一次 GameClean 清理（13:32:50），重启后对局全程约 33 分钟存活。正式产品引导需提示「不要划掉应用」、提供游戏加速 / 电池白名单入口与服务异常时的一键恢复（R2）。

## 5. 复现步骤（本机）

```bash
# 构建、安装（tools/poc 由 settings.gradle.kts 引入）
./gradlew :tools:poc:assembleDebug
adb install -r tools/poc/build/outputs/apk/debug/poc-debug.apk

# 首次：在 MIUI 权限管理授权「显示悬浮窗」→ 始终允许（单纯 appops 授权无效，见 §4.1）
# 启动服务（PoC 测试包 service 对 adb 导出，仅用于脚本驱动）
adb shell am start-foreground-service -n com.sightcraft.poc/.PocOverlayService \
  -a com.sightcraft.poc.action.START
adb shell dumpsys activity services com.sightcraft.poc | grep -E 'isForeground|types='
adb logcat -s SightCraftPoc:I

# 旋转
adb shell "settings put system accelerometer_rotation 0; settings put system user_rotation 1"   # 横屏
adb shell "settings put system user_rotation 0; settings put system accelerometer_rotation 1"   # 恢复

# 灭屏保活
adb shell "run-as com.sightcraft.poc rm -f files/poc_heartbeat.log"
adb shell input keyevent 26           # 灭屏；10 分钟后唤醒
adb shell input keyevent 224          # 唤醒（必要时上滑解锁）
adb shell "run-as com.sightcraft.poc cat files/poc_heartbeat.log"
```

## 6. 未完成项与后续

| 项 | 缺口 | 需要 | 预设降级 |
|---|---|---|---|
| PoC-4 多厂商 | 华为 / OPPO / vivo 各 1 台未测（设备暂缺）；小米机 30 min+ 深度 Doze / 低电量模式未测 | 3 台真机 | 存活率低 → 前台服务 + 低优先级通知 + 电池白名单引导 + 自检一键恢复（计划 R2） |
| PoC-1 / PoC-2 量化 | 多点连续 10 次（AC-04）、帧率采样未量化；其他游戏 / 引擎未测 | 真机 + 性能工具 | 随 AC-04 在 MVP-W11 回归复核；异常则按计划 R4 降级 |
| PoC-3 折叠屏 | 开合 / 分辨率变化 | 折叠屏设备 | 监听 `onConfigurationChanged` 重算居中（已具备） |
| 录屏归档 | 结论报告含录屏 | 真机录屏 | — |

> 截图与录屏仅本地留存（含个人桌面 / 状态栏信息，不入公开仓库）。
