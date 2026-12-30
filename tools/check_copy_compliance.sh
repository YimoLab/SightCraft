#!/usr/bin/env bash
# 准星工坊 SightCraft · 文案合规自查（AC-13 / PRD 7.4）
#
# 用法：在仓库根目录或任意目录运行 `bash tools/check_copy_compliance.sh`
#   - 扫描应用与各模块源码中的 Kotlin 字符串 / 资源 XML 是否含 PRD 7.4 禁用词；
#   - 只看用户可见文案：跳过纯注释行（// … 、* … 、/* …）与构建产物；
#   - 同时核对 AC-13 的必备提示文案（游戏协议提示、隐私政策相机用途说明）仍在。
# 退出码：0 = 通过；1 = 命中禁用词或缺少必备提示。
set -u

cd "$(dirname "$0")/.." || exit 2

BANNED=("外挂" "辅助瞄准" "自瞄" "无敌" "吃鸡神器" "包上分" "百分百命中" "官方合作" "最强" "第一")
SCAN_DIRS=(app/src/main core/model/src/main core/data/src/main core/designsystem/src/main core/overlay/src/main feature/editor/src/main feature/presets/src/main)

fail=0

echo "== 1/2 禁用词扫描（PRD 7.4）"
for w in "${BANNED[@]}"; do
    hits=$(grep -rn --include='*.kt' --include='*.xml' -F "$w" "${SCAN_DIRS[@]}" 2>/dev/null \
        | grep -vE '^[^:]+:[0-9]+:[[:space:]]*(//|\*|/\*)' || true)
    if [ -n "$hits" ]; then
        fail=1
        echo "[命中] $w"
        echo "$hits" | cut -c1-200 | sed 's/^/    /'
    fi
done
if [ "$fail" -eq 0 ]; then
    echo "通过：${#BANNED[@]} 个禁用词在源码字符串与资源 XML 中 0 命中。"
fi

echo
echo "== 2/2 必备提示文案（AC-13）"
require_text() {
    local label="$1" text="$2" file="$3"
    if [ -f "$file" ] && grep -qF "$text" "$file"; then
        echo "[通过] $label"
    else
        fail=1
        echo "[缺失] $label → 需在 $file 包含：$text"
    fi
}

require_text "首启引导游戏协议提示" "请遵守所游玩游戏的用户协议" \
    "app/src/main/kotlin/com/sightcraft/app/onboarding/OnboardingScreen.kt"
require_text "关于页游戏协议提示标题" "游戏协议提示" \
    "app/src/main/kotlin/com/sightcraft/app/settings/SettingsScreen.kt"
require_text "关于页游戏协议提示正文" "请遵守所游玩游戏的用户协议" \
    "app/src/main/kotlin/com/sightcraft/app/settings/SettingsScreen.kt"
require_text "隐私政策相机用途说明" "仅在你主动扫描准星码时调用" \
    "app/src/main/kotlin/com/sightcraft/app/settings/SettingsScreen.kt"

if [ "$fail" -ne 0 ]; then
    echo
    echo "结果：未通过（见上）。"
    exit 1
fi
echo
echo "结果：全部通过（AC-13 文案合规）。"
