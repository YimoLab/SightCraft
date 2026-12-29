package com.sightcraft.core.data.codec

import java.util.Locale

/**
 * CRC16-CCITT（FR-03-04 / PRD 15.2）：多项式 0x1021，初值 0xFFFF，输入 / 输出均不反转，无异或输出
 * （即 CRC-16/CCITT-FALSE，校验值 "123456789" → 0x29B1）。
 */
object Crc16Ccitt {

    private const val POLYNOMIAL = 0x1021
    private const val INITIAL = 0xFFFF

    /** 对原始字节计算 16 位 CRC（0x0000–0xFFFF）。 */
    fun compute(data: ByteArray): Int {
        var crc = INITIAL
        for (byte in data) {
            crc = crc xor ((byte.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if (crc and 0x8000 != 0) {
                    (crc shl 1) xor POLYNOMIAL
                } else {
                    crc shl 1
                }
                crc = crc and 0xFFFF
            }
        }
        return crc and 0xFFFF
    }

    /** 计算并格式化为 4 位大写十六进制（准星码校验段）。 */
    fun format(data: ByteArray): String = String.format(Locale.ROOT, "%04X", compute(data))
}
