package com.nulldnx.video

import com.nulldnx.video.util.PlaybackSpeed
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSpeedTest {

    @Test
    fun testToggleFromNormalToFast() {
        val next = PlaybackSpeed.toggle(1.0f)
        assertEquals(1.5f, next, 0.001f)
    }

    @Test
    fun testToggleFromFastToNormal() {
        val next = PlaybackSpeed.toggle(1.5f)
        assertEquals(1.0f, next, 0.001f)
    }

    @Test
    fun testToggleSequence() {
        var speed = PlaybackSpeed.NORMAL_SPEED
        assertEquals(1.0f, speed, 0.001f)

        speed = PlaybackSpeed.toggle(speed)
        assertEquals(1.5f, speed, 0.001f)

        speed = PlaybackSpeed.toggle(speed)
        assertEquals(1.0f, speed, 0.001f)

        speed = PlaybackSpeed.toggle(speed)
        assertEquals(1.5f, speed, 0.001f)
    }

    @Test
    fun testToggleFromOtherSpeedResetsToNormal() {
        val next = PlaybackSpeed.toggle(2.0f)
        assertEquals(1.0f, next, 0.001f)
    }

    @Test
    fun testFormatSpeed() {
        assertEquals("1.0x", PlaybackSpeed.formatSpeed(1.0f))
        assertEquals("1.5x", PlaybackSpeed.formatSpeed(1.5f))
    }
}
