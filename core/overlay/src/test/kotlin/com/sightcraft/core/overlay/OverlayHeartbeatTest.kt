package com.sightcraft.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** M4-02 服务心跳文案与新鲜度（纯函数单测）。 */
class OverlayHeartbeatTest {

    @Test
    fun label_noHeartbeatWhenNever() {
        assertEquals("无心跳", OverlayHeartbeat.label(nowElapsedMs = 1_000_000L, lastAtMs = 0L))
    }

    @Test
    fun label_justNowWithinTenSeconds() {
        assertEquals("刚刚 · 无异常", OverlayHeartbeat.label(nowElapsedMs = 100_000L, lastAtMs = 100_000L))
        assertEquals("刚刚 · 无异常", OverlayHeartbeat.label(nowElapsedMs = 109_999L, lastAtMs = 100_000L))
    }

    @Test
    fun label_secondsThenMinutesThenHours() {
        assertEquals("10 秒前", OverlayHeartbeat.label(nowElapsedMs = 110_000L, lastAtMs = 100_000L))
        assertEquals("59 秒前", OverlayHeartbeat.label(nowElapsedMs = 159_999L, lastAtMs = 100_000L))
        assertEquals("1 分钟前", OverlayHeartbeat.label(nowElapsedMs = 160_000L, lastAtMs = 100_000L))
        assertEquals("59 分钟前", OverlayHeartbeat.label(nowElapsedMs = 3_699_999L, lastAtMs = 100_000L))
        assertEquals("1 小时前", OverlayHeartbeat.label(nowElapsedMs = 3_700_000L, lastAtMs = 100_000L))
    }

    @Test
    fun label_clockGoingBackwardsIsTreatedAsZeroAge() {
        assertEquals("刚刚 · 无异常", OverlayHeartbeat.label(nowElapsedMs = 90_000L, lastAtMs = 100_000L))
    }

    @Test
    fun isFresh_onlyWithinSixtySeconds() {
        assertFalse(OverlayHeartbeat.isFresh(nowElapsedMs = 1_000_000L, lastAtMs = 0L))
        assertTrue(OverlayHeartbeat.isFresh(nowElapsedMs = 100_000L, lastAtMs = 100_000L))
        assertTrue(OverlayHeartbeat.isFresh(nowElapsedMs = 100_000L + 59_999L, lastAtMs = 100_000L))
        assertTrue(OverlayHeartbeat.isFresh(nowElapsedMs = 100_000L + OverlayHeartbeat.FRESH_MS, lastAtMs = 100_000L))
        assertFalse(OverlayHeartbeat.isFresh(nowElapsedMs = 100_001L + OverlayHeartbeat.FRESH_MS, lastAtMs = 100_000L))
        assertFalse(OverlayHeartbeat.isFresh(nowElapsedMs = 90_000L, lastAtMs = 100_000L))
    }
}
