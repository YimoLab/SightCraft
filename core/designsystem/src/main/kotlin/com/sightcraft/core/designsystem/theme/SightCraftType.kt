package com.sightcraft.core.designsystem.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 字体层级（M0-03）：`design/app.css` 的 `.h1 / .h2 / .h3 / .body / .caption / .eyebrow / .section-title` 等
 * 与 `home.html` 页内样式 → Compose [TextStyle]。颜色不写死在 TextStyle 里，调用方按语义从 [SightCraftColors] 取。
 *
 * 字体栈：中文 / 西文用系统无衬线（[FontFamily.SansSerif]），数据与代码用等宽（[FontFamily.Monospace]）+ `tnum` 等宽数字。
 * 字重 750 用于品牌名 / 大标题（CSS `font-weight: 750`，Compose 支持 1–1000 任意数值）。
 */
object SightCraftType {
    private val Sans = FontFamily.SansSerif
    private val Mono = FontFamily.Monospace
    private const val TABULAR = "tnum"

    /** 顶部品牌名「准星工坊」（home.html `.brand__name`）。 */
    val brandName = TextStyle(
        fontFamily = Sans, fontSize = 18.sp, lineHeight = 21.sp,
        fontWeight = FontWeight(750), letterSpacing = 0.36.sp,
    )

    /** 品牌副标「SIGHTCRAFT」（home.html `.brand__sub`）。 */
    val brandSub = TextStyle(
        fontFamily = Mono, fontSize = 10.sp, lineHeight = 12.sp,
        fontWeight = FontWeight.W500, letterSpacing = 2.2.sp,
    )

    /** 首页当前准星名（home.html `.hero__name`）。 */
    val heroName = TextStyle(
        fontFamily = Sans, fontSize = 25.sp, lineHeight = 31.sp,
        fontWeight = FontWeight(750), letterSpacing = 0.25.sp,
    )

    val h1 = TextStyle(
        fontFamily = Sans, fontSize = 27.sp, lineHeight = 33.sp,
        fontWeight = FontWeight(750), letterSpacing = (-0.27).sp,
    )

    val h2 = TextStyle(
        fontFamily = Sans, fontSize = 19.sp, lineHeight = 25.sp,
        fontWeight = FontWeight.W700, letterSpacing = 0.1.sp,
    )

    val h3 = TextStyle(
        fontFamily = Sans, fontSize = 16.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.W700,
    )

    val body = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 23.sp)

    val caption = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 19.sp)

    /** 小号说明文字（home.html `.hero__desc`、卡片副标题）。 */
    val captionSm = TextStyle(fontFamily = Sans, fontSize = 11.sp, lineHeight = 16.sp)

    val eyebrow = TextStyle(
        fontFamily = Mono, fontSize = 10.sp, lineHeight = 14.sp,
        fontWeight = FontWeight.W600, letterSpacing = 1.6.sp,
    )

    val sectionTitle = TextStyle(
        fontFamily = Sans, fontSize = 15.sp, lineHeight = 21.sp,
        fontWeight = FontWeight.W700, letterSpacing = 0.15.sp,
    )

    val sectionLink = TextStyle(
        fontFamily = Sans, fontSize = 12.sp, lineHeight = 17.sp,
        fontWeight = FontWeight.W600,
    )

    /** 顶栏标题（app.css `.topbar__title`）。 */
    val topBarTitle = TextStyle(
        fontFamily = Sans, fontSize = 17.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.W700, letterSpacing = 0.17.sp,
    )

    /** 行内标签 / 列表主文案（13sp W600）。 */
    val label = TextStyle(
        fontFamily = Sans, fontSize = 13.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.W600,
    )

    val labelSm = TextStyle(
        fontFamily = Sans, fontSize = 12.sp, lineHeight = 17.sp,
        fontWeight = FontWeight.W600, letterSpacing = 0.24.sp,
    )

    /** 按钮文字（`.btn` 15sp W700）。 */
    val button = TextStyle(
        fontFamily = Sans, fontSize = 15.sp, lineHeight = 20.sp,
        fontWeight = FontWeight.W700, letterSpacing = 0.15.sp,
    )

    val buttonSm = TextStyle(
        fontFamily = Sans, fontSize = 13.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.W700, letterSpacing = 0.13.sp,
    )

    val buttonXs = TextStyle(
        fontFamily = Sans, fontSize = 12.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.W700, letterSpacing = 0.12.sp,
    )

    val chip = TextStyle(
        fontFamily = Sans, fontSize = 13.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.W600,
    )

    /** 徽标（`.badge` 10sp W700）。 */
    val badge = TextStyle(
        fontFamily = Sans, fontSize = 10.sp, lineHeight = 12.sp,
        fontWeight = FontWeight.W700, letterSpacing = 0.3.sp,
    )

    /** 底部 Tab 文案（`.tab` 10sp W600）。 */
    val tab = TextStyle(
        fontFamily = Sans, fontSize = 10.sp, lineHeight = 13.sp,
        fontWeight = FontWeight.W600, letterSpacing = 0.3.sp,
    )

    /** 仪表读数键（home.html `.rd__k`）。 */
    val readoutKey = TextStyle(
        fontFamily = Sans, fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 0.8.sp,
    )

    /** 仪表读数值（home.html `.rd__v`，等宽数字）。 */
    val readoutValue = TextStyle(
        fontFamily = Mono, fontSize = 15.sp, lineHeight = 19.sp,
        fontWeight = FontWeight.W600, fontFeatureSettings = TABULAR,
    )

    val readoutUnit = TextStyle(
        fontFamily = Mono, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.W500,
    )

    /** 等宽数值（滑杆读数 / 数值输入）。 */
    val monoValue = TextStyle(
        fontFamily = Mono, fontSize = 15.sp, lineHeight = 20.sp,
        fontWeight = FontWeight.W600, fontFeatureSettings = TABULAR,
    )

    val monoCaption = TextStyle(
        fontFamily = Mono, fontSize = 11.sp, lineHeight = 15.sp, fontFeatureSettings = TABULAR,
    )

    val monoSmall = TextStyle(
        fontFamily = Mono, fontSize = 10.sp, lineHeight = 13.sp, fontFeatureSettings = TABULAR,
    )
}
