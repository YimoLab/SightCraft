package com.sightcraft.app.code

import com.sightcraft.core.data.codec.Crc16Ccitt
import java.util.Locale

/**
 * 票券式准星码卡片（M3-04，design/code.html）用到的纯文本格式：
 * - [serialNumber]：右下角 `NO. xxxx` 编号，由准星码内容确定（同一预设每次导出编号一致，离线可复现）；
 * - [characterCount]：`SC1 · N 字符` 里的字符数（含前缀与校验段）。
 */
object CodeTicketFormat {

    /** 由准星码内容派生 4 位编号：CRC16-CCITT(整串 UTF-8) 取模 10000，补零到 4 位。 */
    fun serialNumber(code: String): String {
        val crc = Crc16Ccitt.compute(code.toByteArray(Charsets.UTF_8))
        return String.format(Locale.ROOT, "NO. %04d", crc % 10000)
    }

    /** 准星码字符数（与设计稿 `SC1 · 164 字符` 口径一致：整串长度）。 */
    fun characterCount(code: String): Int = code.length

    /** 预设序号徽标文案：`预设 01`（按「我的预设」顺序，超出两位不截断）。 */
    fun presetBadge(index: Int): String = String.format(Locale.ROOT, "预设 %02d", index + 1)
}
