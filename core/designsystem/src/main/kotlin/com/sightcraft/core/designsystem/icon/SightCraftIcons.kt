package com.sightcraft.core.designsystem.icon

import androidx.annotation.DrawableRes
import com.sightcraft.core.designsystem.R

/**
 * 设计图标集（M0-03）：由 `design/icons.svg` 的 38 个 Tabler 线性 symbol 转为 Vector Drawable
 * （24dp 网格、2dp 线宽、圆头圆角），外加 Tab「准星库」专用准星图标（`tabbar.html` 内联 SVG）。
 * 全部为单色描边，使用 [com.sightcraft.core.designsystem.component.ScIcon] 以 `tint` 着色。
 */
object SightCraftIcons {
    @DrawableRes val Activity = R.drawable.ic_activity
    @DrawableRes val Adjustments = R.drawable.ic_adjustments
    @DrawableRes val ArrowUp = R.drawable.ic_arrow_up
    @DrawableRes val Battery = R.drawable.ic_battery
    @DrawableRes val Bell = R.drawable.ic_bell
    @DrawableRes val Bookmark = R.drawable.ic_bookmark
    @DrawableRes val ChartBar = R.drawable.ic_chart_bar
    @DrawableRes val ChartLine = R.drawable.ic_chart_line
    @DrawableRes val Check = R.drawable.ic_check
    @DrawableRes val ChevronLeft = R.drawable.ic_chevron_left
    @DrawableRes val ChevronRight = R.drawable.ic_chevron_right
    @DrawableRes val CircleCheck = R.drawable.ic_circle_check
    @DrawableRes val Clock = R.drawable.ic_clock
    @DrawableRes val Copy = R.drawable.ic_copy
    @DrawableRes val DeviceMobile = R.drawable.ic_device_mobile
    @DrawableRes val Download = R.drawable.ic_download
    @DrawableRes val Flame = R.drawable.ic_flame
    @DrawableRes val Heart = R.drawable.ic_heart
    @DrawableRes val Home = R.drawable.ic_home
    @DrawableRes val InfoCircle = R.drawable.ic_info_circle
    @DrawableRes val Lock = R.drawable.ic_lock
    @DrawableRes val Palette = R.drawable.ic_palette
    @DrawableRes val Pencil = R.drawable.ic_pencil
    @DrawableRes val PlayerPause = R.drawable.ic_player_pause
    @DrawableRes val PlayerPlay = R.drawable.ic_player_play
    @DrawableRes val Plus = R.drawable.ic_plus
    @DrawableRes val QrCode = R.drawable.ic_qrcode
    @DrawableRes val Refresh = R.drawable.ic_refresh
    @DrawableRes val Reticle = R.drawable.ic_reticle
    @DrawableRes val Scan = R.drawable.ic_scan
    @DrawableRes val Search = R.drawable.ic_search
    @DrawableRes val Settings = R.drawable.ic_settings
    @DrawableRes val Share = R.drawable.ic_share
    @DrawableRes val ShieldCheck = R.drawable.ic_shield_check
    @DrawableRes val Star = R.drawable.ic_star
    @DrawableRes val Tools = R.drawable.ic_tools
    @DrawableRes val Upload = R.drawable.ic_upload
    @DrawableRes val User = R.drawable.ic_user
    @DrawableRes val X = R.drawable.ic_x
}
