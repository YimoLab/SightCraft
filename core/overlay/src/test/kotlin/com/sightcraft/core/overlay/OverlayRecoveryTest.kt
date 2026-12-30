package com.sightcraft.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** M4-04 异常恢复纯逻辑：崩溃自重启限频 ≤ 1 次/分钟与原因码展示文案。 */
class OverlayRecoveryTest {

    @Test
    fun canAutoRestart_firstTimeAlwaysAllowed() {
        assertTrue(OverlayRecovery.canAutoRestart(nowMs = 1_000_000L, lastAutoRestartMs = 0L))
        assertTrue(OverlayRecovery.canAutoRestart(nowMs = 1_000_000L, lastAutoRestartMs = -1L))
    }

    @Test
    fun canAutoRestart_blockedWithinOneMinute() {
        val last = 1_000_000L
        assertFalse(OverlayRecovery.canAutoRestart(nowMs = last + 1L, lastAutoRestartMs = last))
        assertFalse(OverlayRecovery.canAutoRestart(nowMs = last + 59_999L, lastAutoRestartMs = last))
    }

    @Test
    fun canAutoRestart_allowedAfterExactlyOneMinute() {
        val last = 1_000_000L
        assertTrue(OverlayRecovery.canAutoRestart(nowMs = last + 60_000L, lastAutoRestartMs = last))
        assertTrue(OverlayRecovery.canAutoRestart(nowMs = last + 60_001L, lastAutoRestartMs = last))
    }

    @Test
    fun canAutoRestart_clockGoingBackwardsIsTreatedAsAllowed() {
        assertTrue(OverlayRecovery.canAutoRestart(nowMs = 900_000L, lastAutoRestartMs = 1_000_000L))
    }

    @Test
    fun describe_includesReasonCodeAndMessage() {
        assertEquals("原因码 E-202 · 服务被系统结束", OverlayRecovery.describe(null))
        assertEquals("原因码 E-201 · 服务异常退出", OverlayRecovery.describe(OverlayExitReason.CRASH))
        assertEquals("原因码 E-203 · 自动重启过于频繁，已暂停自动恢复", OverlayRecovery.describe(OverlayExitReason.RATE_LIMITED))
        assertEquals("原因码 E-101 · 悬浮窗添加失败", OverlayRecovery.describe(OverlayExitReason.OVERLAY_ADD_FAILED))
    }

    @Test
    fun exitReasonCodesAreUniqueAndResolvable() {
        val codes = OverlayExitReason.entries.map { it.code }
        assertEquals(codes.size, codes.distinct().size)
        assertTrue(codes.all { it.startsWith("E-") })
        for (reason in OverlayExitReason.entries) {
            assertEquals(reason, OverlayExitReason.fromCode(reason.code))
        }
        assertNull(OverlayExitReason.fromCode("E-999"))
        assertNull(OverlayExitReason.fromCode(null))
    }
}
